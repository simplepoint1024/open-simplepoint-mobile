import Foundation

/// Bridges APNs registration tokens and notification tap Deep Links into the KMP shared core.
/// Raw sensitive field values are never expected in push payloads; only serverId, tenantId, and routePath.
public protocol ApplePushBridging {
    func handleApnsDeviceToken(_ hexToken: String) async
    func handleNotificationTap(userInfo: [AnyHashable: Any]) async
}
