package uz.simulator.piano.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import uz.simulator.piano.data.SongNote
import uz.simulator.piano.music.KeyWindow
import uz.simulator.piano.music.Notes
import uz.simulator.piano.music.SongSession
import uz.simulator.piano.ui.theme.PianoColors

/** How much of the song is visible above the keyboard, in song time. */
private const val VISIBLE_MS = 2600f
private const val BLACK_KEY_WIDTH_RATIO = 0.62f
private const val TARGET_LEAD_MS = 60

/**
 * The falling-notes view: each note is a bar that reaches its key on time.
 * [window] must be the keyboard's window so bars land on their keys.
 *
 * @param frame changes every animation frame; reading it here redraws the canvas.
 */
@Composable
fun NoteFall(
    notes: List<SongNote>,
    durationMs: Int,
    window: KeyWindow,
    session: SongSession?,
    frame: LongState,
    modifier: Modifier = Modifier,
    /** Keys the player should press now: their bars at the keyboard turn green. */
    targetNotes: Set<Int> = emptySet(),
) {
    // Clipped: bars slide in from above the stage and must not cover the toolbar.
    Canvas(modifier.clipToBounds()) {
        frame.longValue

        val time = session?.timeMs ?: -SongSession.LEAD_IN_MS
        val states = session?.states
        val whiteWidth = size.width / window.whiteCount
        val pixelsPerMs = size.height / VISIBLE_MS
        val inset = 2.dp.toPx()
        val corner = CornerRadius(5.dp.toPx())
        val minHeight = 8.dp.toPx()

        for (index in 0..window.whiteCount) {
            val midi = Notes.WHITE_KEYS.getOrNull(window.firstWhite + index) ?: break

            if (midi % 12 == 0) {
                drawRect(PianoColors.LaneLine, Offset(index * whiteWidth, 0f), Size(1.dp.toPx(), size.height))
            }
        }

        // White-key notes first, so the narrower black-key notes stay on top.
        for (drawBlack in listOf(false, true)) {
            notes.forEachIndexed { index, note ->
                val black = Notes.isBlack(note.midi)

                if (black != drawBlack) {
                    return@forEachIndexed
                }

                val bottom = size.height - ((note.start - time) * pixelsPerMs).toFloat()
                val top = bottom - note.duration * pixelsPerMs

                if (bottom < 0 || top > size.height) {
                    return@forEachIndexed
                }

                val whiteIndex = Notes.WHITE_KEYS.indexOf(if (black) note.midi - 1 else note.midi) - window.firstWhite
                val width = whiteWidth * (if (black) BLACK_KEY_WIDTH_RATIO else 1f)
                val left = if (black) (whiteIndex + 1) * whiteWidth - width / 2 else whiteIndex * whiteWidth

                if (left + width <= 0 || left >= size.width) {
                    return@forEachIndexed
                }

                val state = states?.get(index)
                val height = maxOf(bottom - top, minHeight)

                drawRoundRect(
                    color = when {
                        state == SongSession.NOTE_HIT -> PianoColors.Emerald
                        state == SongSession.NOTE_MISSED -> PianoColors.Red
                        state == SongSession.NOTE_PENDING && note.midi in targetNotes && note.start <= time + TARGET_LEAD_MS ->
                            PianoColors.Emerald
                        note.isLeftHand -> PianoColors.Violet
                        else -> PianoColors.Sky
                    },
                    topLeft = Offset(left + inset, bottom - height),
                    size = Size(width - inset * 2, height),
                    cornerRadius = corner,
                    alpha = if (state == SongSession.NOTE_AUTO) 0.45f else 1f,
                )
            }
        }

        val progressHeight = 3.dp.toPx()
        drawRect(PianoColors.LaneLine, Offset.Zero, Size(size.width, progressHeight))
        drawRect(
            PianoColors.Sky,
            Offset.Zero,
            Size(size.width * (time / durationMs).toFloat().coerceIn(0f, 1f), progressHeight),
        )
    }
}
