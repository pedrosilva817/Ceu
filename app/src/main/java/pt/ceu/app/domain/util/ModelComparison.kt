package pt.ceu.app.domain.util

enum class Agreement { AGREE, SOME, LARGE }

data class ComparisonStats(
    /** Max−min difference between models at each point (null if fewer than 2 models have a value). */
    val spreads: List<Double?>,
    val maxSpreadIndex: Int?,
    val maxSpread: Double,
    val meanSpread: Double,
    val agreement: Agreement,
)

/** Measures the divergence between several models' series aligned on the same time axis. */
object ModelComparison {

    /**
     * @param series one list of values per model, all the same length (null = no data).
     * @param someThreshold mean divergence from which there is "some divergence".
     * @param largeThreshold mean divergence from which there is "large divergence".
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
