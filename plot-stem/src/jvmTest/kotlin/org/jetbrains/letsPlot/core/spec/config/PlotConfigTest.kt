/*
 * Copyright (c) 2021. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.spec.config

import demoAndTestShared.parsePlotSpec
import org.jetbrains.letsPlot.core.plot.base.Aes
import org.jetbrains.letsPlot.core.plot.base.aes.AestheticsBuilder
import org.jetbrains.letsPlot.core.plot.base.geom.DimensionUnit
import org.jetbrains.letsPlot.core.plot.base.geom.TileGeom
import org.jetbrains.letsPlot.core.plot.builder.assemble.geom.GeomProvider
import org.jetbrains.letsPlot.core.spec.Option.Plot.SCALES
import org.jetbrains.letsPlot.core.spec.Option.Scale.CONTINUOUS_TRANSFORM
import org.jetbrains.letsPlot.core.spec.Option.Scale.NAME
import org.jetbrains.letsPlot.core.spec.PlotConfigUtil
import org.jetbrains.letsPlot.core.spec.front.PlotConfigFrontend
import kotlin.test.Test
import kotlin.test.assertEquals

class PlotConfigTest {
    @Test
    fun tileUnitsFollowStatAndExplicitOverrides() {
        val spec = parsePlotSpec(
            """
            {'kind': 'plot', 'data': {
                '..x..': [0, 5], '..y..': [0, 3], '..count..': [1, 1],
                '..width..': [5, 5], '..height..': [3, 3], 'fraction': [0.8, 0.8]
            }, 'layers': [
                {'geom': 'bin2d'},
                {'geom': 'bin2d', 'stat': 'identity'},
                {'geom': 'tile'},
                {'geom': 'tile', 'stat': 'bin2d', 'width_unit': 'res'},
                {'geom': 'tile', 'stat': 'bin2d', 'width': 0.8},
                {'geom': 'bin2d', 'height': 0.5},
                {'geom': 'tile', 'stat': 'bin2d', 'mapping': {'height': 'fraction'}}
            ]}
            """.trimIndent()
        )
        val config = PlotConfigFrontend.createForTesting(spec) {}
        val tiles = config.layerConfigs.map { layer ->
            val context = object : GeomProvider.Context() {
                override fun hasBinding(aes: Aes<*>) = layer.getVariableForAes(aes) != null
                override fun hasConstant(aes: Aes<*>) = aes in layer.constantsMap
            }
            val provider = layer.geomProto.geomProvider(layer, layer.aopConversion, config.theme.exponentFormat)
            provider.createGeom(context) as TileGeom
        }
        val units = tiles.map { it.widthUnit to it.heightUnit }
        assertEquals(DimensionUnit.IDENTITY to DimensionUnit.IDENTITY, units[0])
        assertEquals(DimensionUnit.RESOLUTION to DimensionUnit.RESOLUTION, units[1])
        assertEquals(DimensionUnit.RESOLUTION to DimensionUnit.RESOLUTION, units[2])
        assertEquals(DimensionUnit.RESOLUTION to DimensionUnit.IDENTITY, units[3])
        assertEquals(DimensionUnit.IDENTITY to DimensionUnit.RESOLUTION, units[6])

        fun assertSize(index: Int, width: Double, height: Double, expectedWidth: Double, expectedHeight: Double) {
            val aesthetics = AestheticsBuilder(2)
                .x { it * 5.0 }
                .y { it * 3.0 }
                .width { width }
                .height { height }
                .build()
            val point = aesthetics.dataPoints().first()
            val tile = tiles[index]
            val resX = aesthetics.resolution(Aes.X, 1.0)
            val resY = aesthetics.resolution(Aes.Y, 1.0)
            assertEquals(expectedWidth, tile.widthSpan(point, Aes.X, resX, false)!!.length)
            assertEquals(expectedHeight, tile.heightSpan(point, Aes.Y, resY, false)!!.length)
        }
        assertEquals(null, config.layerConfigs[3].getVariableForAes(Aes.WIDTH))
        assertSize(3, 1.0, 3.0, 5.0, 3.0)
        assertSize(4, 0.8, 3.0, 4.0, 3.0)
        assertSize(5, 5.0, 0.5, 5.0, 1.5)
    }

    @Test
    fun scaleOptionsAreMergedForTheSameAes() {
        val spec = "{" +
                "   'kind': 'plot'," +
                "   'scales': [" +
                "               {" +
                "                  'aesthetic': 'x'," +
                "                  'name': 'name_test'" +
                "               }" +
                "               ," +
                "               {" +
                "                  'aesthetic': 'x'," +
                "                  'trans': 'log10'" +
                "               }" +
                "           ]" +
                "}"

        val opts = parsePlotSpec(spec)
        val plotConfig = PlotConfigFrontend.createForTesting(opts) {}

        val scaleConfigs = PlotConfigUtil.createScaleConfigs(
            plotConfig.getList(SCALES),
            plotConfig.aopConversion,
            plotConfig.dataTypeByAes,
            plotConfig.tz
        )
        assertEquals(1, scaleConfigs.size.toLong())
        assertEquals("name_test", scaleConfigs[0].getString(NAME))
        assertEquals("log10", scaleConfigs[0].getString(CONTINUOUS_TRANSFORM))
    }
}