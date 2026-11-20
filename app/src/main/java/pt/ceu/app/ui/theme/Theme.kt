package pt.ceu.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import pt.ceu.app.domain.model.ThemePreference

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

private val LightScheme = lightColorScheme(
    primary = Color(0xFF2E6FC8),
    onPrimary = Color.White,
    background = Color(0xFFF2F4F8),
    onBackground = Color(0xFF111418),
    surface = Color.White,
    onSurface = Color(0xFF111418),
)

/**
 * O ecrã principal desenha sempre sobre um céu em gradiente com texto branco, seja qual for o tema.
 * O tema claro/escuro afeta os ecrãs "normais" (Localizações, Definições, diálogos).
 * Por defeito é escuro.
 */
@Composable
fun CeuTheme(
    theme: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit,
) {
    val dark = when (theme) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = Typography,
        content = content,
    )
}
