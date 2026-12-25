import Foundation

/**
 * Listen — the app plays the song.
 * Wait   — the song stops at every note until the player presses it.
 * Rhythm — the song keeps going; notes must be hit on time.
 */
nonisolated enum PracticeMode: CaseIterable, Sendable { case wait, rhythm, listen }

nonisolated enum PracticeHand: CaseIterable, Sendable { case both, right, left }

nonisolated struct SessionResult: Equatable, Sendable {
    let score: Int
    let hits: Int
    let wrong: Int
    let missed: Int
    let total: Int
}

/**
 * One practice run over a song. Feed it the clock with `tick` every frame and
 * the player's key presses with `notePlayed`; it plays the accompaniment
 * through `output`, keeps score and says which keys to light up.
 */
final class SongSession {
    static let notePending: UInt8 = 0
    static let noteHit: UInt8 = 1
    static let noteMissed: UInt8 = 2
    static let noteAuto: UInt8 = 3

    static let leadInMs = 2000.0
    private static let tailMs = 600
    private static let chordToleranceMs = 40
    private static let hitWindowMs = 260
    private static let targetLeadMs = 60
    private static let autoVelocity: Float = 0.7
    private static let maxFrameMs = 100.0

    /** Zero to three stars for a score out of 100. */
    nonisolated static func stars(for score: Int) -> Int {
        switch score {
        case 90...: 3
        case 70...: 2
        case 40...: 1
        default: 0
        }
    }

    let notes: [SongNote]
    private let mode: PracticeMode
    /** Playback rate: 1 is the song's own tempo. */
    private let speed: Double
    private weak var output: NoteOutput?

    /** Song time in milliseconds; negative during the lead-in. */
    private(set) var timeMs: Double = -leadInMs
    /** One note* state per song note. */
    private(set) var states: [UInt8]
    /** Keys the player should press now. */
    private(set) var targets: Set<Int> = []
    private(set) var finished = false
    /** Set when the run finishes; nil for Listen, which is not scored. */
    private(set) var result: SessionResult?

    private let playerNote: [Bool]
    private let endTime: Int
    private var lastTickMs: Double?
    private var next = 0
    private var missCursor = 0
    private var waiting: Set<Int> = []
    private var sounding: [(midi: Int, end: Int)] = []
    private var hits = 0
    private var wrong = 0
    private var missed = 0

    init(notes: [SongNote], mode: PracticeMode, hand: PracticeHand, speed: Double, output: NoteOutput) {
        self.notes = notes
        self.mode = mode
        self.speed = speed
        self.output = output
        states = [UInt8](repeating: Self.notePending, count: notes.count)
        playerNote = notes.map { note in
            guard mode != .listen else { return false }

            switch hand {
            case .both: return true
            case .left: return note.isLeftHand
            case .right: return !note.isLeftHand
            }
        }
        endTime = notes.map { $0.start + $0.duration }.max() ?? 0
    }

    /** Advance the song. `nowMs` is any steadily increasing clock. */
    func tick(_ nowMs: Double) {
        guard !finished else { return }

        let delta = lastTickMs.map { (nowMs - $0).clamped(0, Self.maxFrameMs) } ?? 0
        lastTickMs = nowMs

        if waiting.isEmpty {
            timeMs += delta * speed
        }

        sounding.removeAll { entry in
            let due = Double(entry.end) <= timeMs
            if due { output?.noteOff(entry.midi) }
            return due
        }

        while waiting.isEmpty, next < notes.count, Double(notes[next].start) <= timeMs {
            let index = next
            next += 1

            if !playerNote[index] {
                autoPlay(index)
                continue
            }

            if mode != .wait {
                continue
            }

            // Stop the song on this note and on the rest of its chord.
            let chordEnd = notes[index].start + Self.chordToleranceMs
            waiting.insert(index)

            while next < notes.count, notes[next].start <= chordEnd {
                if playerNote[next] { waiting.insert(next) } else { autoPlay(next) }
                next += 1
            }

            timeMs = Double(notes[index].start)
        }

        if mode == .rhythm {
            while missCursor < notes.count, Double(notes[missCursor].start) < timeMs - Double(Self.hitWindowMs) {
                if playerNote[missCursor], states[missCursor] == Self.notePending {
                    states[missCursor] = Self.noteMissed
                    missed += 1
                }

                missCursor += 1
            }
        }

        targets = currentTargets()

        if next >= notes.count, waiting.isEmpty, timeMs > Double(endTime + Self.tailMs) {
            finish()
        }
    }

    /** The player pressed a key. */
    func notePlayed(_ midi: Int) {
        guard !finished, mode != .listen else { return }

        if mode == .wait {
            guard !waiting.isEmpty else { return }

            if let match = waiting.sorted().first(where: { notes[$0].midi == midi }) {
                states[match] = Self.noteHit
                hits += 1
                waiting.remove(match)
                targets = currentTargets()
            } else {
                wrong += 1
            }

            return
        }

        var index = missCursor

        while index < notes.count, Double(notes[index].start) <= timeMs + Double(Self.hitWindowMs) {
            if playerNote[index], states[index] == Self.notePending, notes[index].midi == midi {
                states[index] = Self.noteHit
                hits += 1
                return
            }

            index += 1
        }

        wrong += 1
    }

    /** Release everything the session itself is holding down. */
    func stop() {
        for entry in sounding { output?.noteOff(entry.midi) }
        sounding.removeAll()
        targets = []
        finished = true
    }

    private func autoPlay(_ index: Int) {
        let note = notes[index]
        output?.noteOn(note.midi, velocity: Self.autoVelocity)
        sounding.append((note.midi, note.start + note.duration))
        states[index] = Self.noteAuto
    }

    private func currentTargets() -> Set<Int> {
        switch mode {
        case .listen:
            return []
        case .wait:
            return Set(waiting.map { notes[$0].midi })
        case .rhythm:
            var result: Set<Int> = []
            var index = missCursor

            while index < notes.count, Double(notes[index].start) <= timeMs + Double(Self.targetLeadMs) {
                if playerNote[index], states[index] == Self.notePending {
                    result.insert(notes[index].midi)
                }

                index += 1
            }

            return result
        }
    }

    private func finish() {
        let total = playerNote.filter { $0 }.count

        if total > 0 {
            let earned = mode == .wait ? total : hits
            result = SessionResult(
                score: Int((100.0 * Double(earned) / Double(total + wrong)).rounded()),
                hits: hits,
                wrong: wrong,
                missed: missed,
                total: total
            )
        }

        stop()
    }
}
