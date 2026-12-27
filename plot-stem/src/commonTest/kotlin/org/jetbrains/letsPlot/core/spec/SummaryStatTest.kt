/*
 * Copyright (c) 2026. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.spec

import org.jetbrains.letsPlot.core.plot.base.Aes
import org.jetbrains.letsPlot.core.plot.base.DataFrame
import org.jetbrains.letsPlot.core.plot.base.StatKind
import org.jetbrains.letsPlot.core.plot.base.data.TransformVar
import org.jetbrains.letsPlot.core.plot.base.stat.SimpleStatContext
import org.jetbrains.letsPlot.core.plot.base.stat.Stats
import org.jetbrains.letsPlot.core.spec.config.OptionsAccessor
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SummaryStatTest {
    private val data = DataFrame.Builder()
        .putNumeric(TransformVar.X, listOf(1.0, 2.0, 1.0, 1.0, 1.0, 1.0))
        .putNumeric(TransformVar.Y, listOf(5.0, 9.0, 1.0, null, 1.0, 1.0))
        .build()

    private fun summarize(vararg options: Pair<String, Any>, input: DataFrame = data): DataFrame {
        val stat = StatProto.createStat(StatKind.SUMMARY, OptionsAccessor(mapOf(*options)))
        assertEquals(Stats.Y, stat.getDefaultMapping(Aes.Y))
        assertEquals(Stats.Y_MIN, stat.getDefaultMapping(Aes.YMIN))
        assertEquals(Stats.Y_MAX, stat.getDefaultMapping(Aes.YMAX))
        return stat.apply(input, SimpleStatContext(input))
    }

    @Test
    fun meanSdlUsesTwoSampleStandardDeviationsPerGroup() {
        val result = summarize("fn_data" to "mean_sdl")
        assertEquals(listOf(1.0, 2.0), result.getNumeric(Stats.X))
        assertEquals(listOf(2.0, 9.0), result.getNumeric(Stats.Y))
        assertEquals(listOf(-2.0, null), result.getNumeric(Stats.Y_MIN))
        assertEquals(listOf(6.0, null), result.getNumeric(Stats.Y_MAX))
    }

    @Test
    fun meanSeUsesFiniteCountAndAcceptsMultiplier() {
        val result = summarize("fn_data" to "mean_se")
        assertEquals(listOf(1.0, null), result.getNumeric(Stats.Y_MIN))
        assertEquals(listOf(3.0, null), result.getNumeric(Stats.Y_MAX))

        val scaled = summarize("fn_data" to "mean_se", "fn_args" to mapOf("mult" to 1.5))
        assertEquals(listOf(0.5, null), scaled.getNumeric(Stats.Y_MIN))
        assertEquals(listOf(3.5, null), scaled.getNumeric(Stats.Y_MAX))
    }

    @Test
    fun extremeMagnitudesPreserveSampleDeviationAndStandardError() {
        for (magnitude in listOf(1e155, 1e-200)) {
            val input = DataFrame.Builder()
                .putNumeric(TransformVar.Y, listOf(-magnitude, magnitude))
                .build()
            for ((fn, width) in listOf("mean_sdl" to 2.0 * sqrt(2.0), "mean_se" to 1.0)) {
                val result = summarize("fn_data" to fn, input = input)
                assertEquals(listOf(0.0), result.getNumeric(Stats.Y))
                assertEquals(-width, result.getNumeric(Stats.Y_MIN).single()!! / magnitude, 1e-14)
                assertEquals(width, result.getNumeric(Stats.Y_MAX).single()!! / magnitude, 1e-14)

                val collapsed = summarize("fn_data" to fn, "fn_args" to mapOf("mult" to 0), input = input)
                assertEquals(listOf(0.0), collapsed.getNumeric(Stats.Y_MIN))
                assertEquals(listOf(0.0), collapsed.getNumeric(Stats.Y_MAX))
            }
        }
    }

    @Test
    fun oppositeSignsPreserveTheSmallObservation() {
        val input = DataFrame.Builder().putNumeric(TransformVar.Y, listOf(1e16, -1e16, 1.0)).build()
        val result = summarize("fn_data" to "mean_se", input = input)
        assertEquals(listOf(1.0 / 3.0), result.getNumeric(Stats.Y))
    }

    @Test
    fun fractionalMultiplierKeepsRepresentableBoundsFinite() {
        val input = DataFrame.Builder().putNumeric(TransformVar.Y, listOf(-1.5e308, 1.5e308)).build()
        val result = summarize("fn_data" to "mean_sdl", "fn_args" to mapOf("mult" to 0.5), input = input)
        val bound = 1.5 / kotlin.math.sqrt(2.0)
        assertEquals(-bound, result.getNumeric(Stats.Y_MIN).single()!! / 1e308, 1e-14)
        assertEquals(bound, result.getNumeric(Stats.Y_MAX).single()!! / 1e308, 1e-14)
    }

    @Test
    fun largeOffsetPreservesSampleDeviationInBothOrders() {
        val base = 1e16
        val values = listOf(base, base + 2.0)
        for (order in listOf(values, values.reversed())) {
            val input = DataFrame.Builder().putNumeric(TransformVar.Y, order).build()
            val result = summarize("fn_data" to "mean_sdl", input = input)
            assertEquals(listOf(base), result.getNumeric(Stats.Y))
            assertEquals(listOf(base - 2.0), result.getNumeric(Stats.Y_MIN))
            assertEquals(listOf(base + 2.0), result.getNumeric(Stats.Y_MAX))
        }
    }

    @Test
    fun constantDecimalGroupHasExactlyZeroSpread() {
        val input = DataFrame.Builder()
            .putNumeric(TransformVar.Y, List(10) { 0.1 })
            .build()
        for (fn in listOf("mean_sdl", "mean_se")) {
            val result = summarize("fn_data" to fn, input = input)
            for (variable in listOf(Stats.Y, Stats.Y_MIN, Stats.Y_MAX)) {
                assertEquals(listOf(0.1), result.getNumeric(variable), fn)
            }
        }
    }

    @Test
    fun zeroMultiplierCollapsesBoundsForGroupsWithDefinedVariance() {
        val result = summarize("fn_data" to "mean_sdl", "fn_args" to mapOf("mult" to 0))
        assertEquals(listOf(2.0, null), result.getNumeric(Stats.Y_MIN))
        assertEquals(listOf(2.0, null), result.getNumeric(Stats.Y_MAX))
    }

    @Test
    fun standardErrorUsesOnlyFinitePairs() {
        val input = DataFrame.Builder()
            .putNumeric(TransformVar.X, listOf(1.0, 1.0, 1.0, 1.0, 1.0, Double.NaN))
            .putNumeric(TransformVar.Y, listOf(1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 3.0, 9.0))
            .build()
        val result = summarize("fn_data" to "mean_se", input = input)
        assertEquals(listOf(2.0), result.getNumeric(Stats.Y))
        assertEquals(listOf(1.0), result.getNumeric(Stats.Y_MIN))
        assertEquals(listOf(3.0), result.getNumeric(Stats.Y_MAX))
    }

    @Test
    fun separateFunctionsStillReceiveSortedValues() {
        val unsorted = DataFrame.Builder()
            .putNumeric(TransformVar.Y, listOf(5.0, 1.0, 3.0, 7.0))
            .build()
        val result = summarize("fun" to "median", input = unsorted)
        assertEquals(listOf(4.0), result.getNumeric(Stats.Y))
        assertEquals(listOf(1.0), result.getNumeric(Stats.Y_MIN))
        assertEquals(listOf(7.0), result.getNumeric(Stats.Y_MAX))
    }

    @Test
    fun invalidOptionsAreRejected() {
        for (key in listOf("fun", "fun_min", "fun_max")) {
            assertFailsWith<IllegalArgumentException> { summarize("fn_data" to "mean_se", key to "mean") }
        }
        assertFailsWith<IllegalArgumentException> { summarize("fn_data" to "unknown") }
        assertFailsWith<IllegalArgumentException> { summarize("fn_args" to mapOf("mult" to 1)) }
        assertFailsWith<IllegalArgumentException> {
            summarize("fn_data" to "mean_se", "fn_args" to mapOf("mult" to 1, "extra" to 2))
        }
        assertFailsWith<IllegalArgumentException> {
            summarize("fn_data" to "mean_se", "fn_args" to listOf(1))
        }
        for (mult in listOf(-1, Double.NaN, Double.POSITIVE_INFINITY, "1", true)) {
            assertFailsWith<IllegalArgumentException> {
                summarize("fn_data" to "mean_sdl", "fn_args" to mapOf("mult" to mult))
            }
        }
    }
}
