/*
 * Copyright (c) 2021. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.spec.config

import demoAndTestShared.parsePlotSpec
import org.jetbrains.letsPlot.core.spec.Option.Plot.SCALES
import org.jetbrains.letsPlot.core.spec.Option.Scale.CONTINUOUS_TRANSFORM
import org.jetbrains.letsPlot.core.spec.Option.Scale.NAME
import org.jetbrains.letsPlot.core.spec.PlotConfigUtil
import org.jetbrains.letsPlot.core.spec.front.PlotConfigFrontend
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlotConfigTest {
    @Test
    fun fixedCoordinatesRejectFreeWrapScales() {
        for (scales in listOf("free", "free_x", "free_y")) {
            val error = assertFailsWith<IllegalArgumentException>(scales) {
                wrapPlot("fixed", scales)
            }
            assertEquals("coord_fixed() doesn't support free scales in facet_wrap(). Use scales='fixed'.", error.message)
        }
    }

    @Test
    fun compatibleWrapScalesAreAccepted() {
        wrapPlot("fixed", "fixed")
        wrapPlot("cartesian", "free")
    }

    private fun wrapPlot(coord: String, scales: String) {
        val spec = """
            {
                'kind': 'plot',
                'data': {'x': [0, 0, 2, 0, 0, 8], 'y': [0, 1, 0, 0, 2, 0], 'f': ['a', 'a', 'a', 'b', 'b', 'b']},
                'mapping': {'x': 'x', 'y': 'y'},
                'layers': [{'geom': 'point'}],
                'coord': {'name': '$coord'},
                'facet': {'name': 'wrap', 'facets': 'f', 'scales': '$scales', 'nrow': 1}
            }
        """.trimIndent()
        PlotConfigFrontend.createForTesting(parsePlotSpec(spec)) {}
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