import SwiftUI

/** How much of the song is visible above the keyboard, in song time. */
private let visibleMs = 2600.0
private let blackKeyWidthRatio: CGFloat = 0.62
private let targetLeadMs = 60

/**
 * The falling-notes view: each note is a bar that reaches its key on time.
 * `window` must be the keyboard's window so bars land on their keys.
 * `frame` changes every animation frame, which redraws the canvas.
 */
struct NoteFall: View {
    let notes: [SongNote]
    let durationMs: Int
    let window: KeyWindow
    let session: SongSession?
    let frame: Int
    var targetNotes: Set<Int> = []

    var body: some View {
        Canvas { context, size in
            _ = frame

            let time = session?.timeMs ?? -SongSession.leadInMs
            let states = session?.states
            let whiteWidth = size.width / CGFloat(window.whiteCount)
            let pixelsPerMs = size.height / visibleMs
            let inset: CGFloat = 2
            let minHeight: CGFloat = 8

            for index in 0...window.whiteCount {
                let white = window.firstWhite + index
                guard white < Notes.whiteKeys.count else { break }

                if Notes.whiteKeys[white] % 12 == 0 {
                    context.fill(Path(CGRect(x: CGFloat(index) * whiteWidth, y: 0, width: 1, height: size.height)), with: .color(PianoColors.laneLine))
                }
            }

            // White-key notes first, so the narrower black-key notes stay on top.
            for drawBlack in [false, true] {
                for (index, note) in notes.enumerated() {
                    let black = Notes.isBlack(note.midi)
                    guard black == drawBlack else { continue }

                    let bottom = size.height - CGFloat((Double(note.start) - time) * pixelsPerMs)
                    let top = bottom - CGFloat(Double(note.duration) * pixelsPerMs)

                    if bottom < 0 || top > size.height { continue }

                    guard let whiteKey = Notes.whiteKeys.firstIndex(of: black ? note.midi - 1 : note.midi) else { continue }

                    let whiteIndex = CGFloat(whiteKey - window.firstWhite)
                    let width = whiteWidth * (black ? blackKeyWidthRatio : 1)
                    let left = black ? (whiteIndex + 1) * whiteWidth - width / 2 : whiteIndex * whiteWidth

                    if left + width <= 0 || left >= size.width { continue }

                    let state = states?[index]
                    let height = max(bottom - top, minHeight)
                    let color: Color = switch true {
                    case state == SongSession.noteHit: PianoColors.emerald
                    case state == SongSession.noteMissed: PianoColors.red
                    case state == SongSession.notePending && targetNotes.contains(note.midi) && Double(note.start) <= time + Double(targetLeadMs): PianoColors.emerald
                    case note.isLeftHand: PianoColors.violet
                    default: PianoColors.sky
                    }

                    let rect = CGRect(x: left + inset, y: bottom - height, width: width - inset * 2, height: height)
                    context.opacity = state == SongSession.noteAuto ? 0.45 : 1
                    context.fill(Path(roundedRect: rect, cornerRadius: 5), with: .color(color))
                    context.opacity = 1
                }
            }

            let progress = durationMs > 0 ? (time / Double(durationMs)).clamped(0, 1) : 0
            context.fill(Path(CGRect(x: 0, y: 0, width: size.width, height: 3)), with: .color(PianoColors.laneLine))
            context.fill(Path(CGRect(x: 0, y: 0, width: size.width * progress, height: 3)), with: .color(PianoColors.sky))
        }
        .clipped()
        .accessibilityHidden(true)
    }
}
