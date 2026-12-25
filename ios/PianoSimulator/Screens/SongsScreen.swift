import SwiftUI

/** Screen 2 of the design: the song library as a grid of cards. */
struct SongsScreen: View {
    let onBack: () -> Void
    let onOpenSong: (String) -> Void
    let onOpenProfile: () -> Void

    @Environment(AppContainer.self) private var container
    @State private var songs: [Song]?
    @State private var failed = false
    /** 0 shows every level; 1–3 match Song.difficulty. */
    @State private var level = 0

    private let filters = [Strings.filterAll, Strings.levelEasy, Strings.levelMedium, Strings.levelHard]

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 10) {
                IconBarButton(systemImage: "arrow.left", label: Strings.back, action: onBack)
                Text(Strings.songs)
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(PianoColors.text)
                    .padding(.leading, 4)
                    .padding(.trailing, 8)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 10) {
                        ForEach(filters.indices, id: \.self) { index in
                            BarButton(primary: index == level, round: true, action: { level = index }) { Text(filters[index]) }
                        }
                    }
                }
                .scrollBounceBehavior(.basedOnSize)

                Spacer(minLength: 0)
                IconBarButton(systemImage: "person.fill", label: Strings.profile, round: true, action: onOpenProfile)
            }
            .padding(.horizontal, 14)
            .frame(height: 56)

            let visible = songs?.filter { level == 0 || $0.difficulty == level }

            if failed {
                message(Strings.songsFailed) {
                    BarButton(action: { Task { await refresh() } }) { Text(Strings.retry) }
                }
            } else if let visible {
                if visible.isEmpty {
                    message(Strings.songsEmpty) { EmptyView() }
                } else {
                    ScrollView {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 230), spacing: 12)], spacing: 12) {
                            ForEach(visible) { song in
                                SongCard(song: song) { onOpenSong(song.slug) }
                            }
                        }
                        .padding(.horizontal, 14)
                        .padding(.top, 4)
                        .padding(.bottom, 14)
                    }
                }
            } else {
                ProgressView().tint(PianoColors.text).controlSize(.large).frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        // Every visit, so a score earned on the practice screen shows up on the way back.
        .task { await refresh() }
    }

    /** Fetch the list again; the list already on screen stays while it loads. */
    private func refresh() async {
        failed = false

        do {
            songs = try await container.songs.songs()
        } catch {
            failed = songs == nil
        }
    }

    private func message(_ text: String, @ViewBuilder action: () -> some View) -> some View {
        VStack(spacing: 14) {
            Text(text).font(.system(size: 14)).foregroundStyle(PianoColors.muted).multilineTextAlignment(.center)
            action()
        }
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

func levelColor(_ difficulty: Int) -> Color {
    switch difficulty {
    case 1: PianoColors.emerald
    case 2: PianoColors.amber
    default: PianoColors.red
    }
}

private struct SongCard: View {
    let song: Song
    let action: () -> Void

    var body: some View {
        let tone = levelColor(song.difficulty)

        Button(action: action) {
            VStack(alignment: .leading, spacing: 8) {
                ZStack(alignment: .trailing) {
                    RoundedRectangle(cornerRadius: 10).fill(PianoColors.ground)
                    MelodyStrip(preview: song.preview ?? [], color: tone)
                        .padding(EdgeInsets(top: 8, leading: 12, bottom: 8, trailing: 50))
                    Circle()
                        .fill(PianoColors.text)
                        .frame(width: 30, height: 30)
                        .overlay(Image(systemName: "play.fill").font(.system(size: 12)).foregroundStyle(PianoColors.ground))
                        .padding(.trailing, 8)
                }
                .frame(height: 46)

                VStack(alignment: .leading, spacing: 2) {
                    Text(song.title).font(.system(size: 15, weight: .semibold)).foregroundStyle(PianoColors.text)
                    Text(song.composer ?? " ").font(.system(size: 12)).foregroundStyle(PianoColors.muted)
                }
                .lineLimit(1)
                .padding(.horizontal, 4)

                HStack(spacing: 8) {
                    HStack(spacing: 3) {
                        ForEach(0..<3, id: \.self) { index in
                            Circle().fill(index < song.difficulty ? tone : PianoColors.dim).frame(width: 6, height: 6)
                        }
                    }
                    Text(song.difficultyLabel).font(.system(size: 12, weight: .medium)).foregroundStyle(tone)
                    Text("· \(formatDuration(song.durationMs))").font(.system(size: 12)).foregroundStyle(PianoColors.muted)
                    Spacer(minLength: 0)

                    if let best = song.bestScore {
                        Stars(score: best, size: 13)
                        Text("\(best)%").font(.system(size: 12, weight: .semibold)).foregroundStyle(PianoColors.text)
                    } else {
                        Text(Strings.songNew)
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(PianoColors.skyText)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 2)
                            .background(PianoColors.skyFill, in: RoundedRectangle(cornerRadius: 8))
                    }
                }
                .lineLimit(1)
                .padding(EdgeInsets(top: 4, leading: 4, bottom: 2, trailing: 4))
            }
            .padding(10)
            .background(PianoColors.panel, in: RoundedRectangle(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(PianoColors.line, lineWidth: 1))
            .contentShape(RoundedRectangle(cornerRadius: 16))
        }
        .buttonStyle(PressStyle())
    }

    private func formatDuration(_ milliseconds: Int) -> String {
        let seconds = (milliseconds + 500) / 1000
        return String(format: "%d:%02d", seconds / 60, seconds % 60)
    }
}

/** The opening of the melody as short dashes: time runs right, pitch runs up. */
private struct MelodyStrip: View {
    let preview: [Int]
    let color: Color

    var body: some View {
        Canvas { context, size in
            guard let lowest = preview.min(), let highest = preview.max() else { return }

            let range = CGFloat(max(highest - lowest, 1))
            let step = size.width / CGFloat(preview.count)
            let stroke: CGFloat = 5

            for (index, midi) in preview.enumerated() {
                let y = size.height - stroke / 2 - CGFloat(midi - lowest) / range * (size.height - stroke)
                var path = Path()
                path.move(to: CGPoint(x: CGFloat(index) * step, y: y))
                path.addLine(to: CGPoint(x: CGFloat(index) * step + step * 0.55, y: y))
                context.stroke(path, with: .color(color), style: StrokeStyle(lineWidth: stroke, lineCap: .round))
            }
        }
    }
}
