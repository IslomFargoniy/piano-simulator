package uz.simulator.piano.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import uz.simulator.piano.AppContainer
import uz.simulator.piano.R
import uz.simulator.piano.audio.Piano
import uz.simulator.piano.ui.components.BarButton
import uz.simulator.piano.ui.freeplay.FreePlayScreen
import uz.simulator.piano.ui.practice.PracticeScreen
import uz.simulator.piano.ui.signin.SignInScreen
import uz.simulator.piano.ui.songs.SongsScreen
import uz.simulator.piano.ui.theme.PianoColors

private object Routes {
    const val PLAY = "play"
    const val SONGS = "songs"
    const val PROFILE = "profile"
    const val PRACTICE = "practice/{slug}"

    fun practice(slug: String) = "practice/$slug"
}

@Composable
fun PianoNavHost(container: AppContainer) {
    val navigation = rememberNavController()
    val piano = container.piano
    val scope = rememberCoroutineScope()

    Box(
        Modifier
            .fillMaxSize()
            .background(PianoColors.Ground)
            .windowInsetsPadding(WindowInsets.displayCutout),
    ) {
        NavHost(
            navController = navigation,
            startDestination = Routes.PLAY,
            enterTransition = { fadeIn(tween(160)) },
            exitTransition = { fadeOut(tween(160)) },
        ) {
            composable(Routes.PLAY) {
                FreePlayScreen(
                    piano = piano,
                    onOpenSongs = { navigation.navigate(Routes.SONGS) },
                    onOpenProfile = { navigation.navigate(Routes.PROFILE) },
                )
            }
            composable(Routes.SONGS) {
                SongsScreen(
                    container = container,
                    onBack = { navigation.popBackStack() },
                    onOpenSong = { slug -> navigation.navigate(Routes.practice(slug)) },
                    onOpenProfile = { navigation.navigate(Routes.PROFILE) },
                )
            }
            composable(Routes.PRACTICE) { entry ->
                PracticeScreen(
                    slug = entry.arguments?.getString("slug").orEmpty(),
                    container = container,
                    onBack = { navigation.popBackStack() },
                    onOpenProfile = { navigation.navigate(Routes.PROFILE) },
                )
            }
            composable(Routes.PROFILE) {
                SignInScreen(container = container, onClose = { navigation.popBackStack() })
            }
        }

        if (piano.status != Piano.Status.Ready) {
            // Sits above every screen and swallows touches until the samples are decoded.
            Column(
                Modifier
                    .fillMaxSize()
                    .background(PianoColors.Ground.copy(alpha = 0.86f))
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (piano.status == Piano.Status.Loading) {
                    CircularProgressIndicator(color = PianoColors.Text)
                    Text(
                        stringResource(R.string.loading_sounds, (piano.loadProgress * 100).toInt()),
                        color = PianoColors.Muted,
                        fontSize = 14.sp,
                    )
                } else {
                    Text(stringResource(R.string.sounds_failed), color = PianoColors.Red, fontSize = 14.sp)
                    BarButton(onClick = { scope.launch { piano.load() } }) { Text(stringResource(R.string.retry)) }
                }
            }
        }
    }
}
