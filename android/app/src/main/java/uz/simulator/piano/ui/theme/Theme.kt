package uz.simulator.piano.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** The palette of the design canvas: a dark stage with coloured notes. */
object PianoColors {
    val Ground = Color(0xFF0B0F17)
    val Stage = Color(0xFF05070B)
    val Panel = Color(0xFF111827)
    val Line = Color(0xFF263041)
    val LaneLine = Color(0xFF1F2937)
    val Text = Color(0xFFE5E7EB)
    val Muted = Color(0xFF9CA3AF)
    val Dim = Color(0xFF374151)
    val Felt = Color(0xFF7F1D1D)

    val KeyWhite = Color(0xFFF9FAFB)
    val KeyBlack = Color(0xFF111827)
    val KeyLabel = Color(0xFF374151)

    val Sky = Color(0xFF38BDF8)
    val SkyDeep = Color(0xFF0284C7)
    val SkyFill = Color(0xFF10283A)
    val SkyText = Color(0xFF7DD3FC)
    val Violet = Color(0xFFC084FC)
    val Emerald = Color(0xFF34D399)
    val EmeraldDeep = Color(0xFF059669)
    val Amber = Color(0xFFFBBF24)
    val Red = Color(0xFFF87171)
}

private val ColorScheme = darkColorScheme(
    primary = PianoColors.Text,
    onPrimary = PianoColors.Ground,
    background = PianoColors.Ground,
    onBackground = PianoColors.Text,
    surface = PianoColors.Panel,
    onSurface = PianoColors.Text,
    surfaceContainer = PianoColors.Panel,
    onSurfaceVariant = PianoColors.Muted,
    outline = PianoColors.Line,
    error = PianoColors.Red,
)

@Composable
fun PianoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ColorScheme, content = content)
}
