package pt.ceu.app.domain.util

import kotlin.coroutines.cancellation.CancellationException

/**
 * Como runCatching, mas sem engolir o cancelamento de corrotinas.
 * É inline, por isso o bloco pode chamar funções suspend quando usado em contexto suspend.
 */
inline fun <T> suspendRunCatching(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
