import Foundation
import Security

#if canImport(SimplePointShared)
import SimplePointShared
#endif

/// Production iOS Keychain token storage strictly isolated by `serverId`.
/// Uses `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` so refresh tokens are never synced to iCloud.
final class KeychainTokenStore: NSObject {
    private let service: String

    init(service: String = "org.simplepoint.mobile.oauth.tokens") {
        self.service = service
        super.init()
    }

    func readData(serverId: String) -> Data? {
        readRawData(account: accountKey(serverId))
    }

    func writeData(_ data: Data, serverId: String) {
        writeRawData(data, account: accountKey(serverId))
    }

    func clear(serverId: String) {
        deleteAccount(accountKey(serverId))
    }

    func readRawString(account: String) -> String? {
        guard let data = readRawData(account: account) else { return nil }
        return String(data: data, encoding: .utf8)
    }

    func writeRawString(_ value: String, account: String) {
        guard let data = value.data(using: .utf8) else { return }
        writeRawData(data, account: account)
    }

    func deleteAccount(_ account: String) {
        let query: [CFString: Any] = [
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: account
        ]
        SecItemDelete(query as CFDictionary)
    }

    private func readRawData(account: String) -> Data? {
        let query: [CFString: Any] = [
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: account,
            kSecReturnData: true,
            kSecMatchLimit: kSecMatchLimitOne
        ]
        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        guard status == errSecSuccess else { return nil }
        return result as? Data
    }

    private func writeRawData(_ data: Data, account: String) {
        let query: [CFString: Any] = [
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: account
        ]
        let attributes: [CFString: Any] = [
            kSecValueData: data,
            kSecAttrAccessible: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        ]
        let updateStatus = SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
        if updateStatus == errSecItemNotFound {
            var addQuery = query
            addQuery[kSecValueData] = data
            addQuery[kSecAttrAccessible] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            SecItemAdd(addQuery as CFDictionary, nil)
        }
    }

    private func accountKey(_ serverId: String) -> String {
        "oauth_session_\(serverId)"
    }
}

#if canImport(SimplePointShared)
extension KeychainTokenStore: SecureStringVault {
    func readString(key: String) -> String? {
        readRawString(account: key)
    }

    func writeString(key: String, value: String) {
        writeRawString(value, account: key)
    }

    func deleteKey(key: String) {
        deleteAccount(key)
    }
}

/// Persists non-secret server profile metadata only (tokens stay strictly inside Keychain).
final class UserDefaultsServerPrefs: NSObject, PlainStringPreferences {
    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        super.init()
    }

    func getString(key: String) -> String? {
        defaults.string(forKey: key)
    }

    func putString(key: String, value: String) {
        defaults.set(value, forKey: key)
    }

    func remove(key: String) {
        defaults.removeObject(forKey: key)
    }
}
#endif
