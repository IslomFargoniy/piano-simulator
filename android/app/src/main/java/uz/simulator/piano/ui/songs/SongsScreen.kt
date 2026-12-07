package uz.simulator.piano.ui.songs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch
import uz.simulator.piano.AppContainer
import uz.simulator.piano.R
import uz.simulator.piano.data.Song
import uz.simulator.piano.data.SongRepository
import uz.simulator.piano.ui.components.BarButton
import uz.simulator.piano.ui.components.IconBarButton
import uz.simulator.piano.ui.components.Stars
import uz.simulator.piano.ui.theme.PianoColors

class SongsViewModel(private val repository: SongRepository) : ViewModel() {
    var songs by mutableStateOf<List<Song>?>(null)
        private set

    var failed by mutableStateOf(false)
        private set

    /** Fetch the list again; the list already on screen stays while it loads. */
    fun refresh() {
        viewModelScope.launch {
            failed = false
            repository.songs()
                .onSuccess { songs = it }
                .onFailure { failed = songs == null }
        }
    }
}

/** Screen 2 of the design: the song library as a grid of cards. */
@Composable
fun SongsScreen(container: AppContainer, onBack: () -> Unit, onOpenSong: (slug: String) -> Unit, onOpenProfile: () -> Unit) {
    val viewModel: SongsViewModel = viewModel(
        factory = viewModelFactory { initializer { SongsViewModel(container.songs) } },
    )
    // 0 shows every level; 1–3 match Song.difficulty.
    var level by rememberSaveable { mutableIntStateOf(0) }
    val filters = listOf(R.string.filter_all, R.string.level_easy, R.string.level_medium, R.string.level_hard)

    // Every visit, so a score earned on the practice screen shows up on the way back.
    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconBarButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack)
            Text(
                stringResource(R.string.songs),
                modifier = Modifier.padding(start = 4.dp, end = 8.dp),
                color = PianoColors.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            filters.forEachIndexed { index, label ->
                BarButton(
                    onClick = { level = index },
                    primary = index == level,
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Text(stringResource(label))
                }
            }
            Spacer(Modifier.weight(1f))
            IconBarButton(Icons.Rounded.Person, stringResource(R.string.profile), onOpenProfile, round = true)
        }

        val songs = viewModel.songs
        val visible = songs?.filter { level == 0 || it.difficulty == level }

        when {
            viewModel.failed -> Message(stringResource(R.string.songs_failed)) {
                BarButton(onClick = viewModel::refresh) { Text(stringResource(R.string.retry)) }
            }

            visible == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PianoColors.Text)
            }

            visible.isEmpty() -> Message(stringResource(R.string.songs_empty))

            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 230.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visible, key = { it.id }) { song ->
                    SongCard(song, onClick = { onOpenSong(song.slug) })
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, action: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, color = PianoColors.Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
        action()
    }
}

private fun levelColor(difficulty: Int): Color = when (difficulty) {
    1 -> PianoColors.Emerald
    2 -> PianoColors.Amber
    else -> PianoColors.Red
}

@Composable
private fun SongCard(song: Song, onClick: () -> Unit) {
    val tone = levelColor(song.difficulty)

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PianoColors.Panel,
        contentColor = PianoColors.Text,
        border = BorderStroke(1.dp, PianoColors.Line),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PianoColors.Ground),
            ) {
                MelodyStrip(song.preview, tone, Modifier.fillMaxSize().padding(start = 12.dp, end = 50.dp, top = 8.dp, bottom = 8.dp))
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(30.dp).background(PianoColors.Text, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, Modifier.size(18.dp), tint = PianoColors.Ground)
                }
            }

            Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(song.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.composer.orEmpty(), color = PianoColors.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) { index ->
                        Box(Modifier.size(6.dp).background(if (index < song.difficulty) tone else PianoColors.Dim, CircleShape))
                    }
                }
                Text(song.difficultyLabel, color = tone, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("· ${formatDuration(song.durationMs)}", color = PianoColors.Muted, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))

                val best = song.bestScore

                if (best != null) {
                    Stars(best, size = 13.dp)
                    Text("$best%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Text(
                        stringResource(R.string.song_new),
                        modifier = Modifier.background(PianoColors.SkyFill, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                        color = PianoColors.SkyText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

/** The opening of the melody as short dashes: time runs right, pitch runs up. */
@Composable
private fun MelodyStrip(preview: List<Int>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (preview.isEmpty()) {
            return@Canvas
        }

        val lowest = preview.min()
        val range = maxOf(preview.max() - lowest, 1)
        val step = size.width / preview.size
        val stroke = 5.dp.toPx()

        preview.forEachIndexed { index, midi ->
            val y = size.height - stroke / 2 - (midi - lowest).toFloat() / range * (size.height - stroke)

            drawLine(
                color,
                start = Offset(index * step, y),
                end = Offset(index * step + step * 0.55f, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun formatDuration(milliseconds: Int): String {
    val seconds = (milliseconds + 500) / 1000

    return "%d:%02d".format(seconds / 60, seconds % 60)
}
