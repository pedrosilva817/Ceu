package pt.ceu.app.domain.error

import pt.ceu.app.domain.i18n.tr

/** Errors the UI knows how to explain. Messages are user-facing, in the current interface language. */
sealed class WeatherError(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** Worth retrying automatically (with backoff). */
    open val isRetryable: Boolean = false

    class NoNetwork(cause: Throwable? = null) : WeatherError(
        tr(
            "Sem ligação à internet. A mostrar os últimos dados guardados.",
            "No internet connection. Showing the last saved data.",
        ),
        cause,
    ) {
        override val isRetryable = true
    }

    class Timeout(cause: Throwable? = null) : WeatherError(
        tr("O servidor demorou demasiado a responder.", "The server took too long to respond."),
        cause,
    ) {
        override val isRetryable = true
    }

    class MissingApiKey : WeatherError(
        tr(
            "Falta a chave da Windy. Introduz-a nas Definições ou escolhe outra fonte.",
            "The Windy key is missing. Enter it in Settings or pick another source.",
        ),
    )

    class InvalidApiKey(detail: String? = null) : WeatherError(
        tr(
            "A chave da Windy é inválida ou não dá acesso a este modelo.",
            "The Windy key is invalid or does not give access to this model.",
        ) + detail.suffix(),
    )

    class OutsideCoverage(sourceName: String) : WeatherError(
        tr(
            "O $sourceName só tem previsões para Portugal (continente, Madeira e Açores). Escolha outra fonte para esta localização.",
            "$sourceName only has forecasts for Portugal (mainland, Madeira and the Azores). Pick another source for this location.",
        ),
    )

    class RateLimited : WeatherError(
        tr(
            "Foi excedido o limite de pedidos da fonte. Tenta novamente mais tarde.",
            "The source's request limit was exceeded. Try again later.",
        ),
    )

    class BadRequest(detail: String? = null) :
        WeatherError(tr("A fonte rejeitou o pedido.", "The source rejected the request.") + detail.suffix())

    class Server(val code: Int) :
        WeatherError(tr("O servidor da fonte devolveu um erro ($code).", "The source's server returned an error ($code).")) {
        override val isRetryable = code >= 500
    }

    class BadResponse(cause: Throwable? = null) : WeatherError(
        tr("A fonte devolveu dados num formato inesperado.", "The source returned data in an unexpected format."),
        cause,
    )

    class Unknown(cause: Throwable? = null) :
        WeatherError(tr("Ocorreu um erro inesperado.", "An unexpected error occurred."), cause)
}

private fun String?.suffix(): String = if (isNullOrBlank()) "" else " ($this)"
