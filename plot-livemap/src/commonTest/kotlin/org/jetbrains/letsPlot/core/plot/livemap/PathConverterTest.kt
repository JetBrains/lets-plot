/*
 * Copyright (c) 2023. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.plot.livemap

import org.jetbrains.letsPlot.commons.intern.typedGeometry.explicitVec
import org.jetbrains.letsPlot.core.plot.base.aes.AestheticsBuilder.Companion.constant
import org.jetbrains.letsPlot.core.plot.base.geom.Bin2dGeom
import org.jetbrains.letsPlot.core.plot.base.geom.DimensionUnit
import org.jetbrains.letsPlot.core.plot.base.geom.PathGeom
import org.jetbrains.letsPlot.core.plot.base.geom.TileGeom
import org.jetbrains.letsPlot.core.plot.base.render.linetype.NamedLineType
import org.jetbrains.letsPlot.core.plot.livemap.ConverterDataHelper.AestheticsDataHelper
import org.jetbrains.letsPlot.core.plot.livemap.ConverterDataHelper.GENERIC_POINTS
import org.jetbrains.letsPlot.core.plot.livemap.ConverterDataHelper.PATH
import org.jetbrains.letsPlot.core.plot.livemap.ConverterDataHelper.createDefaultMatcher
import org.jetbrains.letsPlot.core.plot.livemap.MapObjectMatcher.Companion.eq
import org.jetbrains.letsPlot.core.plot.livemap.MapObjectMatcher.Companion.geometryEq
import org.jetbrains.letsPlot.core.plot.livemap.MapObjectMatcher.Companion.sizeEq
import org.jetbrains.letsPlot.core.plot.livemap.MapObjectMatcher.Companion.vectorEq
import org.jetbrains.letsPlot.gis.geoprotocol.Boundary
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PathConverterTest {
    private var aesData: AestheticsDataHelper? = null
    private var matcher: MapObjectMatcher? = null

    @BeforeTest
    fun setUp() {
        aesData = AestheticsDataHelper.create()
        aesData!!.addGroup(GENERIC_POINTS)

        matcher = createDefaultMatcher()
            .geometry(geometryEq(Boundary.create(PATH)))
    }

    @Test
    fun blankLineHasDashPattern() {
        aesData!!.builder().lineType(constant(NamedLineType.BLANK))

        matcher!!
            .strokeWidth(eq(1.1))
            .lineDash(vectorEq(listOf(0.0, 1.1)))

        assertMapObject()
    }

    @Test
    fun dashedLineWithoutSizeShouldBeInitializedProperly() {
        aesData!!.builder().lineType(constant(NamedLineType.DASHED))

        matcher!!
            .strokeWidth(eq(1.1))
            .lineDash(vectorEq(listOf(4.4, 4.4)))

        assertMapObject()
    }

    @Test
    fun dashedLineWithSizeShouldBeInitializedProperly() {
        aesData!!.builder()
            .lineType(constant(NamedLineType.DASHED))
            .size(constant(2.0))

        matcher!!
            .strokeWidth(eq(4.4))
            .lineDash(vectorEq(listOf(17.6, 17.6)))

        assertMapObject()
    }

    @Test
    fun path_ShouldContainOneBoundingBoxes() {
        matcher!!.locationBoundingBoxes(sizeEq(1))

        assertMapObject()
    }

    @Test
    fun tileDimensionsAreScaledOnlyForResolutionUnits() {
        val data = AestheticsDataHelper.create()
        data.addGroup(listOf(explicitVec(0.0, 0.0), explicitVec(5.0, 3.0)))
        data.builder()
            .width(constant(2.0))
            .height(constant(4.0))
        val converter = data.buildConverter()

        fun dimensions(tile: DataPointLiveMapAesthetics): Pair<Double, Double> {
            val points = tile.geometry!!
            return (points.maxOf { it.x } - points.minOf { it.x }) to
                    (points.maxOf { it.y } - points.minOf { it.y })
        }

        assertEquals(2.0 to 4.0, dimensions(converter.toTile(Bin2dGeom()).first()))
        val mixed = TileGeom().apply { heightUnit = DimensionUnit.IDENTITY }
        assertEquals(10.0 to 4.0, dimensions(converter.toTile(mixed).first()))
        assertEquals(10.0 to 12.0, dimensions(converter.toTile(TileGeom()).first()))
        assertEquals(10.0 to 12.0, dimensions(converter.toTile().first()))
    }

    private fun assertMapObject() {
        val mapObjectList = aesData!!.buildConverter().toPath(PathGeom())
        matcher!!.match(mapObjectList[0])
    }

}