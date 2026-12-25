import AuthenticationServices
import Foundation
import UIKit

/** Signs in with Google or Apple, and keeps the app's own API token. */
final class AuthRepository {
    private let api: PianoAPI
    private let sessions: SessionStore
    private let google = GoogleSignIn()

    init(api: PianoAPI, sessions: SessionStore) {
        self.api = api
        self.sessions = sessions
    }

    private var deviceName: String { UIDevice.current.model }

    /** Returns nil when the player closed the Google sheet. */
    func signInWithGoogle() async throws -> UserSession? {
        let idToken: String

        do {
            idToken = try await google.signIn()
        } catch GoogleSignIn.Failure.cancelled {
            return nil
        }

        let response = try await api.googleLogin(idToken: idToken, deviceName: deviceName)
        return store(response)
    }

    /** Apple's credential, from SignInWithAppleButton's completion. */
    func signInWithApple(_ credential: ASAuthorizationAppleIDCredential) async throws -> UserSession {
        guard let tokenData = credential.identityToken, let token = String(data: tokenData, encoding: .utf8) else {
            throw APIError.http(0, nil)
        }

        let name = credential.fullName.map { PersonNameComponentsFormatter().string(from: $0) }
        let response = try await api.appleLogin(identityToken: token, name: name, deviceName: deviceName)
        return store(response)
    }

    /**
     * Delete the account on the server with all its results, then forget it here.
     * Fails (and keeps the sign-in) when the server could not be reached or refused.
     */
    func deleteAccount() async throws {
        try await api.deleteAccount()
        sessions.clear()
    }

    /** Forget the sign-in here even if the server cannot be told (offline). */
    func signOut() async {
        try? await api.logout()
        sessions.clear()
    }

    private func store(_ response: AuthResponse) -> UserSession {
        let session = UserSession(token: response.token, name: response.user.name, email: response.user.email)
        sessions.save(session)
        return session
    }
}
