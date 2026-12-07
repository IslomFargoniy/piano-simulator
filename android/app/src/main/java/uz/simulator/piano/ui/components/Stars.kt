package uz.simulator.piano.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.simulator.piano.R
import uz.simulator.piano.music.SongSession
import uz.simulator.piano.ui.theme.PianoColors

@Composable
fun Stars(score: Int, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    val earned = SongSession.starsFor(score)
    val description = stringResource(R.string.result_stars, earned)

    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(size / 7),
    ) {
        repeat(3) { index ->
            Icon(
                Icons.Rounded.Star,
                contentDescription = null,
                modifier = Modifier.size(size),
                tint = if (index < earned) PianoColors.Amber else PianoColors.Dim,
            )
        }
    }
}
