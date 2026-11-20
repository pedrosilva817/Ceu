package pt.ceu.app.domain.util

enum class Agreement { AGREE, SOME, LARGE }

data class ComparisonStats(
    /** Diferença máx−mín entre modelos em cada ponto (null se menos de 2 modelos têm valor). */
    val spreads: List<Double?>,
    val maxSpreadIndex: Int?,
    val maxSpread: Double,
    val meanSpread: Double,
    val agreement: Agreement,
)

/** Mede a divergência entre séries de vários modelos alinhadas no mesmo eixo temporal. */
object ModelComparison {

    /**
     * @param series uma lista de valores por modelo, todas com o mesmo comprimento (null = sem dado).
     * @param someThreshold divergência média a partir da qual há "alguma divergência".
     * @param largeThreshold divergência média a partir da qual há "grande divergência".
     */
    fun analyze(series: List<List<Double?>>, someThreshold: Double, largeThreshold: Double): ComparisonStats {
        val length = series.maxOfOrNull { it.size } ?: 0
        val spreads = List(length) { i ->
            val values = series.mapNotNull { it.getOrNull(i) }
            if (values.size < 2) null else values.max() - values.min()
        }
        val known = spreads.withIndex().filter { it.value != null }
        if (known.isEmpty()) {
            return ComparisonStats(spreads, null, 0.0, 0.0, Agreement.AGREE)
        }
        val max = known.maxBy { it.value!! }
        val mean = known.sumOf { it.value!! } / known.size
        val agreement = when {
            mean < someThreshold -> Agreement.AGREE
            mean < largeThreshold -> Agreement.SOME
            else -> Agreement.LARGE
        }
        return ComparisonStats(spreads, max.index, max.value!!, mean, agreement)
    }
}
