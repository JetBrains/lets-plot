/*
 * Copyright (c) 2023. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.plot.base.stat

import junit.framework.TestCase
import org.hamcrest.MatcherAssert
import org.hamcrest.Matchers
import org.jetbrains.letsPlot.core.plot.base.Aes
import org.jetbrains.letsPlot.core.plot.base.DataFrame
import org.jetbrains.letsPlot.core.plot.base.aes.AestheticsBuilder
import org.jetbrains.letsPlot.core.plot.base.data.DataFrameAssert
import org.jetbrains.letsPlot.core.plot.base.data.DataFrameUtil
import org.jetbrains.letsPlot.core.plot.base.data.TransformVar
import org.jetbrains.letsPlot.core.plot.base.geom.Bin2dGeom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Bin2dStatTest {
    @Test
    fun singleRowOrColumnCoversData() {
        val values = listOf(0.0, 0.0, 1.0, 2.0)
        val df = DataFrame.Builder()
            .putNumeric(TransformVar.X, values)
            .putNumeric(TransformVar.Y, values)
            .build()

        assertTiles(df, Bin2dStat(2, 1), listOf(2.0, 2.0), 1.5, 4.0)
        assertTiles(df, Bin2dStat(1, 2), listOf(2.0, 2.0), 4.0, 1.5)
        assertTiles(df, Bin2dStat(1, 1), listOf(4.0), 4.0, 4.0)
    }

    @Test
    fun explicitBinWidthSurvivesMissingBinsAndConstantAxis() {
        val df = DataFrame.Builder()
            .putNumeric(TransformVar.X, listOf(0.0, 6.0))
            .putNumeric(TransformVar.Y, listOf(3.0, 3.0))
            .build()

        assertTiles(df, Bin2dStat(binWidthX = 2.0, binCountY = 1), listOf(1.0, 1.0), 2.0, 1.0)
        assertTiles(df, Bin2dStat(binCountX = 1, binWidthY = 3.0), listOf(2.0), 12.0, 3.0)
    }

    @Test
    fun coincidentPointsUseOneOccupiedCellOfTheExpandedGrid() {
        val df = DataFrame.Builder()
            .putNumeric(TransformVar.X, listOf(5.0, 5.0))
            .putNumeric(TransformVar.Y, listOf(-2.0, -2.0))
            .build()

        assertTiles(df, Bin2dStat(4, 2), listOf(2.0), 0.25, 0.5)
    }

    private fun assertTiles(
        df: DataFrame,
        stat: Bin2dStat,
        counts: List<Double>,
        width: Double,
        height: Double
    ) {
        val bins = stat.apply(df, SimpleStatContext(df))
        assertEquals(counts, bins.getNumeric(Stats.COUNT))
        fun values(aes: Aes<Double>) = bins.getNumeric(stat.getDefaultMapping(aes))

        val aesthetics = AestheticsBuilder(bins.rowCount())
            .x(values(Aes.X)::get)
            .y(values(Aes.Y)::get)
            .width(values(Aes.WIDTH)::get)
            .height(values(Aes.HEIGHT)::get)
            .build()
        val geom = Bin2dGeom()
        val resX = aesthetics.resolution(Aes.X, 1.0)
        val resY = aesthetics.resolution(Aes.Y, 1.0)
        val tiles = aesthetics.dataPoints().map { point ->
            val xSpan = geom.widthSpan(point, Aes.X, resX, false)!!
            val ySpan = geom.heightSpan(point, Aes.Y, resY, false)!!
            assertEquals(width, xSpan.length, 1e-10)
            assertEquals(height, ySpan.length, 1e-10)
            xSpan to ySpan
        }
        for ((x, y) in df.getNumeric(TransformVar.X).zip(df.getNumeric(TransformVar.Y))) {
            assertTrue("No occupied tile covers ($x, $y)", tiles.any { (xSpan, ySpan) ->
                x!! in xSpan && y!! in ySpan
            })
        }
    }

    @Test
    fun twoPointsInOneBin() {
        val df = DataFrameUtil.fromMap(
            mapOf(
                TransformVar.X.name to listOf(0.0, 1.0),
                TransformVar.Y.name to listOf(0.0, 0.0)
            )
        )

        val statDf = applyBin2dStat(df, 1, 1)

        // expecting count = [2]
        MatcherAssert.assertThat(statDf.getNumeric(Stats.COUNT), Matchers.contains(2.0))

        // expecting density = [0.5]
        // (because expected bin size: 2x1, area=2.0 and density must integrate to 1.0)
        MatcherAssert.assertThat(statDf.getNumeric(Stats.DENSITY), Matchers.contains(0.5))
    }

    @Test
    fun twoPointsInTwoBins() {
        val df = DataFrameUtil.fromMap(
            mapOf(
                TransformVar.X.name to listOf(0.0, 1.0),
                TransformVar.Y.name to listOf(0.0, 0.0)
            )
        )

        val statDf = applyBin2dStat(df, 2, 1)

        // expecting count = [1, 1]
        MatcherAssert.assertThat(statDf.getNumeric(Stats.COUNT), Matchers.contains(1.0, 1.0))

        // width == 0.75 -> normalization factor = 1 / 0.75
        val normFactor = 1 / 0.75
        // If density sum / normFactor == 1 -> density sum == normFactor
        @Suppress("UNCHECKED_CAST")
        val densitySum = (statDf.getNumeric(Stats.DENSITY) as List<Double>).sum()
        TestCase.assertEquals(normFactor, densitySum)

        // expecting density - half in each bin
        MatcherAssert.assertThat(statDf.getNumeric(Stats.DENSITY), Matchers.contains(densitySum / 2, densitySum / 2))
    }

    @Test
    fun twoPointsInFourBins() {
        val df = DataFrameUtil.fromMap(
            mapOf(
                TransformVar.X.name to listOf(0.0, 1.0),
                TransformVar.Y.name to listOf(0.0, 1.0)
            )
        )

        val statDf = applyBin2dStat(df, 2, 2)

        // expecting count = [1, 0, 0, 1]
        MatcherAssert.assertThat(statDf.getNumeric(Stats.COUNT), Matchers.contains(1.0, 0.0, 0.0, 1.0))

        // width == 0.75
        // hight == 0.75 -> area == 0.5625
        val normFactor = 1 / 0.5625
        // If density sum / normFactor == 1 -> density sum == normFactor
        @Suppress("UNCHECKED_CAST")
        val densitySum = (statDf.getNumeric(Stats.DENSITY) as List<Double>).sum()
        TestCase.assertEquals(normFactor, densitySum)

        // expecting density - 1/2 in first and last bins
        MatcherAssert.assertThat(
            statDf.getNumeric(Stats.DENSITY),
            Matchers.contains(densitySum / 2, 0.0, 0.0, densitySum / 2)
        )
    }

    @Test
    fun twoPointsInFourBinsDropZeroes() {
        val df = DataFrameUtil.fromMap(
            mapOf(
                TransformVar.X.name to listOf(0.0, 1.0),
                TransformVar.Y.name to listOf(0.0, 1.0)
            )
        )

        val statDf = applyBin2dStat(df, 2, 2, drop = true)

        MatcherAssert.assertThat(statDf.getNumeric(Stats.COUNT), Matchers.contains(1.0, 1.0))

        // width == 0.75
        // height == 0.75 -> area == 0.5625
        val normFactor = 1 / 0.5625
        // If density sum / normFactor == 1 -> density sum == normFactor
        @Suppress("UNCHECKED_CAST")
        val densitySum = (statDf.getNumeric(Stats.DENSITY) as List<Double>).sum()
        TestCase.assertEquals(normFactor, densitySum)

        // expecting density - 1/2 in first and last bins
        MatcherAssert.assertThat(
            statDf.getNumeric(Stats.DENSITY),
            Matchers.contains(densitySum / 2, densitySum / 2)
        )
    }

    @Test
    fun twoPointsInFourBinsWithWaight() {
        val df = DataFrameUtil.fromMap(
            mapOf(
                TransformVar.X.name to listOf(0.0, 1.0),
                TransformVar.Y.name to listOf(0.0, 1.0),
                TransformVar.WEIGHT.name to listOf(0.0, 2.0)
            )
        )

        val statDf = applyBin2dStat(df, 2, 2)

        // Only bins with count > 0
        // expecting count = [0,0,0,2]   // due to `weight`
        MatcherAssert.assertThat(statDf.getNumeric(Stats.COUNT), Matchers.contains(0.0, 0.0, 0.0, 2.0))

        // width == 0.75
        // hight == 0.75 -> area == 0.5625
        val normFactor = 1 / 0.5625
        // If density sum / normFactor == 1 -> density sum == normFactor
        @Suppress("UNCHECKED_CAST")
        val densitySum = (statDf.getNumeric(Stats.DENSITY) as List<Double>).sum()
        TestCase.assertEquals(normFactor, densitySum)

        // expecting density - all in the last bin
        MatcherAssert.assertThat(
            statDf.getNumeric(Stats.DENSITY),
            Matchers.contains(0.0, 0.0, 0.0, densitySum)
        )
    }

    companion object {
        private fun applyBin2dStat(df: DataFrame, binCountX: Int, binCountY: Int, drop: Boolean = false): DataFrame {
            val stat = Bin2dStat(
                binCountX,
                binCountY,
                null,
                null,
                drop = drop
            )
            val statCtx = SimpleStatContext(df)
            val statDf = stat.apply(df, statCtx)

            val expectedSize = if (drop) {
                -1 // don't check
            } else {
                binCountX * binCountY
            }
            DataFrameAssert.assertHasVars(
                statDf,
                listOf(Stats.X, Stats.Y, Stats.WIDTH, Stats.HEIGHT, Stats.COUNT, Stats.DENSITY),
                expectedSize
            )
            return statDf
        }

    }
}
