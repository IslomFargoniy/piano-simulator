import AVFoundation
import Observation

/** Something notes can be sent to: the piano, or a fake in tests. */
protocol NoteOutput: AnyObject {
    func noteOn(_ midi: Int, velocity: Float)
    func noteOff(_ midi: Int)
}

/**
 * The app's one piano. Sound is triggered straight from the caller (a touch
 * handler, usually); the observable state here only drives what the keys look
 * like. Call everything from the main actor.
 */
@Observable
final class Piano: NoteOutput {
    enum Status { case loading, ready, failed }

    private(set) var status = Status.loading
    private(set) var loadProgress: Double = 0
    private(set) var activeNotes: Set<Int> = []
    private(set) var sustain = false

    @ObservationIgnored private let engine = AVAudioEngine()
    @ObservationIgnored private var sourceNode: AVAudioSourceNode?
    @ObservationIgnored private var foreground = true
    @ObservationIgnored private var observers: [NSObjectProtocol] = []

    nonisolated static let sampleStep = 3
    nonisolated static let sampleCount = (Notes.midiMax - Notes.midiMin) / sampleStep + 1

    /** A0.mp3, C1.mp3, Ds1.mp3, Fs1.mp3 … C8.mp3: every third key. */
    nonisolated static func sampleName(_ index: Int) -> String {
        let midi = Notes.midiMin + index * sampleStep
        let names = [0: "C", 3: "Ds", 6: "Fs", 9: "A"]

        return "\(names[midi % 12] ?? "C")\(midi / 12 - 1)"
    }

    init() {
        let center = NotificationCenter.default
        observers.append(center.addObserver(forName: AVAudioSession.interruptionNotification, object: nil, queue: .main) { [weak self] note in
            let ended = (note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt).flatMap(AVAudioSession.InterruptionType.init) == .ended
            MainActor.assumeIsolated { if ended { self?.startAudio() } }
        })
        observers.append(center.addObserver(forName: .AVAudioEngineConfigurationChange, object: engine, queue: .main) { [weak self] _ in
            MainActor.assumeIsolated { self?.restartAudio() }
        })
    }

    /** Decode the samples (a few seconds, off the main thread), then start the audio. */
    func load() async {
        status = .loading
        loadProgress = 0

        let count = Self.sampleCount
        let succeeded = await withTaskGroup(of: Bool.self) { group in
            for index in 0..<count {
                group.addTask {
                    await Task.detached(priority: .userInitiated) { Self.loadSample(index) }.value
                }
            }

            var loaded = 0
            var ok = true

            for await result in group {
                ok = ok && result
                loaded += 1
                loadProgress = Double(loaded) / Double(count)
            }

            return ok
        }

        status = succeeded ? .ready : .failed

        if succeeded && foreground {
            startAudio()
        }
    }

    nonisolated private static func loadSample(_ index: Int) -> Bool {
        let name = sampleName(index)
        let sample: DecodedSample

        if let cached = SampleCache.read(name) {
            sample = cached
        } else {
            guard let url = Bundle.main.url(forResource: name, withExtension: "mp3"),
                  let decoded = try? SampleDecoder.decode(url: url)
            else {
                return false
            }

            SampleCache.write(name, decoded)
            sample = decoded
        }

        sample.pcm.withUnsafeBufferPointer { buffer in
            piano_engine_load_sample(Int32(index), buffer.baseAddress, Int32(buffer.count), Int32(sample.sampleRate))
        }

        return true
    }

    /** The app came to the foreground. */
    func resume() {
        foreground = true

        if status == .ready {
            startAudio()
        }
    }

    /** The app left the foreground: silence it and release the audio device. */
    func pause() {
        foreground = false
        allNotesOff()
        engine.pause()
    }

    func noteOn(_ midi: Int, velocity: Float) {
        guard status == .ready, Notes.isPlayable(midi) else {
            return
        }

        piano_engine_note_on(Int32(midi), velocity)
        activeNotes.insert(midi)
    }

    func noteOff(_ midi: Int) {
        guard status == .ready else {
            return
        }

        piano_engine_note_off(Int32(midi))

        if activeNotes.contains(midi) {
            activeNotes.remove(midi)
        }
    }

    func allNotesOff() {
        piano_engine_all_notes_off()

        if !activeNotes.isEmpty {
            activeNotes = []
        }
    }

    func updateSustain(_ enabled: Bool) {
        sustain = enabled
        piano_engine_set_sustain(enabled)
    }

    func setMetronome(_ enabled: Bool, bpm: Int) {
        piano_engine_set_metronome(enabled, Float(bpm))
    }

    private func startAudio() {
        guard foreground, status == .ready else {
            return
        }

        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default, options: [.mixWithOthers])
        try? session.setPreferredIOBufferDuration(0.005)
        try? session.setActive(true)

        if sourceNode == nil {
            let format = engine.outputNode.inputFormat(forBus: 0)
            let mono = AVAudioFormat(standardFormatWithSampleRate: format.sampleRate > 0 ? format.sampleRate : 48_000, channels: 1)!
            let node = Self.makeSourceNode(sampleRate: Float(mono.sampleRate))
            engine.attach(node)
            engine.connect(node, to: engine.mainMixerNode, format: mono)
            sourceNode = node
        }

        if !engine.isRunning {
            engine.prepare()
            try? engine.start()
        }
    }

    /** The output route changed (headphones, AirPlay): rebuild for the new sample rate. */
    private func restartAudio() {
        engine.stop()

        if let sourceNode {
            engine.detach(sourceNode)
        }

        sourceNode = nil
        startAudio()
    }

    /** Built outside the main actor: the block runs on the real-time audio thread. */
    nonisolated private static func makeSourceNode(sampleRate: Float) -> AVAudioSourceNode {
        AVAudioSourceNode { _, _, frameCount, audioBufferList -> OSStatus in
            let buffers = UnsafeMutableAudioBufferListPointer(audioBufferList)

            guard let first = buffers.first, let data = first.mData?.assumingMemoryBound(to: Float.self) else {
                return noErr
            }

            piano_engine_render(data, Int32(frameCount), sampleRate)

            for buffer in buffers.dropFirst() {
                buffer.mData?.copyMemory(from: data, byteCount: Int(frameCount) * MemoryLayout<Float>.size)
            }

            return noErr
        }
    }
}
