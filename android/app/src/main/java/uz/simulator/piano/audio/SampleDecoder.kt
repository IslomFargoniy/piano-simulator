package uz.simulator.piano.audio

import android.content.res.AssetManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min

internal class DecodedSample(val pcm: ShortArray, val sampleRate: Int)

/**
 * Decodes one MP3 note from the assets into what the engine keeps in memory:
 * mono 16-bit PCM with the silence before the attack and after the decay cut
 * off, at most ten seconds long.
 */
internal object SampleDecoder {
    private const val MAX_SECONDS = 10
    private const val ATTACK_THRESHOLD = 131 // 0.004 of full scale
    private const val TAIL_THRESHOLD = 16
    private const val ATTACK_SEARCH_SECONDS = 0.2
    private const val ATTACK_PREROLL_SECONDS = 0.002
    private const val FADE_OUT_SECONDS = 0.4
    private const val TIMEOUT_US = 10_000L

    fun decode(assets: AssetManager, path: String): DecodedSample {
        val extractor = MediaExtractor()
        assets.openFd(path).use { fd ->
            extractor.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
        }

        val format = extractor.getTrackFormat(0)
        extractor.selectTrack(0)

        val codec = MediaCodec.createDecoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME)))
        codec.configure(format, null, null, 0)
        codec.start()

        var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        // A little more than the limit, so trimming the attack still leaves ten seconds.
        val wantedFrames = sampleRate * (MAX_SECONDS + 1)
        var pcm = ShortArray(sampleRate * 4)
        var frames = 0
        var chunk = ShortArray(0)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        try {
            while (!outputDone && frames < wantedFrames) {
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)

                    if (inputIndex >= 0) {
                        val size = extractor.readSampleData(requireNotNull(codec.getInputBuffer(inputIndex)), 0)

                        if (size < 0) {
                            codec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)

                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    sampleRate = codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else if (outputIndex >= 0) {
                    val buffer = requireNotNull(codec.getOutputBuffer(outputIndex))
                    buffer.position(info.offset)
                    buffer.limit(info.offset + info.size)

                    val shorts = buffer.order(ByteOrder.nativeOrder()).asShortBuffer()
                    val count = shorts.remaining()

                    if (chunk.size < count) {
                        chunk = ShortArray(count)
                    }

                    shorts.get(chunk, 0, count)

                    val newFrames = count / channels

                    if (frames + newFrames > pcm.size) {
                        pcm = pcm.copyOf(maxOf(pcm.size * 2, frames + newFrames))
                    }

                    for (frame in 0 until newFrames) {
                        var sum = 0

                        for (channel in 0 until channels) {
                            sum += chunk[frame * channels + channel]
                        }

                        pcm[frames + frame] = (sum / channels).toShort()
                    }

                    frames += newFrames
                    codec.releaseOutputBuffer(outputIndex, false)

                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }
        } finally {
            codec.stop()
            codec.release()
            extractor.release()
        }

        return trim(pcm, frames, sampleRate)
    }

    private fun trim(pcm: ShortArray, frames: Int, sampleRate: Int): DecodedSample {
        val searchLimit = min(frames, (sampleRate * ATTACK_SEARCH_SECONDS).toInt())
        var start = 0

        for (index in 0 until searchLimit) {
            if (abs(pcm[index].toInt()) > ATTACK_THRESHOLD) {
                start = maxOf(0, index - (sampleRate * ATTACK_PREROLL_SECONDS).toInt())
                break
            }
        }

        var length = min(frames - start, sampleRate * MAX_SECONDS)

        while (length > 1 && abs(pcm[start + length - 1].toInt()) < TAIL_THRESHOLD) {
            length--
        }

        val result = pcm.copyOfRange(start, start + maxOf(length, 0))
        val fadeLength = min(result.size, (sampleRate * FADE_OUT_SECONDS).toInt())

        for (index in 0 until fadeLength) {
            val position = result.size - 1 - index
            result[position] = (result[position] * index / fadeLength).toShort()
        }

        return DecodedSample(result, sampleRate)
    }
}

/**
 * Decoding thirty MP3s takes several seconds, so the trimmed PCM is kept in
 * the app's cache folder and later launches read it back in a fraction of
 * that. Android may empty the folder at any time; then the notes are simply
 * decoded again.
 */
internal object SampleCache {
    /** Bump when the trimming rules change, so stale files are ignored. */
    private const val VERSION = 1

    fun read(cacheDir: File, name: String): DecodedSample? = runCatching {
        val buffer = ByteBuffer.wrap(file(cacheDir, name).readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val sampleRate = buffer.int
        val pcm = ShortArray(buffer.remaining() / 2)
        buffer.asShortBuffer().get(pcm)

        DecodedSample(pcm, sampleRate)
    }.getOrNull()

    fun write(cacheDir: File, name: String, sample: DecodedSample) {
        runCatching {
            val buffer = ByteBuffer.allocate(4 + sample.pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            buffer.putInt(sample.sampleRate)
            buffer.asShortBuffer().put(sample.pcm)

            // Written under another name first, so a half-written file is never read.
            val target = file(cacheDir, name)
            val partial = File(target.path + ".part")
            target.parentFile?.mkdirs()
            partial.writeBytes(buffer.array())
            partial.renameTo(target)
        }
    }

    private fun file(cacheDir: File, name: String) = File(cacheDir, "samples-v$VERSION/$name.pcm")
}
