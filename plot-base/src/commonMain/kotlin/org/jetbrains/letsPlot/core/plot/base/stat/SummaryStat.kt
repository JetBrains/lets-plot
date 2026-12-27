/*
 * Copyright (c) 2023. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.plot.base.stat

import org.jetbrains.letsPlot.core.commons.data.SeriesUtil
import org.jetbrains.letsPlot.core.plot.base.Aes
import org.jetbrains.letsPlot.core.plot.base.DataFrame
import org.jetbrains.letsPlot.core.plot.base.StatContext
import org.jetbrains.letsPlot.core.plot.base.data.TransformVar
import kotlin.math.abs
import kotlin.math.sqrt

class SummaryStat private constructor(
    private val summarize: (List<Double>) -> Summary
) : BaseStat(DEF_MAPPING) {
    private data class Summary(val y: Double, val min: Double?, val max: Double?)

    constructor(
        yAggFunction: (List<Double>) -> Double,
        yMinAggFunction: (List<Double>) -> Double,
        yMaxAggFunction: (List<Double>) -> Double
    ) : this({ values ->
        val sorted = values.sorted()
        Summary(yAggFunction(sorted), yMinAggFunction(sorted), yMaxAggFunction(sorted))
    })

    override fun consumes(): List<Aes<*>> {
        return listOf(Aes.X, Aes.Y)
    }

    override fun apply(data: DataFrame, statCtx: StatContext, messageConsumer: (s: String) -> Unit): DataFrame {
        if (!hasRequiredValues(data, Aes.Y)) {
            return withEmptyStatValues()
        }

        val ys = data.getNumeric(TransformVar.Y)
        val xs = if (data.has(TransformVar.X)) {
            data.getNumeric(TransformVar.X)
        } else {
            List(ys.size) { 0.0 }
        }
        val filteredSize = xs.zip(ys).count { (x, y) -> SeriesUtil.allFinite(x, y) }
        emitRemovedNonFiniteValuesMessage(data.rowCount() - filteredSize, data.rowCount(), messageConsumer)

        val statData = buildStat(xs, ys)

        val builder = DataFrame.Builder()
        for ((variable, series) in statData) {
            builder.putNumeric(variable, series)
        }
        return builder.build()
    }

    private fun buildStat(
        xs: List<Double?>,
        ys: List<Double?>
    ): Map<DataFrame.Variable, List<Double?>> {
        val binnedData = SeriesUtil.filterFinite(xs, ys)
            .let { (xs, ys) -> xs zip ys }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })

        if (binnedData.isEmpty()) {
            return mapOf(
                Stats.X to emptyList(),
                Stats.Y to emptyList(),
                Stats.Y_MIN to emptyList(),
                Stats.Y_MAX to emptyList(),
            )
        }

        val statX = ArrayList<Double>()
        val statY = ArrayList<Double>()
        val statYMin = ArrayList<Double?>()
        val statYMax = ArrayList<Double?>()
        for ((x, bin) in binnedData) {
            val summary = summarize(bin)
            statX.add(x)
            statY.add(summary.y)
            statYMin.add(summary.min)
            statYMax.add(summary.max)
        }

        return mapOf(
            Stats.X to statX,
            Stats.Y to statY,
            Stats.Y_MIN to statYMin,
            Stats.Y_MAX to statYMax,
        )
    }

    companion object {
        val DEF_QUANTILES = Triple(0.25, 0.5, 0.75)

        fun meanInterval(mult: Double, standardError: Boolean): SummaryStat {
            require(mult.isFinite() && mult >= 0) { "mult must be finite and non-negative" }
            return SummaryStat { values ->
                // Scale by a power of two to keep squares in range without rounding ordinary inputs.
                val magnitude = values.maxOf { abs(it) }
                val scale = Double.fromBits(magnitude.toBits() and 0x7ff0000000000000L)
                    .coerceAtLeast(Double.fromBits(1L shl 52)) // Smallest normal double.
                // Keep small differences even when the mean rounds to one of the observations.
                val origin = values.first() / scale
                // Compensate the sum when large observations of opposite sign cancel.
                var sum = 0.0
                var correction = 0.0
                var offsetSum = 0.0
                for (value in values) {
                    val scaled = value / scale
                    val next = sum + scaled
                    correction += if (abs(sum) >= abs(scaled)) (sum - next) + scaled else (scaled - next) + sum
                    sum = next
                    offsetSum += scaled - origin
                }
                val mean = ((sum + correction) / values.size) * scale
                val meanOffset = offsetSum / values.size
                if (values.size == 1) {
                    Summary(mean, null, null)
                } else if (mult == 0.0) {
                    Summary(mean, mean, mean)
                } else {
                    val sumSquares = values.sumOf {
                        val deviation = (it / scale - origin) - meanOffset
                        deviation * deviation
                    }
                    val sd = sqrt(sumSquares / (values.size - 1))
                    val spread = if (standardError) sd / sqrt(values.size.toDouble()) else sd
                    val halfWidth = if (mult < 1.0) (mult * spread) * scale else mult * (spread * scale)
                    Summary(mean, mean - halfWidth, mean + halfWidth)
                }
            }
        }

        private val DEF_MAPPING: Map<Aes<*>, DataFrame.Variable> = mapOf(
            Aes.X to Stats.X,
            Aes.Y to Stats.Y,
            Aes.YMIN to Stats.Y_MIN,
            Aes.YMAX to Stats.Y_MAX
        )
    }
}
