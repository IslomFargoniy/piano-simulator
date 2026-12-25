import SwiftUI

private let modes: [PracticeMode] = [.wait, .rhythm, .listen]
private let speeds: [Double] = [0.5, 0.75, 1]
private let hands: [PracticeHand] = [.both, .right, .left]

/** What happened to the score of the last finished run. */
private enum Saved { case notYet, record, stored, failed, signedOut }

/** Screens 3 and 4 of the design: practise one song, then see the result. */
struct PracticeScreen: View {
    let slug: String
    let onBack: () -> Void
    let onOpenProfile: () -> Void

    @Environment(AppContainer.self) private var container
    @State private var song: Song?
    @State private var failed = false
    @State private var attempt = 0

    var body: some View {
        Group {
            if let song, let notes = song.notes, !notes.isEmpty {
                PracticeContent(song: song, notes: notes, onBack: onBack, onOpenProfile: onOpenProfile)
            } else {
                VStack(spacing: 14) {
                    if failed {
                        Text(Strings.songFailed)
                            .font(.system(size: 14))
                            .foregroundStyle(PianoColors.muted)
                            .multilineTextAlignment(.center)
                        HStack(spacing: 10) {
                            BarButton(action: onBack) { Text(Strings.back) }
                            BarButton(primary: true, action: { attempt += 1 }) { Text(Strings.retry) }
                        }
                    } else {
                        ProgressView().tint(PianoColors.text).controlSize(.large)
                    }
                }
                .padding(24)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .task(id: attempt) {
            failed = false

            do {
                song = try await container.songs.song(slug)
            } catch {
                failed = true
            }
        }
    }
}

private struct PracticeContent: View {
    let song: Song
    let notes: [SongNote]
    let onBack: () -> Void
    let onOpenProfile: () -> Void

    @Environment(AppContainer.self) private var container

    @State private var modeIndex = 0
    @State private var speedIndex = speeds.count - 1
    @State private var handIndex = 0
    @State private var chosenFirst: Int?

    @State private var session: SongSession?
    @State private var running = false
    @State private var result: SessionResult?
    @State private var finishedListening = false
    @State private var targets: Set<Int> = []
    @State private var bestScore: Int?
    @State private var saved = Saved.notYet
    @State private var frame = 0
    @State private var clock: FrameClock?

    private var piano: Piano { container.piano }
    private var mode: PracticeMode { modes[modeIndex] }
    private var hasBothHands: Bool { notes.contains(where: \.isLeftHand) && notes.contains(where: { !$0.isLeftHand }) }

    var body: some View {
        GeometryReader { geometry in
            // 12: the keyboard's own side padding.
            let fitted = KeyWindow.fitting(
                geometry.size.width - 12,
                low: notes.map(\.midi).min() ?? Notes.middleC,
                high: notes.map(\.midi).max() ?? Notes.middleC
            )
            let window = withFirst(fitted, chosenFirst)
            let compact = geometry.size.width < 780
            let keyboardHeight: CGFloat = min(132, max(96, geometry.size.height * 0.3))

            VStack(spacing: 0) {
                toolbar(fitted: fitted, window: window, compact: compact)

                ZStack(alignment: .topLeading) {
                    PianoColors.stage
                    NoteFall(notes: notes, durationMs: song.durationMs, window: window, session: session, frame: frame, targetNotes: targets)

                    HStack(spacing: 14) {
                        LegendItem(color: PianoColors.sky, label: Strings.legendRight)
                        if hasBothHands { LegendItem(color: PianoColors.violet, label: Strings.legendLeft) }
                        if mode != .listen { LegendItem(color: PianoColors.emerald, label: Strings.legendNow) }
                    }
                    .padding([.leading, .top], 12)

                    if !running {
                        overlay(fits: fitted.fits)
                    }
                }
                .padding(.horizontal, 6)

                PianoColors.felt.frame(height: 6)

                PianoKeyboard(
                    window: window,
                    activeNotes: piano.activeNotes,
                    targetNotes: targets,
                    onNoteOn: { midi, velocity in
                        piano.noteOn(midi, velocity: velocity)
                        session?.notePlayed(midi)
                    },
                    onNoteOff: { piano.noteOff($0) }
                )
                .padding([.horizontal, .bottom], 6)
                .frame(height: keyboardHeight)
                .background(PianoColors.stage)
            }
        }
        .onAppear {
            bestScore = song.bestScore
            if clock == nil {
                clock = FrameClock { now in tick(now) }
            }

            #if DEBUG
            // `-autostart wait|rhythm|listen`: start at launch (for screenshots).
            if let value = UserDefaults.standard.string(forKey: "autostart"),
               let index = ["wait", "rhythm", "listen"].firstIndex(of: value) {
                modeIndex = index
                start()
            }
            #endif
        }
        .onDisappear {
            clock?.stop()
            session?.stop()
            piano.updateSustain(false)
            piano.allNotesOff()
        }
    }

    private func toolbar(fitted: KeyWindow, window: KeyWindow, compact: Bool) -> some View {
        HStack(spacing: 10) {
            IconBarButton(systemImage: "arrow.left", label: Strings.back, action: onBack)

            VStack(alignment: .leading, spacing: 2) {
                Text(song.title).font(.system(size: 15, weight: .semibold)).foregroundStyle(PianoColors.text)
                Text([song.composer, bestScore.map(Strings.bestScore)].compactMap { $0 }.joined(separator: " · "))
                    .font(.system(size: 12))
                    .foregroundStyle(PianoColors.muted)
            }
            .lineLimit(1)
            .frame(maxWidth: .infinity, alignment: .leading)

            if !fitted.fits {
                IconBarButton(systemImage: "chevron.left", label: Strings.octaveDown, enabled: window.canShiftDown) {
                    chosenFirst = window.shifted(by: -1).firstWhite
                }
                IconBarButton(systemImage: "chevron.right", label: Strings.octaveUp, enabled: window.canShiftUp) {
                    chosenFirst = window.shifted(by: 1).firstWhite
                }
            }

            Segmented(options: [Strings.modeWait, Strings.modeRhythm, Strings.modeListen], selectedIndex: modeIndex) { index in
                changeSetting { modeIndex = index }
            }
            Segmented(options: ["0.5×", "0.75×", "1×"], selectedIndex: speedIndex, minWidth: compact ? 44 : 52) { index in
                changeSetting { speedIndex = index }
            }

            if running {
                BarButton(action: stop) {
                    Image(systemName: "stop.fill").font(.system(size: 14))
                    if !compact { Text(Strings.stop) }
                }
                .accessibilityLabel(Strings.stop)
            } else {
                BarButton(primary: true, action: start) {
                    Image(systemName: "play.fill").font(.system(size: 14))
                    if !compact { Text(Strings.start) }
                }
                .accessibilityLabel(Strings.start)
            }
        }
        .padding(.horizontal, 14)
        .frame(height: 52)
    }

    private func overlay(fits: Bool) -> some View {
        GeometryReader { stage in
            // On short phones the stage is only ~150pt tall: lay the card out
            // compactly, and let it scroll rather than clip its buttons.
            let compact = stage.size.height < 260

            ScrollView {
                VStack {
                    if let result {
                        ResultCard(result: result, mode: mode, saved: saved, compact: compact, onOpenProfile: onOpenProfile, onBack: onBack, onAgain: start)
                    } else {
                        StartCard(
                            mode: mode,
                            showHands: hasBothHands && mode != .listen,
                            handIndex: handIndex,
                            onHand: { handIndex = $0 },
                            again: finishedListening,
                            fits: fits,
                            compact: compact,
                            onStart: start
                        )
                    }
                }
                .frame(maxWidth: .infinity, minHeight: stage.size.height - 16)
                .padding(8)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .background(PianoColors.stage.opacity(0.78))
    }

    private func withFirst(_ base: KeyWindow, _ first: Int?) -> KeyWindow {
        var window = base
        window.firstWhite = (first ?? base.firstWhite).clamped(0, Notes.whiteKeys.count - base.whiteCount)
        return window
    }

    private func stop() {
        clock?.stop()
        session?.stop()
        session = nil
        running = false
        targets = []
        piano.allNotesOff()
    }

    private func start() {
        stop()
        result = nil
        finishedListening = false
        saved = .notYet
        session = SongSession(notes: notes, mode: mode, hand: hands[handIndex], speed: speeds[speedIndex], output: piano)
        running = true
        clock?.start()
    }

    /** Changing a setting mid-song would make the score meaningless: start over. */
    private func changeSetting(_ apply: () -> Void) {
        stop()
        result = nil
        finishedListening = false
        apply()
    }

    private func tick(_ now: Double) {
        guard let current = session else { return }

        current.tick(now)

        if current.targets != targets {
            targets = current.targets
        }

        frame &+= 1

        if current.finished {
            finish(current)
        }
    }

    private func finish(_ current: SongSession) {
        clock?.stop()
        running = false
        targets = []
        finishedListening = current.result == nil

        guard let finished = current.result else { return }

        result = finished

        guard container.sessions.session != nil else {
            saved = .signedOut
            return
        }

        let slug = song.slug
        let repository = container.songs
        Task {
            do {
                let best = try await repository.saveScore(slug: slug, score: finished.score)
                saved = finished.score > (bestScore ?? -1) ? .record : .stored
                bestScore = best
            } catch {
                saved = .failed
            }
        }
    }
}

private struct LegendItem: View {
    let color: Color
    let label: String

    var body: some View {
        HStack(spacing: 6) {
            RoundedRectangle(cornerRadius: 3).fill(color).frame(width: 10, height: 10)
            Text(label).font(.system(size: 12)).foregroundStyle(PianoColors.muted)
        }
    }
}

private struct Card<Content: View>: View {
    var compact = false
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(spacing: compact ? 8 : 10) { content() }
            .multilineTextAlignment(.center)
            .padding(.horizontal, 22)
            .padding(.vertical, compact ? 10 : 16)
            .frame(maxWidth: compact ? 520 : 380)
            .background(PianoColors.panel, in: RoundedRectangle(cornerRadius: 18))
            .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(PianoColors.line, lineWidth: 1))
            .foregroundStyle(PianoColors.text)
    }
}

private struct StartCard: View {
    let mode: PracticeMode
    let showHands: Bool
    let handIndex: Int
    let onHand: (Int) -> Void
    let again: Bool
    let fits: Bool
    let compact: Bool
    let onStart: () -> Void

    var body: some View {
        Card(compact: compact) {
            Text(hint).font(.system(size: compact ? 13 : 14)).foregroundStyle(PianoColors.muted)

            if compact && showHands {
                HStack(spacing: 10) {
                    handsControl
                    startButton
                }
            } else {
                if showHands { handsControl }
                startButton
            }

            if !fits {
                Text(Strings.doesNotFit).font(.system(size: 12)).foregroundStyle(PianoColors.muted)
            }
        }
    }

    private var hint: String {
        switch mode {
        case .wait: Strings.modeWaitHint
        case .rhythm: Strings.modeRhythmHint
        case .listen: Strings.modeListenHint
        }
    }

    private var handsControl: some View {
        Segmented(options: [Strings.handBoth, Strings.handRight, Strings.handLeft], selectedIndex: handIndex, onSelect: onHand)
    }

    private var startButton: some View {
        BarButton(primary: true, action: onStart) {
            Image(systemName: again ? "arrow.counterclockwise" : "play.fill").font(.system(size: 14, weight: .semibold))
            Text(again ? Strings.playAgain : Strings.start)
        }
    }
}

private struct ResultCard: View {
    let result: SessionResult
    let mode: PracticeMode
    let saved: Saved
    let compact: Bool
    let onOpenProfile: () -> Void
    let onBack: () -> Void
    let onAgain: () -> Void

    var body: some View {
        Card(compact: compact) {
            HStack(spacing: 14) {
                Stars(score: result.score, size: compact ? 22 : 28)
                Text("\(result.score)%").font(.system(size: compact ? 28 : 34, weight: .bold))
            }

            Text(mode == .rhythm
                ? Strings.resultCountsRhythm(result.hits, result.total, result.wrong, result.missed)
                : Strings.resultCounts(result.hits, result.total, result.wrong))
                .font(.system(size: 13))
                .foregroundStyle(PianoColors.muted)

            switch saved {
            case .record:
                Text(Strings.resultNewRecord).font(.system(size: 13, weight: .medium)).foregroundStyle(PianoColors.emerald)
            case .stored:
                Text(Strings.resultSaved).font(.system(size: 13)).foregroundStyle(PianoColors.muted)
            case .failed:
                Text(Strings.resultNotSaved).font(.system(size: 13)).foregroundStyle(PianoColors.red)
            case .signedOut:
                BarButton(action: onOpenProfile) { Text(Strings.resultSignIn) }
            case .notYet:
                EmptyView()
            }

            HStack(spacing: 10) {
                BarButton(action: onBack) { Text(Strings.songs) }
                BarButton(primary: true, action: onAgain) {
                    Image(systemName: "arrow.counterclockwise").font(.system(size: 14, weight: .semibold))
                    Text(Strings.playAgain)
                }
            }
        }
    }
}
