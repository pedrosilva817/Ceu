package pt.ceu.app.domain.util

import kotlin.coroutines.cancellation.CancellationException

/**
 * Like runCatching, but without swallowing coroutine cancellation.
 * It is inline, so the block can call suspend functions when used in a suspend context.
 */
inline fun <T> suspendRunCatching(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
