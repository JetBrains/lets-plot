/*
 * Copyright (c) 2026. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.plot.base.stat

import org.jetbrains.letsPlot.core.plot.base.DataFrame
import org.jetbrains.letsPlot.core.plot.base.data.TransformVar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ContourStatUtilTest {
    @Test
    fun columnMajorGridMatchesRowMajorGrid() {
        val expected = contours(
            listOf(0.0, 1.0, 0.0, 1.0),
            listOf(0.0, 0.0, 1.0, 1.0),
            listOf(0.0, 2.0, 1.0, 3.0)
        )
        val actual = contours(
            listOf(0.0, 0.0, 1.0, 1.0),
            listOf(0.0, 1.0, 0.0, 1.0),
            listOf(0.0, 1.0, 2.0, 3.0)
        )
        assertTrue(expected.getValue(1.5).isNotEmpty())
        assertEquals(expected, actual)
    }

    @Test
    fun shuffledRectangularGridPreservesValuesAtCoordinates() {
        val x = listOf(-2.0, 0.0, 2.0, -2.0, 0.0, 2.0)
        val y = listOf(3.0, 3.0, 3.0, 4.0, 4.0, 4.0)
        val z = listOf(0.0, 1.0, 4.0, 2.0, 3.0, 5.0)
        val order = listOf(5, 0, 4, 2, 1, 3)
        assertEquals(contours(x, y, z), contours(x.slice(order), y.slice(order), z.slice(order)))
    }

    @Test
    fun duplicatePointCannotReplaceMissingPoint() {
        assertFailsWith<IllegalArgumentException> {
            contours(
                listOf(0.0, 1.0, 0.0, 0.0),
                listOf(0.0, 0.0, 1.0, 1.0),
                listOf(0.0, 2.0, 1.0, 3.0)
            )
        }
    }

    private fun contours(x: List<Double>, y: List<Double>, z: List<Double>) =
        ContourStatUtil.computeContours(
            DataFrame.Builder()
                .putNumeric(TransformVar.X, x)
                .putNumeric(TransformVar.Y, y)
                .putNumeric(TransformVar.Z, z)
                .build(),
            listOf(1.5)
        )
}
