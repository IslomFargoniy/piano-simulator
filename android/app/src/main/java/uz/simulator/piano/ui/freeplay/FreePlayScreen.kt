package uz.simulator.piano.ui.freeplay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.simulator.piano.R
import uz.simulator.piano.audio.Piano
import uz.simulator.piano.music.KeyWindow
import uz.simulator.piano.music.Notes
import uz.simulator.piano.music.Recorder
import uz.simulator.piano.ui.components.BarButton
import uz.simulator.piano.ui.components.IconBarButton
import uz.simulator.piano.ui.components.PianoKeyboard
import uz.simulator.piano.ui.theme.PianoColors

private const val MIN_BPM = 40
private const val MAX_BPM = 240
private const val BPM_STEP = 5

/** Screen 1 of the design: a toolbar and a keyboard that fills the rest. */
@Composable
fun FreePlayScreen(piano: Piano, onOpenSongs: () -> Unit, onOpenProfile: () -> Unit) {
    val scope = rememberCoroutineScope()
    val recorder = remember(piano) { Recorder(piano, scope) }
    var showNoteNames by rememberSaveable { mutableStateOf(false) }
    // The first white key chosen with the octave arrows; null keeps the default window.
    var chosenFirst by rememberSaveable { mutableStateOf<Int?>(null) }
    var metronomeOn by rememberSaveable { mutableStateOf(false) }
    var bpm by rememberSaveable { mutableIntStateOf(100) }

    // Leaving the screen: stop the metronome, a running take and the pedal.
    DisposableEffect(piano) {
        onDispose {
            recorder.stopRecording()
            recorder.stopPlayback()
            piano.setMetronome(false, bpm)
            piano.updateSustain(false)
            piano.allNotesOff()
        }
    }

    fun updateMetronome(enabled: Boolean, tempo: Int) {
        metronomeOn = enabled
        bpm = tempo.coerceIn(MIN_BPM, MAX_BPM)
        piano.setMetronome(metronomeOn, bpm)
    }

    fun setPedal(down: Boolean) {
        piano.updateSustain(down)
        recorder.pedal(down)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 780.dp
        val base = remember(maxWidth) { KeyWindow.forWidth(maxWidth.value) }
        val window = base.copy(
            firstWhite = (chosenFirst ?: base.firstWhite).coerceIn(0, Notes.WHITE_KEYS.size - base.whiteCount),
        )

        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconBarButton(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        stringResource(R.string.octave_down),
                        onClick = { chosenFirst = window.shiftedBy(-1).firstWhite },
                        enabled = window.canShiftDown,
                    )
                    Text(
                        "${Notes.name(window.lowestMidi)}–${Notes.name(window.highestMidi)}",
                        modifier = Modifier.width(56.dp),
                        color = PianoColors.Muted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    IconBarButton(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        stringResource(R.string.octave_up),
                        onClick = { chosenFirst = window.shiftedBy(1).firstWhite },
                        enabled = window.canShiftUp,
                    )
                }

                BarButton(onClick = { setPedal(!piano.sustain) }, selected = piano.sustain) {
                    Text(stringResource(R.string.pedal))
                }
                BarButton(onClick = { showNoteNames = !showNoteNames }, selected = showNoteNames) {
                    Text(stringResource(if (compact) R.string.note_names_short else R.string.note_names))
                }

                Spacer(Modifier.weight(1f))

                RecordButton(recorder)
                MetronomeButton(metronomeOn, bpm, ::updateMetronome)

                BarButton(onClick = onOpenSongs, primary = true) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, Modifier.size(18.dp))
                    if (!compact) {
                        Text(stringResource(R.string.songs))
                    }
                }
                IconBarButton(Icons.Rounded.Person, stringResource(R.string.profile), onOpenProfile, round = true)
            }

            Box(Modifier.fillMaxWidth().height(6.dp).background(PianoColors.Felt))

            PianoKeyboard(
                window = window,
                activeNotes = piano.activeNotes,
                onNoteOn = { midi, velocity ->
                    piano.noteOn(midi, velocity)
                    recorder.noteOn(midi, velocity)
                },
                onNoteOff = { midi ->
                    piano.noteOff(midi)
                    recorder.noteOff(midi)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(PianoColors.Stage)
                    .padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
                showNoteNames = showNoteNames,
            )
        }
    }
}

/** One button for the whole take: record, stop, then a menu to hear, redo or delete it. */
@Composable
private fun RecordButton(recorder: Recorder) {
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        when (recorder.state) {
            Recorder.State.Recording -> BarButton(onClick = recorder::stopRecording, selected = true) {
                Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.stop), Modifier.size(18.dp))
                Text(formatTime(recorder.elapsedMs))
            }

            Recorder.State.Playing -> BarButton(onClick = recorder::stopPlayback, selected = true) {
                Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.stop), Modifier.size(18.dp))
                Text(formatTime(recorder.elapsedMs))
            }

            Recorder.State.Idle -> BarButton(
                onClick = { if (recorder.hasTake) menuOpen = true else recorder.startRecording() },
            ) {
                Box(Modifier.size(12.dp).background(PianoColors.Red, CircleShape))
                Text(stringResource(if (recorder.hasTake) R.string.recording else R.string.record))
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.listen_take)) },
                onClick = { menuOpen = false; recorder.play() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.record_again)) },
                onClick = { menuOpen = false; recorder.startRecording() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete_take)) },
                onClick = { menuOpen = false; recorder.clear() },
            )
        }
    }
}

@Composable
private fun MetronomeButton(enabled: Boolean, bpm: Int, onChange: (enabled: Boolean, bpm: Int) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        BarButton(onClick = { menuOpen = true }, selected = enabled) {
            Text(stringResource(R.string.bpm, bpm))
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.metronome), Modifier.weight(1f), fontSize = 14.sp)
                    Switch(
                        checked = enabled,
                        onCheckedChange = { onChange(it, bpm) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PianoColors.KeyWhite,
                            checkedTrackColor = PianoColors.SkyDeep,
                            checkedBorderColor = PianoColors.SkyDeep,
                            uncheckedThumbColor = PianoColors.Muted,
                            uncheckedTrackColor = PianoColors.Ground,
                            uncheckedBorderColor = PianoColors.Muted,
                        ),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconBarButton(Icons.Rounded.Remove, stringResource(R.string.slower), { onChange(enabled, bpm - BPM_STEP) })
                    Text(
                        stringResource(R.string.bpm, bpm),
                        modifier = Modifier.width(76.dp),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                    IconBarButton(Icons.Rounded.Add, stringResource(R.string.faster), { onChange(enabled, bpm + BPM_STEP) })
                }
            }
        }
    }
}

private fun formatTime(milliseconds: Long): String {
    val seconds = milliseconds / 1000

    return "%02d:%02d".format(seconds / 60, seconds % 60)
}
