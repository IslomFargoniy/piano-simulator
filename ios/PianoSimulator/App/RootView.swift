import SwiftUI

enum Route: Hashable {
    case songs
    case practice(String)
    case profile
}

struct RootView: View {
    @Environment(AppContainer.self) private var container
    @State private var path: [Route] = []

    var body: some View {
        ZStack {
            PianoColors.ground.ignoresSafeArea()

            NavigationStack(path: $path) {
                FreePlayScreen(open: open)
                    .navigationDestination(for: Route.self) { route in
                        Group {
                            switch route {
                            case .songs:
                                SongsScreen(onBack: back, onOpenSong: { open(.practice($0)) }, onOpenProfile: { open(.profile) })
                            case let .practice(slug):
                                PracticeScreen(slug: slug, onBack: back, onOpenProfile: { open(.profile) })
                            case .profile:
                                SignInScreen(onClose: back)
                            }
                        }
                        .toolbar(.hidden, for: .navigationBar)
                        .background(PianoColors.ground)
                    }
                    .toolbar(.hidden, for: .navigationBar)
                    .background(PianoColors.ground)
            }

            if container.piano.status != .ready {
                LoadingOverlay(piano: container.piano)
            }
        }
        .onAppear(perform: openDebugRoute)
        .persistentSystemOverlays(.hidden)
        .defersSystemGestures(on: .all)
        .statusBarHidden()
    }

    private func open(_ route: Route) { path.append(route) }

    /** Debug builds only: `-route songs|profile|practice:<slug>` opens a screen at launch (for screenshots). */
    private func openDebugRoute() {
        #if DEBUG
        guard let value = UserDefaults.standard.string(forKey: "route") else { return }

        switch value {
        case "songs": path = [.songs]
        case "profile": path = [.profile]
        case let other where other.hasPrefix("practice:"): path = [.songs, .practice(String(other.dropFirst(9)))]
        default: break
        }
        #endif
    }

    private func back() {
        if !path.isEmpty { path.removeLast() }
    }
}

/** Sits above every screen and swallows touches until the samples are decoded. */
private struct LoadingOverlay: View {
    let piano: Piano

    var body: some View {
        VStack(spacing: 14) {
            if piano.status == .loading {
                ProgressView().tint(PianoColors.text).controlSize(.large)
                Text(Strings.loadingSounds(Int(piano.loadProgress * 100)))
                    .font(.system(size: 14))
                    .foregroundStyle(PianoColors.muted)
                    .monospacedDigit()
            } else {
                Text(Strings.soundsFailed).font(.system(size: 14)).foregroundStyle(PianoColors.red)
                BarButton(action: { Task { await piano.load() } }) { Text(Strings.retry) }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(PianoColors.ground.opacity(0.86))
        .contentShape(Rectangle())
        .onTapGesture {}
        .ignoresSafeArea()
    }
}
