nonisolated enum Notes {
    static let midiMin = 21 // A0
    static let midiMax = 108 // C8
    static let middleC = 60

    private static let names = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
    private static let blackPitchClasses: Set<Int> = [1, 3, 6, 8, 10]

    static func isBlack(_ midi: Int) -> Bool { blackPitchClasses.contains(midi % 12) }

    static func isPlayable(_ midi: Int) -> Bool { (midiMin...midiMax).contains(midi) }

    /** "C4", "F#3". */
    static func name(_ midi: Int) -> String { "\(names[midi % 12])\(midi / 12 - 1)" }

    /** "C", "F#": the name without its octave. */
    static func pitchClass(_ midi: Int) -> String { names[midi % 12] }

    /** Every white key of an 88-key piano, lowest first (52 keys). */
    static let whiteKeys: [Int] = (midiMin...midiMax).filter { !isBlack($0) }

    static let middleCWhiteIndex: Int = whiteKeys.firstIndex(of: middleC)!

    static func whiteIndexAtOrBelow(_ midi: Int) -> Int {
        clampedIndex(of: isBlack(midi) ? midi - 1 : midi)
    }

    static func whiteIndexAtOrAbove(_ midi: Int) -> Int {
        clampedIndex(of: isBlack(midi) ? midi + 1 : midi)
    }

    private static func clampedIndex(of midi: Int) -> Int {
        if let index = whiteKeys.firstIndex(of: midi) {
            return index
        }

        return midi < midiMin ? 0 : whiteKeys.count - 1
    }
}

extension Comparable {
    nonisolated func clamped(_ low: Self, _ high: Self) -> Self { min(max(self, low), high) }
}
