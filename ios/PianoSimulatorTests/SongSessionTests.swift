import Testing
@testable import PianoSimulator

@MainActor private final class FakeOutput: NoteOutput {
    var on: [Int] = []
    var off: [Int] = []

    func noteOn(_ midi: Int, velocity: Float) { on.append(midi) }
    func noteOff(_ midi: Int) { off.append(midi) }
}

private func note(_ midi: Int, _ start: Int, hand: String = "right") -> SongNote {
    SongNote(midi: midi, start: start, duration: 400, hand: hand)
}

/** Runs the clock in 16 ms frames until the session ends (or a limit). */
@MainActor private func run(_ session: SongSession, from: Double = 0, until limit: Double = 20_000, onFrame: (Double) -> Void = { _ in }) {
    var now = from
    while !session.finished && now < limit {
        session.tick(now)
        onFrame(now)
        now += 16
    }
}

@MainActor
struct SongSessionTests {
    @Test func waitModeStopsUntilTheNoteIsPlayed() {
        let output = FakeOutput()
        let session = SongSession(notes: [note(60, 0), note(62, 500)], mode: .wait, hand: .both, speed: 1, output: output)

        run(session, until: 5_000)
        #expect(!session.finished)
        #expect(session.targets == [60])

        session.notePlayed(61)
        session.notePlayed(60)
        run(session, from: 5_000, until: 10_000)
        #expect(session.targets == [62])

        session.notePlayed(62)
        run(session, from: 10_000)

        #expect(session.result == SessionResult(score: 67, hits: 2, wrong: 1, missed: 0, total: 2))
    }

    @Test func rhythmModeCountsMissedNotes() {
        let session = SongSession(notes: [note(60, 0), note(64, 1000)], mode: .rhythm, hand: .both, speed: 1, output: FakeOutput())

        var pressed = false
        run(session) { _ in
            if !pressed, session.timeMs >= 990 {
                session.notePlayed(64)
                pressed = true
            }
        }

        #expect(session.result?.hits == 1)
        #expect(session.result?.missed == 1)
        #expect(session.result?.score == 50)
    }

    @Test func otherHandIsPlayedAutomatically() {
        let output = FakeOutput()
        let session = SongSession(notes: [note(48, 0, hand: "left"), note(60, 0)], mode: .wait, hand: .right, speed: 1, output: output)

        run(session, until: 3_000)

        #expect(output.on == [48])
        #expect(session.targets == [60])
    }

    @Test func listenIsNotScored() {
        let output = FakeOutput()
        let session = SongSession(notes: [note(60, 0)], mode: .listen, hand: .both, speed: 1, output: output)

        run(session)

        #expect(session.finished)
        #expect(session.result == nil)
        #expect(output.on == [60])
        #expect(output.off == [60])
    }

    @Test func starsFollowTheScore() {
        #expect([100, 90, 89, 70, 69, 40, 39].map(SongSession.stars(for:)) == [3, 3, 2, 2, 1, 1, 0])
    }
}

struct KeyWindowTests {
    @Test func freePlayIsCentredOnMiddleC() {
        let window = KeyWindow.forWidth(56 * 15)
        #expect(window.whiteCount == 15)
        #expect((window.lowestMidi...window.highestMidi).contains(60))
    }

    @Test func songWindowCoversTheRange() {
        let window = KeyWindow.fitting(800, low: 55, high: 79)
        #expect(window.fits)
        #expect(window.lowestMidi <= 55 && window.highestMidi >= 79)
    }

    @Test func wideSongDoesNotFit() {
        let window = KeyWindow.fitting(400, low: 21, high: 108)
        #expect(!window.fits)
        #expect(window.shifted(by: 100).canShiftUp == false)
    }
}

struct SampleDecoderTests {
    @Test func trimCutsSilenceAndFadesOut() {
        let rate = 1000
        let pcm = [Int16](repeating: 0, count: 50) + [Int16](repeating: 10_000, count: 500) + [Int16](repeating: 0, count: 300)
        let sample = SampleDecoder.trim(pcm, sampleRate: rate)

        #expect(sample.pcm.count == 502) // 2 ms preroll at 1 kHz, tail silence gone
        #expect(sample.pcm.last == 0)
    }

    @Test func sampleNamesMatchTheBundledFiles() {
        #expect(Piano.sampleName(0) == "A0")
        #expect(Piano.sampleName(1) == "C1")
        #expect(Piano.sampleName(2) == "Ds1")
        #expect(Piano.sampleName(29) == "C8")
    }
}
