import SwiftUI

let controlHeight: CGFloat = 44

/** The toolbar button of the design: 44pt tall, outlined; filled light when primary, tinted when selected. */
struct BarButton<Label: View>: View {
    var selected = false
    var primary = false
    var enabled = true
    var round = false
    /** Stretch to the width offered, like a full-width form button. */
    var fill = false
    var horizontalPadding: CGFloat = 14
    let action: () -> Void
    @ViewBuilder let label: () -> Label

    var body: some View {
        Button {
            action()
        } label: {
            HStack(spacing: 8) { label() }
                .font(.system(size: 14, weight: primary ? .semibold : .medium))
                .padding(.horizontal, horizontalPadding)
                .frame(minWidth: controlHeight, maxWidth: fill ? .infinity : nil, minHeight: controlHeight, maxHeight: controlHeight)
                .foregroundStyle(primary ? PianoColors.ground : enabled ? PianoColors.text : PianoColors.muted)
                .background(background, in: shape)
                .overlay {
                    if !primary {
                        shape.strokeBorder(selected ? PianoColors.sky : PianoColors.line, lineWidth: 1)
                    }
                }
                .contentShape(shape)
        }
        .buttonStyle(PressStyle())
        .disabled(!enabled)
    }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: round ? controlHeight / 2 : 10)
    }

    private var background: Color {
        primary ? PianoColors.text : selected ? PianoColors.skyFill : PianoColors.panel
    }
}

/** A square (or round) 44pt button holding one icon. */
struct IconBarButton: View {
    let systemImage: String
    let label: String
    var round = false
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button {
            action()
        } label: {
            Image(systemName: systemImage)
                .font(.system(size: 17, weight: .medium))
                .frame(width: controlHeight, height: controlHeight)
                .foregroundStyle(enabled ? PianoColors.text : PianoColors.dim)
                .background(PianoColors.panel, in: shape)
                .overlay(shape.strokeBorder(PianoColors.line, lineWidth: 1))
                .contentShape(shape)
        }
        .buttonStyle(PressStyle())
        .disabled(!enabled)
        .accessibilityLabel(label)
    }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: round ? controlHeight / 2 : 10)
    }
}

/** A row of joined buttons where exactly one is chosen. */
struct Segmented: View {
    let options: [String]
    let selectedIndex: Int
    var minWidth: CGFloat = 0
    let onSelect: (Int) -> Void

    var body: some View {
        HStack(spacing: -1) {
            ForEach(options.indices, id: \.self) { index in
                let selected = index == selectedIndex
                let shape = UnevenRoundedRectangle(
                    topLeadingRadius: index == 0 ? 10 : 0,
                    bottomLeadingRadius: index == 0 ? 10 : 0,
                    bottomTrailingRadius: index == options.count - 1 ? 10 : 0,
                    topTrailingRadius: index == options.count - 1 ? 10 : 0
                )

                Button { onSelect(index) } label: {
                    Text(options[index])
                        .font(.system(size: 14, weight: .medium))
                        .padding(.horizontal, 12)
                        .frame(minWidth: minWidth, minHeight: controlHeight, maxHeight: controlHeight)
                        .foregroundStyle(selected ? PianoColors.ground : PianoColors.text)
                        .background(selected ? PianoColors.text : PianoColors.panel, in: shape)
                        .overlay(shape.strokeBorder(selected ? PianoColors.text : PianoColors.line, lineWidth: 1))
                        .contentShape(shape)
                }
                .buttonStyle(PressStyle())
                .zIndex(selected ? 1 : 0)
                .accessibilityAddTraits(selected ? .isSelected : [])
            }
        }
    }
}

struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.opacity(configuration.isPressed ? 0.7 : 1)
    }
}

struct Stars: View {
    let score: Int
    var size: CGFloat = 14

    var body: some View {
        let earned = SongSession.stars(for: score)

        HStack(spacing: size / 7) {
            ForEach(0..<3, id: \.self) { index in
                Image(systemName: "star.fill")
                    .font(.system(size: size))
                    .foregroundStyle(index < earned ? PianoColors.amber : PianoColors.dim)
            }
        }
        .accessibilityElement()
        .accessibilityLabel(Strings.resultStars(earned))
    }
}

/** The logo of the sign-in screen: three keys hanging in a tile, the middle one lit. */
struct KeysMark: View {
    var body: some View {
        HStack(alignment: .top, spacing: 3) {
            ForEach([PianoColors.keyWhite, PianoColors.sky, PianoColors.keyWhite].indices, id: \.self) { index in
                UnevenRoundedRectangle(bottomLeadingRadius: 3, bottomTrailingRadius: 3)
                    .fill(index == 1 ? PianoColors.sky : PianoColors.keyWhite)
                    .frame(width: 10, height: 32)
            }
        }
        .padding(.top, 12)
        .frame(width: 56, height: 56, alignment: .top)
        .background(PianoColors.panel, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).strokeBorder(PianoColors.line, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 14))
        .accessibilityHidden(true)
    }
}
