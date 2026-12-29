package pt.ceu.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import pt.ceu.app.data.prefs.ZoomStore

/**
 * Shows [content] at the size chosen in Settings: text, icons, buttons and spaces all scale together.
 * Dialogs and bottom sheets are windows of their own and start again from the phone's density, so
 * their content needs its own [Zoomed]. Inside another [Zoomed] in the same window it does nothing.
 */
@Composable
fun Zoomed(content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val zoomed = if (base is ZoomedDensity || ZoomStore.percent == ZoomStore.DEFAULT) base else ZoomedDensity(base, ZoomStore.percent / 100f)
    CompositionLocalProvider(LocalDensity provides zoomed, content = content)
}

/** Scales dp (and so sp), and leaves the phone's own text size, which may not be linear, to [base]. */
private data class ZoomedDensity(private val base: Density, private val zoom: Float) : Density {
    override val density: Float get() = base.density * zoom
    override val fontScale: Float get() = base.fontScale
    override fun TextUnit.toDp(): Dp = with(base) { toDp() }
    override fun Dp.toSp(): TextUnit = with(base) { toSp() }
}
