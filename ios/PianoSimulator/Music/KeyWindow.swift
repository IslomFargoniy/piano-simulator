import Foundation

/** Which slice of the 88 keys is on screen. `fits` is false when a song is wider than the screen. */
nonisolated struct KeyWindow: Equatable, Sendable {
    var firstWhite: Int
    var whiteCount: Int
    var fits = true

    var lowestMidi: Int { Notes.whiteKeys[firstWhite] }
    var highestMidi: Int { Notes.whiteKeys[firstWhite + whiteCount - 1] }
    var canShiftDown: Bool { firstWhite > 0 }
    var canShiftUp: Bool { firstWhite < Notes.whiteKeys.count - whiteCount }

    /** The same window moved by whole octaves, kept on the keyboard. */
    func shifted(by octaves: Int) -> KeyWindow {
        var copy = self
        copy.firstWhite = (firstWhite + octaves * Self.whiteKeysPerOctave).clamped(0, Notes.whiteKeys.count - whiteCount)
        return copy
    }

    private static let whiteKeysPerOctave = 7
    private static let minWhiteKeys = 8
    private static let targetKeyWidth = 56.0
    private static let minKeyWidth = 24.0
    private static let maxKeyWidth = 72.0

    /** Free play: as many comfortable keys as fit, centred around middle C. */
    static func forWidth(_ width: Double) -> KeyWindow {
        let count = Int((width / targetKeyWidth).rounded()).clamped(minWhiteKeys, Notes.whiteKeys.count)
        let first = Notes.middleCWhiteIndex - whiteKeysPerOctave * (count / whiteKeysPerOctave / 2)

        return KeyWindow(firstWhite: first.clamped(0, Notes.whiteKeys.count - count), whiteCount: count)
    }

    /** Song mode: the song's whole range with a spare key each side, squeezing keys if needed. */
    static func fitting(_ width: Double, low lowMidi: Int, high highMidi: Int) -> KeyWindow {
        let low = Notes.whiteIndexAtOrBelow(lowMidi)
        let needed = Notes.whiteIndexAtOrAbove(highMidi) - low + 1
        let mostKeys = Int(floor(width / minKeyWidth)).clamped(minWhiteKeys, Notes.whiteKeys.count)
        let count = min(max(needed + 2, Int((width / maxKeyWidth).rounded()), minWhiteKeys), mostKeys)
        let first = low - max(0, (count - needed) / 2)

        return KeyWindow(firstWhite: first.clamped(0, Notes.whiteKeys.count - count), whiteCount: count, fits: needed <= count)
    }
}
