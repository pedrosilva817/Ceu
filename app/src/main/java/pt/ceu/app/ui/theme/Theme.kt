package pt.ceu.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8CC2F0),
    onPrimary = Color(0xFF0A1027),
    background = Color(0xFF0A1027),
    onBackground = Color.White,
    surface = Color(0xFF16224A),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF283A6B),
    onSurfaceVariant = TextColors.Secondary,
)

/** Always dark, with white text: the strongest contrast, and one look to learn. */
@Composable
fun CeuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = Typography,
        content = { Zoomed(content) },
    )
}
