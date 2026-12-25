import SwiftUI
import UIKit

private let blackKeyWidthRatio: CGFloat = 0.62
private let blackKeyHeightRatio: CGFloat = 0.6
private let minVelocity: Float = 0.45

/** The keys of one window, with where each black key sits. */
struct KeyLayout: Equatable {
    let whites: [Int]
    /** A black key sits on the boundary after white key `index`; the last white key gets none. */
    let blacks: [(index: Int, midi: Int)]

    init(_ window: KeyWindow) {
        whites = Array(Notes.whiteKeys[window.firstWhite..<(window.firstWhite + window.whiteCount)])
        blacks = whites.dropLast().enumerated().compactMap { index, midi in
            Notes.isBlack(midi + 1) ? (index, midi + 1) : nil
        }
    }

    static func == (lhs: KeyLayout, rhs: KeyLayout) -> Bool { lhs.whites == rhs.whites }

    /** The key under a point, and how loud: pressing nearer the front edge plays louder. */
    func hit(_ point: CGPoint, in size: CGSize) -> (midi: Int, velocity: Float) {
        let whiteWidth = size.width / CGFloat(whites.count)
        let blackHeight = size.height * blackKeyHeightRatio
        let y = point.y.clamped(0, size.height)

        if y < blackHeight {
            let halfBlack = whiteWidth * blackKeyWidthRatio / 2

            for black in blacks where abs(point.x - CGFloat(black.index + 1) * whiteWidth) <= halfBlack {
                return (black.midi, velocity(y / blackHeight))
            }
        }

        let index = Int(point.x / whiteWidth).clamped(0, whites.count - 1)
        return (whites[index], velocity(y / size.height))
    }

    private func velocity(_ depth: CGFloat) -> Float {
        minVelocity + (1 - minVelocity) * Float(depth.clamped(0, 1))
    }
}

/**
 * The on-screen keys. Every finger is tracked on its own, so chords work, and
 * sliding onto a neighbouring key plays it (glissando). `onNoteOn` is called
 * straight from the touch event, before any redraw, to keep latency low.
 */
struct PianoKeyboard: View {
    let window: KeyWindow
    let activeNotes: Set<Int>
    var targetNotes: Set<Int> = []
    var showNoteNames = false
    let onNoteOn: (Int, Float) -> Void
    let onNoteOff: (Int) -> Void

    var body: some View {
        let layout = KeyLayout(window)

        Canvas { context, size in
            let whiteWidth = size.width / CGFloat(layout.whites.count)
            let corner: CGFloat = 6
            let gap: CGFloat = 1

            for (index, midi) in layout.whites.enumerated() {
                // Taller than the canvas, so only the bottom corners show as round.
                let rect = CGRect(x: CGFloat(index) * whiteWidth + gap / 2, y: -corner, width: whiteWidth - gap, height: size.height + corner)
                context.fill(Path(roundedRect: rect, cornerRadius: corner), with: .color(color(midi, PianoColors.keyWhite, PianoColors.sky, PianoColors.emerald)))

                let isC = midi % 12 == 0

                if isC || showNoteNames {
                    let text = context.resolve(
                        Text(isC ? Notes.name(midi) : Notes.pitchClass(midi))
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(PianoColors.keyLabel)
                    )
                    let measured = text.measure(in: size)

                    if measured.width < whiteWidth {
                        context.draw(text, at: CGPoint(x: CGFloat(index) * whiteWidth + whiteWidth / 2, y: size.height - 8 - measured.height / 2))
                    }
                }
            }

            let blackWidth = whiteWidth * blackKeyWidthRatio

            for black in layout.blacks {
                let rect = CGRect(x: CGFloat(black.index + 1) * whiteWidth - blackWidth / 2, y: -corner, width: blackWidth, height: size.height * blackKeyHeightRatio + corner)
                context.fill(Path(roundedRect: rect, cornerRadius: corner), with: .color(color(black.midi, PianoColors.keyBlack, PianoColors.skyDeep, PianoColors.emeraldDeep)))
            }
        }
        .clipped()
        .overlay {
            TouchSurface(layout: layout, onNoteOn: onNoteOn, onNoteOff: onNoteOff)
        }
        .accessibilityElement()
        .accessibilityLabel("\(Notes.name(window.lowestMidi))–\(Notes.name(window.highestMidi))")
    }

    private func color(_ midi: Int, _ idle: Color, _ pressed: Color, _ target: Color) -> Color {
        if activeNotes.contains(midi) { return pressed }
        if targetNotes.contains(midi) { return target }
        return idle
    }
}

/** A transparent UIKit view that follows every finger on the keys. */
private struct TouchSurface: UIViewRepresentable {
    let layout: KeyLayout
    let onNoteOn: (Int, Float) -> Void
    let onNoteOff: (Int) -> Void

    func makeUIView(context: Context) -> TouchView {
        let view = TouchView()
        view.isMultipleTouchEnabled = true
        view.backgroundColor = .clear
        return view
    }

    func updateUIView(_ view: TouchView, context: Context) {
        if view.layout != layout {
            // The window changed under the player's fingers: let the notes go.
            view.releaseAll()
        }

        view.layout = layout
        view.onNoteOn = onNoteOn
        view.onNoteOff = onNoteOff
    }

    static func dismantleUIView(_ view: TouchView, coordinator: ()) {
        view.releaseAll()
    }
}

final class TouchView: UIView {
    var layout: KeyLayout?
    var onNoteOn: (Int, Float) -> Void = { _, _ in }
    var onNoteOff: (Int) -> Void = { _ in }

    /** Which note each finger is holding right now. */
    private var held: [ObjectIdentifier: Int] = [:]

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) { touches.forEach(track) }
    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) { touches.forEach(track) }
    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) { touches.forEach { release(ObjectIdentifier($0)) } }
    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) { touches.forEach { release(ObjectIdentifier($0)) } }

    func releaseAll() {
        let notes = Set(held.values)
        held.removeAll()
        notes.forEach(onNoteOff)
    }

    private func track(_ touch: UITouch) {
        guard let layout, bounds.width > 0 else { return }

        let id = ObjectIdentifier(touch)
        let (midi, velocity) = layout.hit(touch.location(in: self), in: bounds.size)

        if held[id] != midi {
            release(id)
            held[id] = midi
            onNoteOn(midi, velocity)
        }
    }

    private func release(_ id: ObjectIdentifier) {
        guard let midi = held.removeValue(forKey: id) else { return }

        // Two fingers on one key: it sounds until the last one lifts.
        if !held.values.contains(midi) {
            onNoteOff(midi)
        }
    }
}
