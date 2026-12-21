package pt.ceu.app.ui.components

import androidx.compose.ui.graphics.Color
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.theme.SkyColors

/** The sky's colours for a kind of weather, top to bottom; the page and the widget use them. */
fun skyColors(kind: SkyKind): List<Color> = when (kind) {
    SkyKind.CLEAR_DAY, SkyKind.PARTLY_CLOUDY_DAY -> SkyColors.ClearDay
    SkyKind.CLEAR_NIGHT, SkyKind.PARTLY_CLOUDY_NIGHT -> SkyColors.ClearNight
    SkyKind.CLOUDY_DAY -> SkyColors.CloudyDay
    SkyKind.CLOUDY_NIGHT -> SkyColors.CloudyNight
    SkyKind.RAIN -> SkyColors.Rain
    SkyKind.THUNDER -> SkyColors.Thunder
    SkyKind.SNOW -> SkyColors.Snow
    SkyKind.FOG -> SkyColors.Fog
}
