package uz.simulator.piano.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.simulator.piano.ui.theme.PianoColors

val ControlHeight = 44.dp
private val ControlShape = RoundedCornerShape(10.dp)
private val ControlText = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)

/**
 * The toolbar button of the design: 44dp tall, outlined; filled light when
 * [primary], tinted when [selected].
 */
@Composable
fun BarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    primary: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = ControlShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(ControlHeight),
        enabled = enabled,
        shape = shape,
        color = when {
            primary -> PianoColors.Text
            selected -> PianoColors.SkyFill
            else -> PianoColors.Panel
        },
        contentColor = when {
            primary -> PianoColors.Ground
            enabled -> PianoColors.Text
            else -> PianoColors.Muted
        },
        border = when {
            primary -> null
            selected -> BorderStroke(1.dp, PianoColors.Sky)
            else -> BorderStroke(1.dp, PianoColors.Line)
        },
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            CompositionLocalProvider(
                LocalTextStyle provides ControlText.copy(fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium),
            ) {
                content()
            }
        }
    }
}

/** A square (or round) 44dp button holding one icon. */
@Composable
fun IconBarButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    round: Boolean = false,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(ControlHeight),
        enabled = enabled,
        shape = if (round) CircleShape else ControlShape,
        color = PianoColors.Panel,
        contentColor = if (enabled) PianoColors.Text else PianoColors.Dim,
        border = BorderStroke(1.dp, PianoColors.Line),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, Modifier.size(20.dp))
        }
    }
}

/** A row of joined buttons where exactly one is chosen. */
@Composable
fun Segmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Int = 0,
) {
    Row(modifier) {
        options.forEachIndexed { index, label ->
            val shape = when (index) {
                0 -> RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp)
                options.lastIndex -> RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
                else -> RoundedCornerShape(0.dp)
            }

            Surface(
                onClick = { onSelect(index) },
                modifier = Modifier.height(ControlHeight).defaultMinSize(minWidth = minWidth.dp),
                shape = shape,
                color = if (index == selectedIndex) PianoColors.Text else PianoColors.Panel,
                contentColor = if (index == selectedIndex) PianoColors.Ground else PianoColors.Text,
                border = BorderStroke(1.dp, if (index == selectedIndex) PianoColors.Text else PianoColors.Line),
            ) {
                Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(label, style = ControlText)
                }
            }
        }
    }
}
