import Foundation
import UIKit

nonisolated enum APIError: LocalizedError {
    case http(Int, String?)

    var errorDescription: String? {
        switch self {
        case let .http(code, message): message ?? "HTTP \(code)"
        }
    }
}

/** The server's mobile API (https://piano.simulator.uz/api/v1). */
nonisolated struct PianoAPI: Sendable {
    static let baseURL = URL(string: "https://piano.simulator.uz/api/v1/")!

    /** Read on every call, so a sign-in takes effect at once. */
    let token: @Sendable () -> String?

    func songs() async throws -> [Song] {
        try await send("songs", as: DataEnvelope<[Song]>.self).data
    }

    func song(_ slug: String) async throws -> Song {
        try await send("songs/\(slug)", as: DataEnvelope<Song>.self).data
    }

    func googleLogin(idToken: String, deviceName: String) async throws -> AuthResponse {
        try await send("auth/google", method: "POST", body: ["id_token": idToken, "device_name": deviceName], as: AuthResponse.self)
    }

    func appleLogin(identityToken: String, name: String?, deviceName: String) async throws -> AuthResponse {
        var body = ["identity_token": identityToken, "device_name": deviceName]
        if let name, !name.isEmpty { body["name"] = name }

        return try await send("auth/apple", method: "POST", body: body, as: AuthResponse.self)
    }

    func logout() async throws {
        _ = try await raw("logout", method: "POST")
    }

    func deleteAccount() async throws {
        _ = try await raw("user", method: "DELETE")
    }

    func saveScore(slug: String, score: Int) async throws -> ProgressRecord {
        try await send("songs/\(slug)/progress", method: "POST", body: ["score": score], as: DataEnvelope<ProgressRecord>.self).data
    }

    private func send<T: Decodable>(_ path: String, method: String = "GET", body: (any Encodable)? = nil, as type: T.Type) async throws -> T {
        try JSONDecoder().decode(type, from: try await raw(path, method: method, body: body))
    }

    private func raw(_ path: String, method: String, body: (any Encodable)? = nil) async throws -> Data {
        var request = URLRequest(url: Self.baseURL.appending(path: path))
        request.httpMethod = method
        request.timeoutInterval = 20
        request.setValue("application/json", forHTTPHeaderField: "Accept")

        if let token = token() {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }

        if let body {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONEncoder().encode(body)
        }

        let (data, response) = try await URLSession.shared.data(for: request)
        let code = (response as? HTTPURLResponse)?.statusCode ?? 0

        guard (200..<300).contains(code) else {
            throw APIError.http(code, Self.message(in: data))
        }

        return data
    }

    /** Laravel's first validation message, or its plain message. */
    private static func message(in data: Data) -> String? {
        guard let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }

        if let errors = json["errors"] as? [String: [String]], let first = errors.values.first?.first {
            return first
        }

        return json["message"] as? String
    }
}
