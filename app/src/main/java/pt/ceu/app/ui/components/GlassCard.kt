package pt.ceu.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pt.ceu.app.ui.theme.CardCaption
import pt.ceu.app.ui.theme.GlassColors
import pt.ceu.app.ui.theme.TextColors

val GlassShape = RoundedCornerShape(20.dp)

/**
 * "Frosted glass" card: translucent over the sky, 20 dp corners, no shadow,
 * upper-case mini title with an icon.
 *
 * Note: a real backdrop blur would need a library such as Haze;
 * if one is added, only this component needs to change.
 */
@Composable
fun GlassCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(GlassShape)
            .background(GlassColors.FillDim)
            .border(0.5.dp, GlassColors.Border.copy(alpha = 0.12f), GlassShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CardTitle(title, icon)
        content()
    }
}

@Composable
fun CardTitle(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics { heading() },
    ) {
        Icon(icon, contentDescription = null, tint = TextColors.Secondary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(title.uppercase(), style = CardCaption)
    }
}
