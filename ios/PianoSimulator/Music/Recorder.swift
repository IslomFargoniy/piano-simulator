import Foundation
import Observation

/**
 * Records what is played in free play (notes and pedal, timed from the first
 * event) and plays the take back through the same piano.
 */
@Observable
final class Recorder {
    enum State { case idle, recording, playing }

    private enum Event {
        case noteOn(time: Int, midi: Int, velocity: Float)
        case noteOff(time: Int, midi: Int)
        case pedal(time: Int, down: Bool)

        var time: Int {
            switch self {
            case let .noteOn(time, _, _), let .noteOff(time, _), let .pedal(time, _): time
            }
        }
    }

    private(set) var state = State.idle
    private(set) var hasTake = false
    /** Milliseconds into the recording or playback, for the timer on screen. */
    private(set) var elapsedMs = 0

    @ObservationIgnored private let piano: Piano
    @ObservationIgnored private var buffer: [Event] = []
    @ObservationIgnored private var take: [Event] = []
    @ObservationIgnored private var clockStart: Date?
    @ObservationIgnored private var task: Task<Void, Never>?

    private static let timerStepMs = 200
    private static let tailMs = 600

    init(piano: Piano) {
        self.piano = piano
    }

    func startRecording() {
        stopPlayback()
        buffer.removeAll()
        clockStart = nil
        elapsedMs = 0
        state = .recording
        task = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(for: .milliseconds(Self.timerStepMs))
                guard let self else { return }
                self.elapsedMs = self.clockStart.map { Int(Date().timeIntervalSince($0) * 1000) } ?? 0
            }
        }
    }

    func stopRecording() {
        guard state == .recording else { return }

        task?.cancel()

        let stopTime = clockStart.map { Int(Date().timeIntervalSince($0) * 1000) } ?? 0
        // Keys still held when recording stops get a note-off at the stop time.
        var open: Set<Int> = []
        for event in buffer {
            switch event {
            case let .noteOn(_, midi, _): open.insert(midi)
            case let .noteOff(_, midi): open.remove(midi)
            case .pedal: break
            }
        }

        take = buffer + open.sorted().map { .noteOff(time: stopTime, midi: $0) }
        hasTake = !take.isEmpty
        elapsedMs = stopTime
        state = .idle
    }

    func noteOn(_ midi: Int, velocity: Float) { capture { .noteOn(time: $0, midi: midi, velocity: velocity) } }

    func noteOff(_ midi: Int) { capture { .noteOff(time: $0, midi: midi) } }

    func pedal(_ down: Bool) { capture { .pedal(time: $0, down: down) } }

    func play() {
        guard !take.isEmpty, state != .recording else { return }

        stopPlayback()
        state = .playing
        let take = take
        task = Task { [weak self] in
            let start = Date()

            for event in take {
                let wait = event.time - Int(Date().timeIntervalSince(start) * 1000)

                if wait > 0 {
                    try? await Task.sleep(for: .milliseconds(wait))
                }

                guard !Task.isCancelled, let self else { return }

                self.elapsedMs = event.time

                switch event {
                case let .noteOn(_, midi, velocity): self.piano.noteOn(midi, velocity: velocity)
                case let .noteOff(_, midi): self.piano.noteOff(midi)
                case let .pedal(_, down): self.piano.updateSustain(down)
                }
            }

            try? await Task.sleep(for: .milliseconds(Self.tailMs))
            guard !Task.isCancelled else { return }
            self?.finishPlayback()
        }
    }

    func stopPlayback() {
        if state == .playing {
            task?.cancel()
            finishPlayback()
        }
    }

    func clear() {
        stopPlayback()
        take = []
        hasTake = false
        elapsedMs = 0
    }

    private func finishPlayback() {
        piano.updateSustain(false)
        piano.allNotesOff()
        elapsedMs = take.last?.time ?? 0
        state = .idle
    }

    private func capture(_ event: (Int) -> Event) {
        guard state == .recording else { return }

        let now = Date()
        let start = clockStart ?? now
        clockStart = start
        buffer.append(event(Int(now.timeIntervalSince(start) * 1000)))
    }
}
