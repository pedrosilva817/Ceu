package pt.ceu.app.domain.error

/** Errors the UI knows how to explain. Messages are user-facing, in pt-PT. */
sealed class WeatherError(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** Worth retrying automatically (with backoff). */
    open val isRetryable: Boolean = false

    class NoNetwork(cause: Throwable? = null) :
        WeatherError("Sem ligação à internet. A mostrar os últimos dados guardados.", cause) {
        override val isRetryable = true
    }

    class Timeout(cause: Throwable? = null) :
        WeatherError("O servidor demorou demasiado a responder.", cause) {
        override val isRetryable = true
    }

    class MissingApiKey :
        WeatherError("Falta a chave da Windy. Introduz-a nas Definições ou escolhe outra fonte.")

    class InvalidApiKey(detail: String? = null) :
        WeatherError("A chave da Windy é inválida ou não dá acesso a este modelo." + detail.suffix())

    class OutsideCoverage(sourceName: String) :
        WeatherError("O $sourceName só tem previsões para Portugal (continente, Madeira e Açores). Escolha outra fonte para esta localização.")

    class RateLimited :
        WeatherError("Foi excedido o limite de pedidos da fonte. Tenta novamente mais tarde.")

    class BadRequest(detail: String? = null) :
        WeatherError("A fonte rejeitou o pedido." + detail.suffix())

    class Server(val code: Int) : WeatherError("O servidor da fonte devolveu um erro ($code).") {
        override val isRetryable = code >= 500
    }

    class BadResponse(cause: Throwable? = null) :
        WeatherError("A fonte devolveu dados num formato inesperado.", cause)

    class Unknown(cause: Throwable? = null) :
        WeatherError("Ocorreu um erro inesperado.", cause)
}

private fun String?.suffix(): String = if (isNullOrBlank()) "" else " ($this)"
