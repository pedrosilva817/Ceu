package pt.ceu.app

import kotlinx.serialization.json.Json

object TestResources {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        coerceInputValues = true
    }

    fun read(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource(name)) { "Recurso de teste em falta: $name" }.readText()
}
