package pt.ceu.app.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Arrastar para reordenar numa LazyColumn, sem bibliotecas externas.
 * O item arrastado segue o dedo; quando o seu centro passa sobre outro item, os dois trocam.
 */
@Stable
class ReorderState internal constructor(private val listState: LazyListState) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set

    internal var onMove: (from: Any, to: Any) -> Unit = { _, _ -> }
    internal var canMoveTo: (Any) -> Boolean = { true }
    internal var onEnd: () -> Unit = {}

    fun start(key: Any) {
        draggingKey = key
        offsetY = 0f
    }

    fun drag(dy: Float) {
        val key = draggingKey ?: return
        offsetY += dy
        val items = listState.layoutInfo.visibleItemsInfo
        val current = items.firstOrNull { it.key == key } ?: return
        val center = current.offset + offsetY + current.size / 2f
        val target = items.firstOrNull {
            it.key != key && canMoveTo(it.key) && center > it.offset && center < it.offset + it.size
        } ?: return
        onMove(key, target.key)
        // Mantém o item debaixo do dedo depois de a lista o mudar de posição.
        offsetY += current.offset - target.offset
    }

    fun end() {
        if (draggingKey == null) return
        draggingKey = null
        offsetY = 0f
        onEnd()
    }

    fun isDragging(key: Any) = draggingKey == key
}

@Composable
fun rememberReorderState(
    listState: LazyListState,
    onMove: (from: Any, to: Any) -> Unit,
    canMoveTo: (Any) -> Boolean,
    onEnd: () -> Unit,
): ReorderState {
    val state = remember(listState) { ReorderState(listState) }
    state.onMove = onMove
    state.canMoveTo = canMoveTo
    state.onEnd = onEnd
    return state
}

/** Aplica-se à pega de arrasto de cada item. */
fun Modifier.reorderHandle(state: ReorderState, key: Any): Modifier = pointerInput(key) {
    detectDragGestures(
        onDragStart = { state.start(key) },
        onDragEnd = { state.end() },
        onDragCancel = { state.end() },
    ) { change, amount ->
        change.consume()
        state.drag(amount.y)
    }
}
