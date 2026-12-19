package pt.ceu.app.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.ui.components.CardTitle
import pt.ceu.app.ui.components.TileColor
import pt.ceu.app.ui.theme.TextColors

private val TileValue = TextStyle(fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Light, color = TextColors.Primary)

private data class Tile(
    val label: String,
    val value: String,
    val icon: ImageVector,
    /** Rotation of the icon (wind arrow). */
    val iconRotation: Float = 0f,
    val description: String = "$label: $value",
)

/** "Detalhe": three tiles per row, each with an icon, a label and a value. Only values with data. */
@Composable
fun DetailsGrid(details: DetailsUi, modifier: Modifier = Modifier) {
    val tiles = buildList {
        details.feelsLike?.let { add(Tile(tr("Sensação térmica", "Feels like"), it.value, Icons.Outlined.Thermostat)) }
        details.humidity?.let { add(Tile(tr("Humidade", "Humidity"), it.value, Icons.Outlined.WaterDrop)) }
        details.uv?.let { add(Tile(tr("Índice UV", "UV index"), it.value.toString(), Icons.Outlined.WbSunny, description = tr("Índice UV ${it.value}, ${it.level}", "UV index ${it.value}, ${it.level}"))) }
        details.wind?.let { w ->
            val label = tr("Vento", "Wind") + (w.compass?.let { " $it" } ?: "")
            add(
                Tile(
                    label, "${w.speed} ${w.unit}",
                    if (w.directionDeg != null) Icons.Filled.Navigation else Icons.Outlined.Air,
                    iconRotation = w.directionDeg?.plus(180f) ?: 0f,
                    description = buildString {
                        append(tr("Vento ${w.speed} ${w.unit}", "Wind ${w.speed} ${w.unit}"))
                        w.compass?.let { append(tr(" de $it", " from $it")) }
                        w.gust?.let { append(tr(", rajadas até $it", ", gusts up to $it")) }
                    },
                ),
            )
            w.gust?.let { add(Tile(tr("Rajadas", "Gusts"), "$it ${w.unit}", Icons.Outlined.Air)) }
        }
        details.precipitation?.let { add(Tile(tr("Precipitação", "Precipitation"), it.amount, Icons.Outlined.Umbrella, description = "${tr("Precipitação", "Precipitation")}: ${it.amount}, ${it.period}")) }
        details.visibility?.let { add(Tile(tr("Visibilidade", "Visibility"), it.value, Icons.Outlined.Visibility)) }
        details.pressure?.let { add(Tile(tr("Pressão", "Pressure"), "${it.value} ${it.unit}", Icons.Outlined.Speed, description = tr("Pressão ${it.value} ${it.unit}, ${it.trend.label}", "Pressure ${it.value} ${it.unit}, ${it.trend.label}"))) }
    }
    if (tiles.isEmpty()) return
    Column(modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CardTitle(tr("Detalhe", "Details"))
        tiles.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { TileBox(it, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TileBox(tile: Tile, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .aspectRatio(1.05f)
            .clip(RoundedCornerShape(14.dp))
            .background(TileColor)
            .padding(8.dp)
            .clearAndSetSemantics { contentDescription = tile.description },
    ) {
        Icon(tile.icon, contentDescription = null, tint = TextColors.Primary, modifier = Modifier.size(18.dp).rotate(tile.iconRotation))
        Spacer(Modifier.height(10.dp))
        Text(
            tile.label,
            style = MaterialTheme.typography.labelSmall,
            color = TextColors.Secondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(tile.value, style = TileValue, maxLines = 1)
    }
}
