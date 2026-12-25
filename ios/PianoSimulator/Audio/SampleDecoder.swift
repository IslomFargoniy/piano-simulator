import AVFoundation

nonisolated struct DecodedSample: Sendable {
    let pcm: [Int16]
    let sampleRate: Int
}

/**
 * Decodes one MP3 note from the bundle into what the engine keeps in memory:
 * mono 16-bit PCM with the silence before the attack and after the decay cut
 * off, at most ten seconds long. Same rules as the Android decoder.
 */
nonisolated enum SampleDecoder {
    private static let maxSeconds = 10
    private static let attackThreshold: Int32 = 131 // 0.004 of full scale
    private static let tailThreshold: Int32 = 16
    private static let attackSearchSeconds = 0.2
    private static let attackPrerollSeconds = 0.002
    private static let fadeOutSeconds = 0.4

    static func decode(url: URL) throws -> DecodedSample {
        let file = try AVAudioFile(forReading: url, commonFormat: .pcmFormatFloat32, interleaved: false)
        let format = file.processingFormat
        let sampleRate = Int(format.sampleRate)
        // A little more than the limit, so trimming the attack still leaves ten seconds.
        let wanted = AVAudioFrameCount(min(Int64(sampleRate * (maxSeconds + 1)), file.length))

        guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: max(wanted, 1)) else {
            throw CocoaError(.fileReadCorruptFile)
        }

        try file.read(into: buffer, frameCount: wanted)

        let frames = Int(buffer.frameLength)
        let channels = Int(format.channelCount)
        var pcm = [Int16](repeating: 0, count: frames)

        if let data = buffer.floatChannelData {
            for frame in 0..<frames {
                var sum: Float = 0

                for channel in 0..<channels {
                    sum += data[channel][frame]
                }

                let value = (sum / Float(channels)) * 32767
                pcm[frame] = Int16(max(-32768, min(32767, value.rounded())))
            }
        }

        return trim(pcm, sampleRate: sampleRate)
    }

    static func trim(_ pcm: [Int16], sampleRate: Int) -> DecodedSample {
        let frames = pcm.count
        let searchLimit = min(frames, Int(Double(sampleRate) * attackSearchSeconds))
        var start = 0

        for index in 0..<searchLimit where abs(Int32(pcm[index])) > attackThreshold {
            start = max(0, index - Int(Double(sampleRate) * attackPrerollSeconds))
            break
        }

        var length = min(frames - start, sampleRate * maxSeconds)

        while length > 1, abs(Int32(pcm[start + length - 1])) < tailThreshold {
            length -= 1
        }

        var result = Array(pcm[start..<(start + max(length, 0))])
        let fadeLength = min(result.count, Int(Double(sampleRate) * fadeOutSeconds))

        for index in 0..<fadeLength {
            let position = result.count - 1 - index
            result[position] = Int16(Int(result[position]) * index / fadeLength)
        }

        return DecodedSample(pcm: result, sampleRate: sampleRate)
    }
}

/**
 * Decoding thirty MP3s takes a few seconds, so the trimmed PCM is kept in the
 * Caches folder and later launches read it back much faster. iOS may empty the
 * folder at any time; then the notes are simply decoded again.
 */
nonisolated enum SampleCache {
    /** Bump when the trimming rules change, so stale files are ignored. */
    private static let version = 1

    static func read(_ name: String) -> DecodedSample? {
        guard let data = try? Data(contentsOf: file(name)), data.count >= 4 else {
            return nil
        }

        let sampleRate = data.prefix(4).withUnsafeBytes { Int(Int32(littleEndian: $0.loadUnaligned(as: Int32.self))) }
        let body = data.dropFirst(4)
        var pcm = [Int16](repeating: 0, count: body.count / 2)
        _ = pcm.withUnsafeMutableBytes { body.copyBytes(to: $0) }

        return DecodedSample(pcm: pcm.map { Int16(littleEndian: $0) }, sampleRate: sampleRate)
    }

    static func write(_ name: String, _ sample: DecodedSample) {
        var data = Data(capacity: 4 + sample.pcm.count * 2)
        withUnsafeBytes(of: Int32(sample.sampleRate).littleEndian) { data.append(contentsOf: $0) }
        sample.pcm.map(\.littleEndian).withUnsafeBytes { data.append(contentsOf: $0) }

        let target = file(name)
        try? FileManager.default.createDirectory(at: target.deletingLastPathComponent(), withIntermediateDirectories: true)
        try? data.write(to: target, options: .atomic)
    }

    private static func file(_ name: String) -> URL {
        URL.cachesDirectory.appending(path: "samples-v\(version)/\(name).pcm")
    }
}
