import SwiftUI
#if canImport(AVFoundation) && canImport(UIKit)
import AVFoundation
import UIKit
#endif

/// Native iOS camera QR & barcode scanner sheet matching Android's `QrScannerDialog`
/// (supports QR, EAN, Code128, Code39, PDF417, Aztec, DataMatrix, torch toggle,
/// camera permission guidance, and graceful simulator/manual fallback).
struct QrScannerSheetView: View {
    @Environment(\.spTheme) private var theme
    let title: String
    let onScanned: (String) -> Void
    let onDismiss: () -> Void

    @State private var torchOn: Bool = false
    @State private var hasTorch: Bool = false
    @State private var cameraStatus: CameraPermissionState = .checking
    @State private var manualInput: String = ""
    @State private var showManualInput: Bool = false
    @State private var didDeliverResult: Bool = false

    enum CameraPermissionState: Equatable {
        case checking
        case authorized
        case denied
        case unavailable
    }

    var body: some View {
        NavigationStack {
            ZStack {
                Color.black.ignoresSafeArea()

                switch cameraStatus {
                case .authorized:
                    #if canImport(AVFoundation) && canImport(UIKit)
                    CameraQrPreviewRepresentable(
                        torchOn: $torchOn,
                        hasTorch: $hasTorch,
                        onDetect: { code in
                            deliverOnce(code)
                        }
                    )
                    .ignoresSafeArea()

                    scannerOverlay
                    #else
                    unavailableFallbackView
                    #endif
                case .checking:
                    VStack(spacing: 12) {
                        ProgressView().tint(.white)
                        Text("正在打开摄像头…")
                            .font(.subheadline)
                            .foregroundStyle(.white.opacity(0.85))
                    }
                case .denied:
                    permissionDeniedView
                case .unavailable:
                    unavailableFallbackView
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbarColorScheme(.dark, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbarBackground(Color.black.opacity(0.65), for: .navigationBar)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") {
                        torchOn = false
                        onDismiss()
                    }
                    .foregroundStyle(.white)
                }
                if cameraStatus == .authorized && hasTorch {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button {
                            torchOn.toggle()
                        } label: {
                            Image(systemName: torchOn ? "flashlight.on.fill" : "flashlight.off.fill")
                                .foregroundStyle(torchOn ? .yellow : .white)
                        }
                        .accessibilityLabel(torchOn ? "关闭手电筒" : "打开手电筒")
                    }
                }
            }
            .sheet(isPresented: $showManualInput) {
                NavigationStack {
                    VStack(alignment: .leading, spacing: 14) {
                        Text("请输入二维码内容、服务器地址或条形码文本")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                        TextField("simplepoint://... 或 https://...", text: $manualInput)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .padding(12)
                            .background(theme.palette.surfaceContainer)
                            .clipShape(RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous))
                        Spacer()
                        Button {
                            let trimmed = manualInput.trimmingCharacters(in: .whitespacesAndNewlines)
                            guard !trimmed.isEmpty else { return }
                            showManualInput = false
                            deliverOnce(trimmed)
                        } label: {
                            Text("确认识别")
                                .fontWeight(.semibold)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(manualInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                    .padding(20)
                    .navigationTitle("手动输入识别码")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("取消") { showManualInput = false }
                        }
                    }
                }
                .presentationDetents([.medium])
            }
        }
        .onAppear {
            checkAndRequestCameraPermission()
        }
        .onDisappear {
            torchOn = false
        }
    }

    private var scannerOverlay: some View {
        VStack(spacing: 24) {
            Spacer()
            ZStack {
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .stroke(Color.white.opacity(0.9), lineWidth: 2.5)
                    .frame(width: 248, height: 248)
                    .background(Color.white.opacity(0.04).clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous)))
            }
            Text("将二维码或条形码放入框内，系统将自动识别")
                .font(.footnote)
                .foregroundStyle(.white.opacity(0.9))
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
            Spacer()
            if hasTorch {
                Button {
                    torchOn.toggle()
                } label: {
                    Label(torchOn ? "关闭手电筒" : "打开手电筒", systemImage: torchOn ? "flashlight.on.fill" : "flashlight.off.fill")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(torchOn ? .black : .white)
                        .padding(.horizontal, 20)
                        .padding(.vertical, 10)
                        .background(torchOn ? Color.yellow : Color.white.opacity(0.2))
                        .clipShape(Capsule())
                }
                .padding(.bottom, 28)
            }
        }
    }

    private var permissionDeniedView: some View {
        VStack(spacing: 16) {
            Image(systemName: "camera.fill")
                .font(.system(size: 40))
                .foregroundStyle(.white.opacity(0.8))
            Text("未获得相机权限")
                .font(.headline)
                .foregroundStyle(.white)
            Text("请在系统设置中允许 SimplePoint 访问相机，以便使用扫一扫功能。")
                .font(.subheadline)
                .foregroundStyle(.white.opacity(0.75))
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
            #if canImport(UIKit)
            Button("前往系统设置") {
                if let url = URL(string: UIApplication.openSettingsURLString) {
                    UIApplication.shared.open(url)
                }
            }
            .buttonStyle(.borderedProminent)
            #endif
            Button("手动输入内容") {
                showManualInput = true
            }
            .foregroundStyle(.white.opacity(0.9))
        }
        .padding(24)
    }

    private var unavailableFallbackView: some View {
        VStack(spacing: 16) {
            Image(systemName: "qrcode.viewfinder")
                .font(.system(size: 44))
                .foregroundStyle(.white.opacity(0.8))
            Text("当前设备未检测到可用摄像头")
                .font(.headline)
                .foregroundStyle(.white)
            Text("您仍可手动输入二维码或链接内容进行识别。")
                .font(.subheadline)
                .foregroundStyle(.white.opacity(0.75))
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
            Button("手动输入内容") {
                showManualInput = true
            }
            .buttonStyle(.borderedProminent)
        }
        .padding(24)
    }

    private func deliverOnce(_ rawValue: String) {
        let trimmed = rawValue.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !didDeliverResult, !trimmed.isEmpty else { return }
        didDeliverResult = true
        torchOn = false
        #if canImport(UIKit)
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        #endif
        onScanned(trimmed)
    }

    private func checkAndRequestCameraPermission() {
        #if canImport(AVFoundation) && canImport(UIKit)
        guard AVCaptureDevice.default(for: .video) != nil else {
            cameraStatus = .unavailable
            return
        }
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized:
            cameraStatus = .authorized
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { granted in
                DispatchQueue.main.async {
                    cameraStatus = granted ? .authorized : .denied
                }
            }
        case .denied, .restricted:
            cameraStatus = .denied
        @unknown default:
            cameraStatus = .denied
        }
        #else
        cameraStatus = .unavailable
        #endif
    }
}

#if canImport(AVFoundation) && canImport(UIKit)
private struct CameraQrPreviewRepresentable: UIViewControllerRepresentable {
    @Binding var torchOn: Bool
    @Binding var hasTorch: Bool
    let onDetect: (String) -> Void

    func makeUIViewController(context: Context) -> CameraQrCaptureViewController {
        let vc = CameraQrCaptureViewController()
        vc.onDetect = onDetect
        vc.onTorchAvailability = { available in
            DispatchQueue.main.async {
                hasTorch = available
            }
        }
        return vc
    }

    func updateUIViewController(_ uiViewController: CameraQrCaptureViewController, context: Context) {
        uiViewController.setTorch(torchOn)
    }
}

private final class CameraQrCaptureViewController: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    var onDetect: ((String) -> Void)?
    var onTorchAvailability: ((Bool) -> Void)?

    private let session = AVCaptureSession()
    private let sessionQueue = DispatchQueue(label: "org.simplepoint.mobile.qr.capture")
    private var previewLayer: AVCaptureVideoPreviewLayer?
    private var videoDevice: AVCaptureDevice?
    private var hasFired = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black

        let preview = AVCaptureVideoPreviewLayer(session: session)
        preview.videoGravity = .resizeAspectFill
        preview.frame = view.bounds
        view.layer.addSublayer(preview)
        previewLayer = preview

        configureSession()
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        previewLayer?.frame = view.bounds
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        sessionQueue.async { [weak self] in
            guard let self = self, !self.session.isRunning else { return }
            self.session.startRunning()
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        setTorch(false)
        sessionQueue.async { [weak self] in
            guard let self = self, self.session.isRunning else { return }
            self.session.stopRunning()
        }
    }

    func setTorch(_ enabled: Bool) {
        sessionQueue.async { [weak self] in
            guard let device = self?.videoDevice, device.hasTorch else { return }
            do {
                try device.lockForConfiguration()
                device.torchMode = enabled ? .on : .off
                device.unlockForConfiguration()
            } catch {
                // Ignore transient torch lock errors
            }
        }
    }

    private func configureSession() {
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            self.session.beginConfiguration()
            defer { self.session.commitConfiguration() }

            guard let device = AVCaptureDevice.default(for: .video),
                  let input = try? AVCaptureDeviceInput(device: device),
                  self.session.canAddInput(input) else {
                return
            }
            self.videoDevice = device
            self.onTorchAvailability?(device.hasTorch)
            self.session.addInput(input)

            let metadataOutput = AVCaptureMetadataOutput()
            guard self.session.canAddOutput(metadataOutput) else { return }
            self.session.addOutput(metadataOutput)
            metadataOutput.setMetadataObjectsDelegate(self, queue: DispatchQueue.main)
            let desiredTypes: [AVMetadataObject.ObjectType] = [
                .qr, .ean13, .ean8, .code128, .code39, .code93, .upce, .pdf417, .aztec, .dataMatrix
            ]
            metadataOutput.metadataObjectTypes = desiredTypes.filter {
                metadataOutput.availableMetadataObjectTypes.contains($0)
            }
        }
    }

    func metadataOutput(
        _ output: AVCaptureMetadataOutput,
        didOutput metadataObjects: [AVMetadataObject],
        from connection: AVCaptureConnection
    ) {
        guard !hasFired,
              let readable = metadataObjects.first as? AVMetadataMachineReadableCodeObject,
              let value = readable.stringValue,
              !value.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return
        }
        hasFired = true
        sessionQueue.async { [weak self] in
            self?.session.stopRunning()
        }
        onDetect?(value)
    }
}
#endif
