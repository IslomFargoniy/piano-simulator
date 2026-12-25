import Foundation
import Observation
import Security

/** Who is signed in, with the API token that proves it. */
nonisolated struct UserSession: Codable, Equatable, Sendable {
    let token: String
    let name: String
    let email: String
}

/** Keeps the sign-in across launches, in the Keychain (this device only). */
@Observable
final class SessionStore {
    private(set) var session: UserSession?

    /** For API calls made off the main actor. */
    @ObservationIgnored let tokenBox = TokenBox()

    private static let service = "uz.simulator.piano.session"

    init() {
        session = Self.read()
        tokenBox.set(session?.token)
    }

    func save(_ session: UserSession) {
        self.session = session
        tokenBox.set(session.token)
        Self.delete()

        guard let data = try? JSONEncoder().encode(session) else { return }

        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: Self.service,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
            kSecValueData as String: data,
        ]
        SecItemAdd(query as CFDictionary, nil)
    }

    func clear() {
        session = nil
        tokenBox.set(nil)
        Self.delete()
    }

    private static func read() -> UserSession? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne,
        ]
        var result: AnyObject?

        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess, let data = result as? Data else {
            return nil
        }

        return try? JSONDecoder().decode(UserSession.self, from: data)
    }

    private static func delete() {
        let query: [String: Any] = [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service]
        SecItemDelete(query as CFDictionary)
    }
}

nonisolated final class TokenBox: @unchecked Sendable {
    private let lock = NSLock()
    private var token: String?

    func get() -> String? { lock.withLock { token } }
    func set(_ value: String?) { lock.withLock { token = value } }
}
