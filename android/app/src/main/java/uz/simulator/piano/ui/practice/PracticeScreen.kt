package uz.simulator.piano.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.simulator.piano.AppContainer
import uz.simulator.piano.R
import uz.simulator.piano.data.Song
import uz.simulator.piano.data.SongNote
import uz.simulator.piano.music.KeyWindow
import uz.simulator.piano.music.Notes
import uz.simulator.piano.music.PracticeHand
import uz.simulator.piano.music.PracticeMode
import uz.simulator.piano.music.SessionResult
import uz.simulator.piano.music.SongSession
import uz.simulator.piano.ui.components.BarButton
import uz.simulator.piano.ui.components.IconBarButton
import uz.simulator.piano.ui.components.NoteFall
import uz.simulator.piano.ui.components.PianoKeyboard
import uz.simulator.piano.ui.components.Segmented
import uz.simulator.piano.ui.components.Stars
import uz.simulator.piano.ui.theme.PianoColors

private val MODES = listOf(PracticeMode.Wait, PracticeMode.Rhythm, PracticeMode.Listen)
private val SPEEDS = listOf(0.5f, 0.75f, 1f)
private val HANDS = listOf(PracticeHand.Both, PracticeHand.Right, PracticeHand.Left)

/** What happened to the score of the last finished run. */
private enum class Saved { NotYet, Record, Stored, Failed, SignedOut }

/** Screens 3 and 4 of the design: practise one song, then see the result. */
@Composable
fun PracticeScreen(slug: String, container: AppContainer, onBack: () -> Unit, onOpenProfile: () -> Unit) {
    var song by remember { mutableStateOf<Song?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(slug, attempt) {
        failed = false
        container.songs.song(slug)
            .onSuccess { song = it }
            .onFailure { failed = true }
    }

    val loaded = song
    val notes = loaded?.notes

    if (loaded != null && !notes.isNullOrEmpty()) {
        PracticeContent(loaded, notes, container, onBack, onOpenProfile)

        return
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (failed) {
            Text(stringResource(R.string.song_failed), color = PianoColors.Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BarButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                BarButton(onClick = { attempt++ }, primary = true) { Text(stringResource(R.string.retry)) }
            }
        } else {
            CircularProgressIndicator(color = PianoColors.Text)
        }
    }
}

@Composable
private fun PracticeContent(
    song: Song,
    notes: List<SongNote>,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val piano = container.piano
    val scope = rememberCoroutineScope()
    val user by container.sessions.session.collectAsStateWithLifecycle()

    var modeIndex by rememberSaveable { mutableIntStateOf(0) }
    var speedIndex by rememberSaveable { mutableIntStateOf(SPEEDS.lastIndex) }
    var handIndex by rememberSaveable { mutableIntStateOf(0) }
    var chosenFirst by rememberSaveable { mutableStateOf<Int?>(null) }

    var session by remember { mutableStateOf<SongSession?>(null) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SessionResult?>(null) }
    var finishedListening by remember { mutableStateOf(false) }
    var targets by remember { mutableStateOf(emptySet<Int>()) }
    var bestScore by remember { mutableStateOf(song.bestScore) }
    var saved by remember { mutableStateOf(Saved.NotYet) }
    val frame = remember { mutableLongStateOf(0L) }

    val mode = MODES[modeIndex]
    val hasBothHands = remember(notes) { notes.any { it.isLeftHand } && notes.any { !it.isLeftHand } }

    fun stop() {
        session?.stop()
        session = null
        running = false
        targets = emptySet()
        piano.allNotesOff()
    }

    fun start() {
        stop()
        result = null
        finishedListening = false
        saved = Saved.NotYet
        session = SongSession(notes, mode, HANDS[handIndex], SPEEDS[speedIndex], piano)
        running = true
    }

    // Changing a setting mid-song would make the score meaningless: start over.
    fun changeSetting(apply: () -> Unit) {
        stop()
        result = null
        finishedListening = false
        apply()
    }

    LaunchedEffect(session) {
        val current = session ?: return@LaunchedEffect

        while (!current.finished) {
            withFrameMillis { now ->
                current.tick(now)

                if (current.targets != targets) {
                    targets = current.targets
                }

                frame.longValue = now
            }
        }

        // stop() clears [session] first, so reaching here with it still set means the song ended.
        if (session !== current) {
            return@LaunchedEffect
        }

        running = false
        targets = emptySet()
        finishedListening = current.result == null

        val finished = current.result ?: return@LaunchedEffect
        result = finished

        if (user == null) {
            saved = Saved.SignedOut

            return@LaunchedEffect
        }

        // On the screen's own scope: leaving this effect must not cancel the save.
        scope.launch {
            container.songs.saveScore(song.slug, finished.score)
                .onSuccess { best ->
                    saved = if (finished.score > (bestScore ?: -1)) Saved.Record else Saved.Stored
                    bestScore = best
                }
                .onFailure { saved = Saved.Failed }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            session?.stop()
            piano.updateSustain(false)
            piano.allNotesOff()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 12dp: the keyboard's own side padding.
        val fitted = remember(maxWidth, notes) {
            KeyWindow.fitting(maxWidth.value - 12, notes.minOf { it.midi }, notes.maxOf { it.midi })
        }
        val window = fitted.copy(
            firstWhite = (chosenFirst ?: fitted.firstWhite).coerceIn(0, Notes.WHITE_KEYS.size - fitted.whiteCount),
        )
        val compact = maxWidth < 780.dp

        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconBarButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        song.title,
                        color = PianoColors.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(song.composer, bestScore?.let { stringResource(R.string.best_score, it) }).joinToString(" · "),
                        color = PianoColors.Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!fitted.fits) {
                    IconBarButton(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        stringResource(R.string.octave_down),
                        onClick = { chosenFirst = window.shiftedBy(-1).firstWhite },
                        enabled = window.canShiftDown,
                    )
                    IconBarButton(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        stringResource(R.string.octave_up),
                        onClick = { chosenFirst = window.shiftedBy(1).firstWhite },
                        enabled = window.canShiftUp,
                    )
                }

                Segmented(
                    options = listOf(R.string.mode_wait, R.string.mode_rhythm, R.string.mode_listen).map { stringResource(it) },
                    selectedIndex = modeIndex,
                    onSelect = { index -> changeSetting { modeIndex = index } },
                )
                Segmented(
                    options = SPEEDS.map { "${it.toString().removeSuffix(".0")}×" },
                    selectedIndex = speedIndex,
                    onSelect = { index -> changeSetting { speedIndex = index } },
                    minWidth = 52,
                )

                if (running) {
                    BarButton(onClick = ::stop) {
                        Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.stop), Modifier.size(18.dp))
                        if (!compact) {
                            Text(stringResource(R.string.stop))
                        }
                    }
                } else {
                    BarButton(onClick = ::start, primary = true) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.start), Modifier.size(18.dp))
                        if (!compact) {
                            Text(stringResource(R.string.start))
                        }
                    }
                }
            }

            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 6.dp).background(PianoColors.Stage)) {
                NoteFall(notes, song.durationMs, window, session, frame, Modifier.fillMaxSize(), targets)

                Row(Modifier.padding(start = 12.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendItem(PianoColors.Sky, stringResource(R.string.legend_right))
                    if (hasBothHands) {
                        LegendItem(PianoColors.Violet, stringResource(R.string.legend_left))
                    }
                    if (mode != PracticeMode.Listen) {
                        LegendItem(PianoColors.Emerald, stringResource(R.string.legend_now))
                    }
                }

                if (!running) {
                    BoxWithConstraints(
                        Modifier.fillMaxSize().background(PianoColors.Stage.copy(alpha = 0.78f)).padding(8.dp),
                    ) {
                        // On short phones the stage is only ~200dp tall: lay the card out
                        // compactly, and let it scroll rather than clip its buttons.
                        val compact = maxHeight < 260.dp
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = maxHeight)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val finished = result

                            if (finished != null) {
                                ResultCard(finished, mode, saved, onOpenProfile, onBack, ::start)
                            } else {
                                StartCard(
                                    mode = mode,
                                    showHands = hasBothHands && mode != PracticeMode.Listen,
                                    handIndex = handIndex,
                                    onHand = { handIndex = it },
                                    again = finishedListening,
                                    fits = fitted.fits,
                                    compact = compact,
                                    onStart = ::start,
                                )
                            }
                        }
                    }
                }
            }

            Box(Modifier.fillMaxWidth().height(6.dp).background(PianoColors.Felt))

            PianoKeyboard(
                window = window,
                activeNotes = piano.activeNotes,
                onNoteOn = { midi, velocity ->
                    piano.noteOn(midi, velocity)
                    session?.notePlayed(midi)
                },
                onNoteOff = piano::noteOff,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(PianoColors.Stage)
                    .padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
                targetNotes = targets,
            )
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Text(label, color = PianoColors.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun Card(compact: Boolean = false, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.widthIn(max = if (compact) 520.dp else 380.dp),
        shape = RoundedCornerShape(18.dp),
        color = PianoColors.Panel,
        contentColor = PianoColors.Text,
        border = BorderStroke(1.dp, PianoColors.Line),
    ) {
        Column(
            Modifier.padding(horizontal = 22.dp, vertical = if (compact) 10.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

@Composable
private fun StartCard(
    mode: PracticeMode,
    showHands: Boolean,
    handIndex: Int,
    onHand: (Int) -> Unit,
    again: Boolean,
    fits: Boolean,
    compact: Boolean,
    onStart: () -> Unit,
) {
    Card(compact) {
        Text(
            stringResource(
                when (mode) {
                    PracticeMode.Wait -> R.string.mode_wait_hint
                    PracticeMode.Rhythm -> R.string.mode_rhythm_hint
                    PracticeMode.Listen -> R.string.mode_listen_hint
                },
            ),
            color = PianoColors.Muted,
            fontSize = if (compact) 13.sp else 14.sp,
            textAlign = TextAlign.Center,
        )

        val hands: @Composable () -> Unit = {
            Segmented(
                options = listOf(R.string.hand_both, R.string.hand_right, R.string.hand_left).map { stringResource(it) },
                selectedIndex = handIndex,
                onSelect = onHand,
            )
        }
        val startButton: @Composable () -> Unit = {
            BarButton(onClick = onStart, primary = true) {
                Icon(if (again) Icons.Rounded.Replay else Icons.Rounded.PlayArrow, contentDescription = null, Modifier.size(18.dp))
                Text(stringResource(if (again) R.string.play_again else R.string.start))
            }
        }

        if (compact && showHands) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                hands()
                startButton()
            }
        } else {
            if (showHands) hands()
            startButton()
        }

        if (!fits) {
            Text(stringResource(R.string.does_not_fit), color = PianoColors.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ResultCard(
    result: SessionResult,
    mode: PracticeMode,
    saved: Saved,
    onOpenProfile: () -> Unit,
    onBack: () -> Unit,
    onAgain: () -> Unit,
) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Stars(result.score, size = 28.dp)
            Text(stringResource(R.string.result_score, result.score), fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            if (mode == PracticeMode.Rhythm) {
                stringResource(R.string.result_counts_rhythm, result.hits, result.total, result.wrong, result.missed)
            } else {
                stringResource(R.string.result_counts, result.hits, result.total, result.wrong)
            },
            color = PianoColors.Muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )

        when (saved) {
            Saved.Record -> Text(
                stringResource(R.string.result_new_record),
                color = PianoColors.Emerald,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )

            Saved.Stored -> Text(stringResource(R.string.result_saved), color = PianoColors.Muted, fontSize = 13.sp)
            Saved.Failed -> Text(stringResource(R.string.result_not_saved), color = PianoColors.Red, fontSize = 13.sp)
            Saved.SignedOut -> BarButton(onClick = onOpenProfile) { Text(stringResource(R.string.result_sign_in)) }
            Saved.NotYet -> Unit
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BarButton(onClick = onBack) { Text(stringResource(R.string.songs)) }
            BarButton(onClick = onAgain, primary = true) {
                Icon(Icons.Rounded.Replay, contentDescription = null, Modifier.size(18.dp))
                Text(stringResource(R.string.play_again))
            }
        }
    }
}
