import CoreLocation
import Foundation

/// Structured foreground location snapshot captured on demand from CoreLocation.
public struct AppleLocationFix: Codable {
    public let latitude: Double
    public let longitude: Double
    public let accuracyMeters: Double
    public let coordinateSystem: String
    public let source: String
    public let isMockDetected: Bool
    public let capturedAtEpochMs: Int64
}

/// On-demand CoreLocation foreground provider.
///
/// Requests `When In Use` authorization strictly when triggered by user action (Attendance check-in
/// or `field.location@1` form capture). Never requests `Always` background location and reads
/// `CLLocation.sourceInformation?.isSimulatedBySoftware` on iOS 15+ for server anti-spoofing.
@MainActor
public final class CoreLocationService: NSObject, AppleLocationBridging, CLLocationManagerDelegate {

    private let manager = CLLocationManager()
    private var authContinuation: CheckedContinuation<Bool, Never>?
    private var fixContinuation: CheckedContinuation<AppleLocationFix, Error>?

    public override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
    }

    public func requestWhenInUseAuthorization() async -> Bool {
        let status = manager.authorizationStatus
        switch status {
        case .authorizedWhenInUse, .authorizedAlways:
            return true
        case .denied, .restricted:
            return false
        case .notDetermined:
            return await withCheckedContinuation { continuation in
                self.authContinuation = continuation
                self.manager.requestWhenInUseAuthorization()
            }
        @unknown default:
            return false
        }
    }

    public func captureFix(timeoutSeconds: TimeInterval = 10.0) async throws -> AppleLocationFix {
        let granted = await requestWhenInUseAuthorization()
        guard granted else {
            throw NSError(
                domain: "SimplePointLocation",
                code: 403,
                userInfo: [NSLocalizedDescriptionKey: "未授予使用 App 期间定位权限，请在系统设置中开启后重试"]
            )
        }
        return try await withCheckedThrowingContinuation { continuation in
            self.fixContinuation = continuation
            self.manager.requestLocation()
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: UInt64(max(1.0, timeoutSeconds) * 1_000_000_000))
                guard let self, let pending = self.fixContinuation else { return }
                self.fixContinuation = nil
                pending.resume(
                    throwing: NSError(
                        domain: "SimplePointLocation",
                        code: 408,
                        userInfo: [NSLocalizedDescriptionKey: "定位超时，请移步信号良好区域后重试"]
                    )
                )
            }
        }
    }

    public func captureSingleFix(timeoutSeconds: TimeInterval) async throws -> String {
        let fix = try await captureFix(timeoutSeconds: timeoutSeconds)
        let data = try JSONEncoder().encode(fix)
        return String(data: data, encoding: .utf8) ?? "{}"
    }

    public nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor [weak self] in
            guard let self, let cont = self.authContinuation else { return }
            if status == .notDetermined { return }
            self.authContinuation = nil
            cont.resume(returning: status == .authorizedWhenInUse || status == .authorizedAlways)
        }
    }

    public nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let loc = locations.last else { return }
        let simulated: Bool
        if #available(iOS 15.0, *) {
            simulated = (loc.sourceInformation?.isSimulatedBySoftware ?? false) ||
                (loc.sourceInformation?.isProducedByAccessory ?? false)
        } else {
            simulated = false
        }
        let fix = AppleLocationFix(
            latitude: loc.coordinate.latitude,
            longitude: loc.coordinate.longitude,
            accuracyMeters: max(0.0, loc.horizontalAccuracy),
            coordinateSystem: "WGS84",
            source: "FUSED",
            isMockDetected: simulated,
            capturedAtEpochMs: Int64(loc.timestamp.timeIntervalSince1970 * 1000.0)
        )
        Task { @MainActor [weak self] in
            guard let self, let cont = self.fixContinuation else { return }
            self.fixContinuation = nil
            cont.resume(returning: fix)
        }
    }

    public nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor [weak self] in
            guard let self, let cont = self.fixContinuation else { return }
            self.fixContinuation = nil
            cont.resume(throwing: error)
        }
    }
}
