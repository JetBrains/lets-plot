/*
 * Copyright (c) 2026. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.spec.back

import org.jetbrains.letsPlot.core.plot.base.Aes
import org.jetbrains.letsPlot.core.plot.base.data.DataFrameUtil
import org.jetbrains.letsPlot.core.spec.config.LayerConfig
import org.jetbrains.letsPlot.core.spec.config.TestUtil
import org.junit.Test
import kotlin.math.sqrt
import kotlin.test.assertEquals

class SummaryStatBackendTest {
    @Test
    fun pointrangeUsesLayerDataAndMappings() {
        val spec = BackendTestUtil.parseOptionsServerSide(
            """
            {
                'kind': 'plot',
                'layers': [{
                    'geom': 'pointrange',
                    'stat': 'summary',
                    'fn_data': 'mean_sdl',
                    'data': {'position': [1, 1, 1], 'value': [1, 3, 5]},
                    'mapping': {'x': 'position', 'y': 'value'}
                }]
            }
            """.trimIndent()
        )
        val layer = TestUtil.createPlotConfigFrontend(spec).layerConfigs.single()
        assertEquals("value", layer.getVariableForAes(Aes.Y)?.name)
        assertEquals(listOf(3.0), DataFrameUtil.toMap(layer.ownData)["value"])
        assertInterval(layer, Aes.YMIN, Aes.YMAX)
    }

    @Test
    fun explicitSummaryOutputsStillUseInheritedY() {
        val layer = summaryLayer("pointrange", """
            'mapping': {'y': '..y..', 'ymin': '..ymin..', 'ymax': '..ymax..'}
        """)
        assertEquals("..y..", layer.getVariableForAes(Aes.Y)?.name)
        assertEquals(listOf(3.0), DataFrameUtil.toMap(layer.ownData)["..y.."])
        assertInterval(layer, Aes.YMIN, Aes.YMAX)
    }

    @Test
    fun horizontalSummaryOutputsStillUseInheritedX() {
        val layer = summaryLayer("pointrange", """
            'orientation': 'y',
            'mapping': {'x': '..y..', 'xmin': '..ymin..', 'xmax': '..ymax..'}
        """, horizontal = true)
        assertEquals("..y..", layer.getVariableForAes(Aes.X)?.name)
        assertEquals(listOf(3.0), DataFrameUtil.toMap(layer.ownData)["..y.."])
        assertInterval(layer, Aes.XMIN, Aes.XMAX)
    }

    @Test
    fun customMultiplierReachesSummaryStat() {
        val layer = summaryLayer("pointrange", "'fn_args': {'mult': 0.5}")
        val data = DataFrameUtil.toMap(layer.ownData)
        assertEquals(listOf(3.0), data["value"])
        assertEquals(listOf(2.0), data["..ymin.."])
        assertEquals(listOf(4.0), data["..ymax.."])
    }

    @Test
    fun meanSeUsesCustomMultiplier() {
        val layer = summaryLayer("pointrange", "'fn_args': {'mult': 2}", fnData = "mean_se")
        val data = DataFrameUtil.toMap(layer.ownData)
        val halfWidth = 4.0 / sqrt(3.0)
        assertEquals(listOf(3.0), data["value"])
        assertEquals(listOf(3.0 - halfWidth), data["..ymin.."])
        assertEquals(listOf(3.0 + halfWidth), data["..ymax.."])
    }

    @Test
    fun defaultSummaryBindings() {
        for (geom in listOf("pointrange", "errorbar", "ribbon")) {
            val layer = summaryLayer(geom)
            assertEquals("position", layer.getVariableForAes(Aes.X)?.name, geom)
            if (geom == "pointrange") {
                assertEquals("value", layer.getVariableForAes(Aes.Y)?.name)
                assertEquals(listOf(3.0), DataFrameUtil.toMap(layer.ownData)["value"])
            }
            assertInterval(layer, Aes.YMIN, Aes.YMAX)
        }
    }

    private fun assertInterval(layer: LayerConfig, lower: Aes<*>, upper: Aes<*>) {
        assertEquals("..ymin..", layer.getVariableForAes(lower)?.name)
        assertEquals("..ymax..", layer.getVariableForAes(upper)?.name)
        val data = DataFrameUtil.toMap(layer.ownData)
        assertEquals(listOf(-1.0), data["..ymin.."])
        assertEquals(listOf(7.0), data["..ymax.."])
    }

    private fun summaryLayer(
        geom: String,
        options: String = "",
        horizontal: Boolean = false,
        fnData: String = "mean_sdl"
    ): LayerConfig {
        val mapping = if (horizontal) "'x': 'value', 'y': 'position'" else "'x': 'position', 'y': 'value'"
        val spec = BackendTestUtil.parseOptionsServerSide(
            """
            {
                'kind': 'plot',
                'data': {'position': [1, 1, 1], 'value': [1, 3, 5]},
                'mapping': {$mapping},
                'layers': [{
                    'geom': '$geom',
                    'stat': 'summary',
                    'fn_data': '$fnData'${if (options.isEmpty()) "" else ", $options"}
                }]
            }
            """.trimIndent()
        )
        return TestUtil.createPlotConfigFrontend(spec).layerConfigs.single()
    }
}
