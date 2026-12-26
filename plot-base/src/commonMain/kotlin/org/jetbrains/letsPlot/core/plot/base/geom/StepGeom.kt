/*
 * Copyright (c) 2023. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.plot.base.geom

import org.jetbrains.letsPlot.commons.geometry.DoubleRectangle
import org.jetbrains.letsPlot.commons.geometry.DoubleVector
import org.jetbrains.letsPlot.core.commons.data.SeriesUtil
import org.jetbrains.letsPlot.core.plot.base.*
import org.jetbrains.letsPlot.core.plot.base.geom.util.GeomUtil
import org.jetbrains.letsPlot.core.plot.base.geom.util.LinesHelper
import org.jetbrains.letsPlot.core.plot.base.geom.util.TargetCollectorHelper
import org.jetbrains.letsPlot.core.plot.base.render.SvgRoot

class StepGeom : LineGeom() {
    private var myDirection = DEF_DIRECTION
    var padded = DEF_PADDED

    fun setDirection(dir: String) {
        myDirection = Direction.toDirection(dir)
    }

    override fun filterDataPoints(dataPoints: Iterable<DataPointAesthetics>): Pair<Iterable<DataPointAesthetics>, Iterable<DataPointAesthetics>> {
        // filter out points with NaN x-values but keep +/-Infinity (for 'padded' mode)
        val (data, invalid) = dataPoints.partition { p: DataPointAesthetics ->
            val x = p.x()
            x != null && (x.isFinite() || x.isInfinite())
        }

        return GeomUtil.ordered_X(data) to invalid
    }

    override fun buildIntern(
        root: SvgRoot,
        aesthetics: Aesthetics,
        pos: PositionAdjustment,
        coord: CoordinateSystem,
        ctx: GeomContext
    ) {
        val (dataPoints, invalidDataPoints) = filterDataPoints(aesthetics.dataPoints())

        val linesHelper = LinesHelper(pos, coord, ctx)

        val pathDataList = linesHelper.createPaths(dataPoints, toLocationFor(overallAesBounds(ctx)))
        val linePaths = linesHelper.createSteps(pathDataList, myDirection, ctx.flipped)

        root.appendNodes(linePaths)

        // Only observations have tooltip data, not the intermediate step corners.
        val targetCollectorHelper = TargetCollectorHelper(ctx)
        targetCollectorHelper.addPaths(pathDataList)

        ctx.droppedPointsReporter().report(invalidDataPoints + linesHelper.getDroppedPoints())
    }

    private fun toLocationFor(viewPort: DoubleRectangle): (DataPointAesthetics) -> DoubleVector? {
        return { p ->
            val x = p.x()
            val y = p.y()
            when {
                SeriesUtil.isFinite(x) && SeriesUtil.isFinite(y) -> DoubleVector(x!!, y!!)
                !SeriesUtil.isFinite(y) -> null
                padded && x == Double.NEGATIVE_INFINITY -> DoubleVector(viewPort.left, y!!)
                padded && x == Double.POSITIVE_INFINITY -> DoubleVector(viewPort.right, y!!)
                else -> null
            }
        }
    }

    enum class Direction {
        HV, VH, MID;

        internal fun stepCoordinates(points: List<DoubleVector>, flipped: Boolean): List<DoubleVector> {
            if (points.size < 2) return points

            val result = ArrayList<DoubleVector>()
            result.add(points.first())
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val point = points[i]
                when (this) {
                    HV, VH -> {
                        val horizontalFirst = (this == HV) != flipped
                        result.add(if (horizontalFirst) DoubleVector(point.x, prev.y) else DoubleVector(prev.x, point.y))
                    }
                    MID -> {
                        // The original x-axis runs vertically in flipped client coordinates.
                        if (flipped) {
                            val midY = (prev.y + point.y) / 2
                            result.add(DoubleVector(prev.x, midY))
                            result.add(DoubleVector(point.x, midY))
                        } else {
                            val midX = (prev.x + point.x) / 2
                            result.add(DoubleVector(midX, prev.y))
                            result.add(DoubleVector(midX, point.y))
                        }
                    }
                }
                result.add(point)
            }
            return result
        }

        companion object {

            fun toDirection(str: String): Direction {
                return when (str) {
                    "hv", "HV" -> HV
                    "vh", "VH" -> VH
                    "mid", "MID" -> MID
                    else -> throw IllegalArgumentException("Invalid direction '$str'. Expected 'hv', 'vh' or 'mid'.")
                }
            }
        }
    }

    companion object {
        // default
        val DEF_DIRECTION = Direction.HV
        const val DEF_PADDED = false

        const val HANDLES_GROUPS = LineGeom.HANDLES_GROUPS
    }
}
