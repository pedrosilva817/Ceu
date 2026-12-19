package pt.ceu.app.domain.model

import pt.ceu.app.domain.i18n.tr

/**
 * Forecasts the user can choose in Settings. IPMA is the default; the others come from
 * Open-Meteo (free, no key), each from one national or international weather centre.
 */
object ModelCatalog {
    const val IPMA = "ipma"
    const val BEST_MATCH = "best_match"

    class Entry(val id: String, val name: String, private val pt: String, private val en: String) {
        val about: String get() = tr(pt, en)
    }

    val entries: List<Entry> = listOf(
        Entry(IPMA, "IPMA", "Instituto Português do Mar e da Atmosfera. Recomendado em Portugal.", "Portuguese Institute for Sea and Atmosphere. Recommended in Portugal."),
        Entry(BEST_MATCH, "Open-Meteo", "A melhor combinação de modelos para o local.", "The best mix of models for the place."),
        Entry("ecmwf_ifs025", "ECMWF", "Centro Europeu de Previsões Meteorológicas a Médio Prazo.", "European Centre for Medium-Range Weather Forecasts."),
        Entry("icon_seamless", "DWD ICON", "Serviço meteorológico alemão (Deutscher Wetterdienst).", "German weather service (Deutscher Wetterdienst)."),
        Entry("meteofrance_seamless", "Météo-France", "Serviço meteorológico francês.", "French weather service."),
        Entry("ukmo_seamless", "Met Office", "Serviço meteorológico do Reino Unido.", "UK weather service."),
        Entry("gfs_seamless", "GFS (NOAA)", "Sistema global de previsão dos EUA.", "US Global Forecast System."),
        Entry("gem_seamless", "GEM", "Serviço meteorológico do Canadá.", "Environment and Climate Change Canada."),
        Entry("metno_seamless", "MET Norway", "Instituto Meteorológico da Noruega. Mais detalhado no Norte da Europa.", "Norwegian Meteorological Institute. Most detailed in Northern Europe."),
        Entry("knmi_seamless", "KNMI", "Instituto Meteorológico dos Países Baixos. Mais detalhado no Benelux.", "Royal Netherlands Meteorological Institute. Most detailed in the Benelux."),
        Entry("dmi_seamless", "DMI", "Instituto Meteorológico da Dinamarca. Mais detalhado no Norte da Europa.", "Danish Meteorological Institute. Most detailed in Northern Europe."),
        Entry("jma_seamless", "JMA", "Agência Meteorológica do Japão.", "Japan Meteorological Agency."),
        Entry("cma_grapes_global", "CMA", "Administração Meteorológica da China.", "China Meteorological Administration."),
        Entry("bom_access_global", "BOM", "Serviço meteorológico da Austrália.", "Australian Bureau of Meteorology."),
    )

    fun name(id: String?): String = entries.firstOrNull { it.id == id }?.name ?: "Open-Meteo"
}
