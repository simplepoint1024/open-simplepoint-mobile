import Foundation

/// Bridges CoreLocation / domestic GCJ-02 SDK fixes and mock-location signals
/// (`CLLocation.sourceInformation?.isSimulatedBySoftware`) into the KMP shared attendance/form core.
/// Requests When-In-Use permission strictly at point of user action.
public protocol AppleLocationBridging {
    func requestWhenInUseAuthorization() async -> Bool
    func captureSingleFix(timeoutSeconds: TimeInterval) async throws -> String
}
