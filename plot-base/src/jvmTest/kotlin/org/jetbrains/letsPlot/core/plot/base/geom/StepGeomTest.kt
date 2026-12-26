/*
 * Copyright (c) 2026. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.plot.base.geom

import org.jetbrains.letsPlot.commons.geometry.DoubleVector
import org.jetbrains.letsPlot.commons.interval.DoubleSpan
import org.jetbrains.letsPlot.core.plot.base.BogusContext
import org.jetbrains.letsPlot.core.plot.base.aes.AestheticsBuilder
import org.jetbrains.letsPlot.core.plot.base.coord.Coords
import org.jetbrains.letsPlot.core.plot.base.geom.StepGeom.Direction
import org.jetbrains.letsPlot.core.plot.base.geom.util.LinesHelper
import org.jetbrains.letsPlot.core.plot.base.pos.PositionAdjustments
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StepGeomTest {
    @Test
    fun directions() {
        assertEquals(Direction.HV, StepGeom.DEF_DIRECTION)
        assertEquals(Direction.MID, Direction.toDirection("mid"))
        assertEquals(Direction.MID, Direction.toDirection("MID"))
        assertFailsWith<IllegalArgumentException> { StepGeom().setDirection("invalid") }

        val a = DoubleVector(1.0, 2.0)
        val b = DoubleVector(6.0, 8.0)
        val points = listOf(a, b)
        val hv = listOf(a, DoubleVector(6.0, 2.0), b)
        val vh = listOf(a, DoubleVector(1.0, 8.0), b)
        assertEquals(hv, Direction.HV.stepCoordinates(points, flipped = false))
        assertEquals(vh, Direction.VH.stepCoordinates(points, flipped = false))
        assertEquals(vh, Direction.HV.stepCoordinates(points, flipped = true))
        assertEquals(hv, Direction.VH.stepCoordinates(points, flipped = true))
    }

    @Test
    fun midpointUsesEachIntervalAlongTheOriginalXAxis() {
        val a = DoubleVector(1.0, 8.0)
        val b = DoubleVector(6.0, 2.0)
        val c = DoubleVector(8.0, 4.0)
        val points = listOf(a, b, c)
        val expected = listOf(
            a, DoubleVector(3.5, 8.0), DoubleVector(3.5, 2.0),
            b, DoubleVector(7.0, 2.0), DoubleVector(7.0, 4.0), c
        )
        assertEquals(expected, Direction.MID.stepCoordinates(points, flipped = false))
        assertEquals(expected.map { it.flip() }, Direction.MID.stepCoordinates(points.map { it.flip() }, flipped = true))
    }

    @Test
    fun interleavedGroupsKeepSeparateStepsAndOriginalObservationIndices() {
        val aes = AestheticsBuilder(4)
            .x(listOf(6.0, 2.0, 1.0, 8.0)::get)
            .y(listOf(4.0, 3.0, 2.0, 5.0)::get)
            .group(listOf(0, 1, 0, 1)::get)
            .build()
        val domain = DoubleSpan(0.0, 10.0)
        val coord = Coords.DemoAndTest.create(domain, domain, DoubleVector(10.0, 10.0))
        val helper = LinesHelper(PositionAdjustments.identity(), coord, BogusContext)
        val (data, _) = StepGeom().filterDataPoints(aes.dataPoints())
        val paths = helper.createPaths(data, { DoubleVector(it.x()!!, it.y()!!) }, sorted = true)
        val steps = paths.map { Direction.MID.stepCoordinates(it.coordinates, flipped = false) }

        assertEquals(listOf(1.0, 3.5, 3.5, 6.0), steps[0].map { it.x })
        assertEquals(listOf(2.0, 5.0, 5.0, 8.0), steps[1].map { it.x })
        assertEquals(listOf(listOf(2, 0), listOf(1, 3)), paths.map { path -> path.aesthetics.map { it.index() } })
    }
}
