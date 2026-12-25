import SwiftUI

@main
struct PianoSimulatorApp: App {
    @State private var container = AppContainer()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(container)
                .preferredColorScheme(.dark)
                .task { await container.piano.load() }
                .onChange(of: scenePhase) { _, phase in
                    switch phase {
                    case .active:
                        UIApplication.shared.isIdleTimerDisabled = true
                        container.piano.resume()
                    case .background:
                        UIApplication.shared.isIdleTimerDisabled = false
                        container.piano.pause()
                    default:
                        break
                    }
                }
        }
    }
}

/** The app's long-lived objects, built once by hand. */
@Observable
final class AppContainer {
    let piano = Piano()
    let sessions = SessionStore()
    let api: PianoAPI
    let songs: SongRepository
    let auth: AuthRepository

    init() {
        let box = sessions.tokenBox
        api = PianoAPI(token: { box.get() })
        songs = SongRepository(api: api)
        auth = AuthRepository(api: api, sessions: sessions)
    }
}
