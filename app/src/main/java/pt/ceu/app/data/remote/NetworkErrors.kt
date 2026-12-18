package pt.ceu.app.data.remote

import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import pt.ceu.app.domain.error.WeatherError
import retrofit2.HttpException

/** Runs a request (and its mapping) and converts any failure into a [WeatherError]. */
suspend fun <T> safeApiCall(block: suspend () -> T): T =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: WeatherError) {
        throw e
    } catch (e: HttpException) {
        throw httpError(e.code(), e.response()?.errorBody()?.string())
    } catch (e: SocketTimeoutException) {
        throw WeatherError.Timeout(e)
    } catch (e: InterruptedIOException) {
        throw WeatherError.Timeout(e)
    } catch (e: IOException) {
        throw WeatherError.NoNetwork(e)
    } catch (e: SerializationException) {
        throw WeatherError.BadResponse(e)
    } catch (e: IllegalArgumentException) {
        throw WeatherError.BadResponse(e)
    } catch (e: Exception) {
        throw WeatherError.Unknown(e)
    }

/** Maps HTTP codes. Windy answers 400 with text mentioning the key when it is invalid. */
internal fun httpError(code: Int, body: String?): WeatherError {
    val detail = body?.let(::extractMessage)
    return when {
        code == 401 || code == 403 -> WeatherError.InvalidApiKey(detail)
        code == 429 -> WeatherError.RateLimited()
        code == 400 && detail?.contains("key", ignoreCase = true) == true -> WeatherError.InvalidApiKey(detail)
        code == 400 -> WeatherError.BadRequest(detail)
        else -> WeatherError.Server(code)
    }
}

/** Extracts "message" (Windy) or "reason" (Open-Meteo) from a JSON error body, without relying on its exact format. */
private fun extractMessage(body: String): String? {
    val match = Regex("\"(message|reason)\"\\s*:\\s*\"([^\"]*)\"").find(body)
    return match?.groupValues?.get(2)?.take(160) ?: body.take(160).ifBlank { null }
}

/**
 * Retries requests that fail with transient errors (no network, timeout, 5xx) with exponential backoff.
 * Permanent errors (invalid key, rate limit exceeded, bad request) fail immediately.
 */
suspend fun <T> retryWithBackoff(
    maxAttempts: Int = 3,
    initialDelayMs: Long = 1_000,
    factor: Double = 2.0,
    block: suspend () -> T,
): T {
    var delayMs = initialDelayMs
    repeat(maxAttempts - 1) {
        try {
            return block()
        } catch (e: WeatherError) {
            if (!e.isRetryable) throw e
        }
        delay(delayMs)
        delayMs = (delayMs * factor).toLong()
    }
    return block()
}
