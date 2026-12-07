package uz.simulator.piano.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.simulator.piano.music.KeyWindow
import uz.simulator.piano.music.Notes
import uz.simulator.piano.ui.theme.PianoColors

private const val BLACK_KEY_WIDTH_RATIO = 0.62f
private const val BLACK_KEY_HEIGHT_RATIO = 0.6f
private const val MIN_VELOCITY = 0.45f

/**
 * The on-screen keys. Every finger is tracked on its own, so chords work, and
 * sliding onto a neighbouring key plays it (glissando). [onNoteOn] is called
 * straight from the touch event, before any redraw, to keep latency low.
 */
@Composable
fun PianoKeyboard(
    window: KeyWindow,
    activeNotes: Set<Int>,
    onNoteOn: (midi: Int, velocity: Float) -> Unit,
    onNoteOff: (midi: Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Keys the player should press next (song mode). */
    targetNotes: Set<Int> = emptySet(),
    showNoteNames: Boolean = false,
) {
    val noteOn by rememberUpdatedState(onNoteOn)
    val noteOff by rememberUpdatedState(onNoteOff)
    val whites = remember(window) {
        Notes.WHITE_KEYS.subList(window.firstWhite, window.firstWhite + window.whiteCount)
    }
    // A black key sits on the boundary after white key [first]; the last white key gets none.
    val blacks = remember(whites) {
        whites.dropLast(1).mapIndexedNotNull { index, midi ->
            if (Notes.isBlack(midi + 1)) index to midi + 1 else null
        }
    }
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = PianoColors.KeyLabel)
    val cornerPx = with(LocalDensity.current) { 6.dp.toPx() }
    val gapPx = with(LocalDensity.current) { 1.dp.toPx() }
    val description = "${Notes.name(window.lowestMidi)}–${Notes.name(window.highestMidi)}"

    Canvas(
        modifier
            .semantics { contentDescription = description }
            .pointerInput(window) {
                /** Which note each finger is holding right now. */
                val held = mutableMapOf<PointerId, Int>()

                fun hit(position: Offset): Pair<Int, Float> {
                    val whiteWidth = size.width.toFloat() / whites.size
                    val blackHeight = size.height * BLACK_KEY_HEIGHT_RATIO
                    val y = position.y.coerceIn(0f, size.height.toFloat())

                    if (y < blackHeight) {
                        val halfBlack = whiteWidth * BLACK_KEY_WIDTH_RATIO / 2

                        for ((index, midi) in blacks) {
                            if (kotlin.math.abs(position.x - (index + 1) * whiteWidth) <= halfBlack) {
                                return midi to velocityAt(y / blackHeight)
                            }
                        }
                    }

                    val index = (position.x / whiteWidth).toInt().coerceIn(0, whites.lastIndex)

                    return whites[index] to velocityAt(y / size.height)
                }

                fun release(id: PointerId) {
                    val midi = held.remove(id) ?: return

                    // Two fingers on one key: it sounds until the last one lifts.
                    if (midi !in held.values) {
                        noteOff(midi)
                    }
                }

                try {
                    awaitPointerEventScope {
                        while (true) {
                            for (change in awaitPointerEvent().changes) {
                                if (!change.pressed) {
                                    release(change.id)
                                    continue
                                }

                                val (midi, velocity) = hit(change.position)

                                if (held[change.id] != midi) {
                                    release(change.id)
                                    held[change.id] = midi
                                    noteOn(midi, velocity)
                                }

                                change.consume()
                            }
                        }
                    }
                } finally {
                    // The window changed under the player's fingers: let the notes go.
                    held.values.toSet().forEach { noteOff(it) }
                }
            },
    ) {
        val whiteWidth = size.width / whites.size
        val corner = CornerRadius(cornerPx)

        // Keys are drawn taller than the canvas and clipped, so only the bottom corners are round.
        clipRect {
            whites.forEachIndexed { index, midi ->
                drawRoundRect(
                    color = keyColor(midi, activeNotes, targetNotes, PianoColors.KeyWhite, PianoColors.Sky, PianoColors.Emerald),
                    topLeft = Offset(index * whiteWidth + gapPx / 2, -cornerPx),
                    size = Size(whiteWidth - gapPx, size.height + cornerPx),
                    cornerRadius = corner,
                )

                val isC = midi % 12 == 0

                if (isC || showNoteNames) {
                    val label = textMeasurer.measure(if (isC) Notes.name(midi) else Notes.pitchClass(midi), labelStyle)

                    if (label.size.width < whiteWidth) {
                        drawText(
                            label,
                            topLeft = Offset(
                                index * whiteWidth + (whiteWidth - label.size.width) / 2,
                                size.height - label.size.height - 8.dp.toPx(),
                            ),
                        )
                    }
                }
            }

            val blackWidth = whiteWidth * BLACK_KEY_WIDTH_RATIO

            for ((index, midi) in blacks) {
                drawRoundRect(
                    color = keyColor(midi, activeNotes, targetNotes, PianoColors.KeyBlack, PianoColors.SkyDeep, PianoColors.EmeraldDeep),
                    topLeft = Offset((index + 1) * whiteWidth - blackWidth / 2, -cornerPx),
                    size = Size(blackWidth, size.height * BLACK_KEY_HEIGHT_RATIO + cornerPx),
                    cornerRadius = corner,
                )
            }
        }
    }
}

/** Pressing nearer the front edge of a key plays louder. */
private fun velocityAt(depth: Float): Float = MIN_VELOCITY + (1 - MIN_VELOCITY) * depth.coerceIn(0f, 1f)

private fun keyColor(midi: Int, active: Set<Int>, targets: Set<Int>, idle: Color, pressed: Color, target: Color): Color =
    when (midi) {
        in active -> pressed
        in targets -> target
        else -> idle
    }
