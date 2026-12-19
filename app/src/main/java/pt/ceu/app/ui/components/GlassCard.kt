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
import androidx.compose.ui.unit.sp
import pt.ceu.app.ui.theme.CardCaption
import pt.ceu.app.ui.theme.GlassColors
import pt.ceu.app.ui.theme.TextColors

val GlassShape = RoundedCornerShape(20.dp)

/**
 * A section of the main screen on the black page: a small upper-case grey title and its content,
 * with no box around it. [icon] is kept for screen readers' context but not drawn.
 */
@Composable
fun GlassCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CardTitle(title)
        content()
    }
}

@Composable
fun CardTitle(title: String) {
    Text(
        title.uppercase(),
        style = CardCaption.copy(letterSpacing = 0.6.sp, color = TextColors.Secondary),
        modifier = Modifier.semantics { heading() },
    )
}

/** Dark grey tile for one value (detail grid). */
val TileColor = androidx.compose.ui.graphics.Color(0xFF1C1F24)
