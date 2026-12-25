import SwiftUI

/** The palette of the design canvas: a dark stage with coloured notes (same as Android). */
enum PianoColors {
    static let ground = Color(hex: 0x0B0F17)
    static let stage = Color(hex: 0x05070B)
    static let panel = Color(hex: 0x111827)
    static let line = Color(hex: 0x263041)
    static let laneLine = Color(hex: 0x1F2937)
    static let text = Color(hex: 0xE5E7EB)
    static let muted = Color(hex: 0x9CA3AF)
    static let dim = Color(hex: 0x374151)
    static let felt = Color(hex: 0x7F1D1D)

    static let keyWhite = Color(hex: 0xF9FAFB)
    static let keyBlack = Color(hex: 0x111827)
    static let keyLabel = Color(hex: 0x374151)

    static let sky = Color(hex: 0x38BDF8)
    static let skyDeep = Color(hex: 0x0284C7)
    static let skyFill = Color(hex: 0x10283A)
    static let skyText = Color(hex: 0x7DD3FC)
    static let violet = Color(hex: 0xC084FC)
    static let emerald = Color(hex: 0x34D399)
    static let emeraldDeep = Color(hex: 0x059669)
    static let amber = Color(hex: 0xFBBF24)
    static let red = Color(hex: 0xF87171)
}

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}
