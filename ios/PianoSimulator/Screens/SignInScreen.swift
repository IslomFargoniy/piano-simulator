import AuthenticationServices
import SwiftUI

private let privacyURL = URL(string: "https://piano.simulator.uz/privacy")!

/** Screen 5 of the design: sign in with Apple or Google, or the profile once signed in. */
struct SignInScreen: View {
    let onClose: () -> Void

    @Environment(AppContainer.self) private var container
    @Environment(\.openURL) private var openURL
    @State private var busy = false
    @State private var message: String?
    @State private var messageIsGood = false
    @State private var confirmDelete = false

    var body: some View {
        GeometryReader { geometry in
        ScrollView {
            HStack(alignment: .center, spacing: 48) {
                VStack(alignment: .leading, spacing: 14) {
                    KeysMark()
                    Text(Strings.signInTitle).font(.system(size: 30, weight: .semibold)).foregroundStyle(PianoColors.text)
                    Text(Strings.signInBody).font(.system(size: 15)).foregroundStyle(PianoColors.muted).lineSpacing(4)
                    Text(Strings.signInNote).font(.system(size: 14)).foregroundStyle(PianoColors.muted)
                    Button(Strings.privacyPolicy) { openURL(privacyURL) }
                        .font(.system(size: 14))
                        .foregroundStyle(PianoColors.skyText)
                        .underline()
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .fixedSize(horizontal: false, vertical: true)

                card
                    .frame(width: 320)
            }
            .frame(maxWidth: 960)
            .padding(.horizontal, 48)
            .padding(.vertical, 24)
            .frame(maxWidth: .infinity, minHeight: geometry.size.height)
        }
        .scrollBounceBehavior(.basedOnSize)
        }
        .alert(Strings.deleteAccountTitle, isPresented: $confirmDelete) {
            Button(Strings.deleteAccountConfirm, role: .destructive) { deleteAccount() }
            Button(Strings.cancel, role: .cancel) {}
        } message: {
            Text(Strings.deleteAccountBody)
        }
    }

    @ViewBuilder
    private var card: some View {
        VStack(alignment: .leading, spacing: 14) {
            if let user = container.sessions.session {
                Text(Strings.signedInAs).font(.system(size: 13)).foregroundStyle(PianoColors.muted)
                VStack(alignment: .leading, spacing: 2) {
                    Text(user.name).font(.system(size: 18, weight: .semibold)).foregroundStyle(PianoColors.text)
                    Text(user.email).font(.system(size: 14)).foregroundStyle(PianoColors.muted)
                }
                .lineLimit(1)
                BarButton(primary: true, fill: true, action: onClose) { Text(Strings.back) }
                BarButton(enabled: !busy, fill: true, action: { Task { await container.auth.signOut() } }) {
                    Text(Strings.signOut)
                }

                Group {
                    if busy {
                        ProgressView().tint(PianoColors.red)
                    } else {
                        Button(Strings.deleteAccount) { confirmDelete = true }
                            .font(.system(size: 13))
                            .foregroundStyle(PianoColors.red)
                            .padding(4)
                    }
                }
                .frame(maxWidth: .infinity)

                if let message {
                    Text(message).font(.system(size: 12)).foregroundStyle(PianoColors.red)
                        .multilineTextAlignment(.center).frame(maxWidth: .infinity)
                }
            } else {
                SignInWithAppleButton(.signIn) { request in
                    request.requestedScopes = [.fullName, .email]
                } onCompletion: { outcome in
                    signInWithApple(outcome)
                }
                .signInWithAppleButtonStyle(.white)
                .frame(height: controlHeight)
                .clipShape(RoundedRectangle(cornerRadius: 10))
                .disabled(busy)

                BarButton(primary: true, enabled: !busy, fill: true, action: signInWithGoogle) {
                    if busy {
                        ProgressView().tint(PianoColors.ground)
                    } else {
                        Circle().fill(.white).frame(width: 24, height: 24)
                            .overlay(Text("G").font(.system(size: 13, weight: .semibold)).foregroundStyle(PianoColors.dim))
                            .overlay(Circle().strokeBorder(PianoColors.line, lineWidth: 1))
                    }
                    Text(Strings.signInGoogle)
                }

                BarButton(fill: true, action: onClose) { Text(Strings.signInLater) }

                Text(message ?? Strings.signInPrivacy)
                    .font(.system(size: 12))
                    .foregroundStyle(message == nil ? PianoColors.muted : messageIsGood ? PianoColors.emerald : PianoColors.red)
                    .multilineTextAlignment(.center)
                    .lineSpacing(3)
                    .frame(maxWidth: .infinity)
            }
        }
        .padding(24)
        .background(PianoColors.panel, in: RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(PianoColors.line, lineWidth: 1))
    }

    private func signInWithGoogle() {
        Task {
            busy = true
            message = nil

            do {
                if try await container.auth.signInWithGoogle() != nil {
                    onClose()
                }
            } catch {
                show(Strings.signInGoogleFailed)
            }

            busy = false
        }
    }

    private func signInWithApple(_ outcome: Result<ASAuthorization, any Error>) {
        switch outcome {
        case let .success(authorization):
            guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential else {
                show(Strings.signInAppleFailed)
                return
            }

            Task {
                busy = true
                message = nil

                do {
                    _ = try await container.auth.signInWithApple(credential)
                    onClose()
                } catch let APIError.http(code, text) where code == 422 && text != nil {
                    show(text!)
                } catch {
                    show(Strings.signInAppleFailed)
                }

                busy = false
            }
        case let .failure(error):
            if (error as? ASAuthorizationError)?.code != .canceled {
                show(Strings.signInAppleFailed)
            }
        }
    }

    private func deleteAccount() {
        Task {
            busy = true

            do {
                try await container.auth.deleteAccount()
                show(Strings.accountDeleted, good: true)
            } catch {
                show(Strings.deleteAccountFailed)
            }

            busy = false
        }
    }

    private func show(_ text: String, good: Bool = false) {
        message = text
        messageIsGood = good
    }
}
