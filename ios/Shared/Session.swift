import Foundation
import Security

/// Oturum anahtarı, e-posta ve son sayılar Keychain'de durur; uygulama ve widget aynı
/// keychain grubunu paylaşır. Şifre hiçbir yerde saklanmaz.
enum Session {
    private static let service = "tr.com.ustaya.panelwidget"

    static var token: String? { string("token") }
    static var email: String? { string("email") }

    static func save(token: String, email: String) {
        set("token", Data(token.utf8))
        set("email", Data(email.utf8))
        delete("stats")
    }

    static func clear() {
        ["token", "email", "stats"].forEach(delete)
    }

    static var cachedStats: Stats? {
        guard let data = read("stats") else { return nil }
        return try? JSONDecoder().decode(Stats.self, from: data)
    }

    static func cache(_ stats: Stats) {
        if let data = try? JSONEncoder().encode(stats) { set("stats", data) }
    }

    private static func string(_ account: String) -> String? {
        read(account).flatMap { String(data: $0, encoding: .utf8) }
    }

    private static func base(_ account: String) -> [String: Any] {
        [kSecClass as String: kSecClassGenericPassword,
         kSecAttrService as String: service,
         kSecAttrAccount as String: account]
    }

    private static func read(_ account: String) -> Data? {
        var query = base(account)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: AnyObject?
        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess else { return nil }
        return result as? Data
    }

    private static func set(_ account: String, _ data: Data) {
        delete(account)
        var query = base(account)
        query[kSecValueData as String] = data
        // Widget telefon kilitliyken de yenilenebilsin.
        query[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(query as CFDictionary, nil)
    }

    private static func delete(_ account: String) {
        SecItemDelete(base(account) as CFDictionary)
    }
}
