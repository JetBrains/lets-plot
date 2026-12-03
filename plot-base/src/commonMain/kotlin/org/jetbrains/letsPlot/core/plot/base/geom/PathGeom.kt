/*
 * Copyright (c) 2023. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.plot.base.geom

import org.jetbrains.letsPlot.core.plot.base.Aesthetics
import org.jetbrains.letsPlot.core.plot.base.CoordinateSystem
import org.jetbrains.letsPlot.core.plot.base.GeomContext
import org.jetbrains.letsPlot.core.plot.base.PositionAdjustment
import org.jetbrains.letsPlot.core.plot.base.geom.legend.HLineLegendKeyElementFactory
import org.jetbrains.letsPlot.core.plot.base.geom.util.GeomUtil
import org.jetbrains.letsPlot.core.plot.base.geom.util.LinesHelper
import org.jetbrains.letsPlot.core.plot.base.geom.util.TargetCollectorHelper
import org.jetbrains.letsPlot.core.plot.base.render.LegendKeyElementFactory
import org.jetbrains.letsPlot.core.plot.base.render.SvgRoot

open class PathGeom : GeomBase() {

    var animation: Any? = null
    var flat: Boolean = false
    var geodesic: Boolean = false

    override val legendKeyElementFactory: LegendKeyElementFactory
        get() = LEGEND_KEY_ELEMENT_FACTORY

    override fun buildIntern(
        root: SvgRoot,
        aesthetics: Aesthetics,
        pos: PositionAdjustment,
        coord: CoordinateSystem,
        ctx: GeomContext
    ) {
        val (dataPoints, invalidDataPoints) = filterDataPoints(aesthetics.dataPoints())

        val linesHelper = LinesHelper(pos, coord, ctx)
        linesHelper.setResamplingEnabled(!coord.isLinear && !flat)

        val closePath = linesHelper.meetsRadarPlotReq()
        val pathData = linesHelper.createPathData(dataPoints, GeomUtil.TO_LOCATION_X_Y, closePath)

        val targetCollectorHelper = TargetCollectorHelper(ctx)
        targetCollectorHelper.addVariadicPaths(pathData)

        val svgPath = linesHelper.renderPaths(pathData, filled = false)
        root.appendNodes(svgPath)

        ctx.droppedPointsReporter().report(invalidDataPoints + linesHelper.getDroppedPoints())
    }

    companion object {
        const val HANDLES_GROUPS = true
        private val LEGEND_KEY_ELEMENT_FACTORY = HLineLegendKeyElementFactory(strokeAlphaEnabled = true)
    }
}
