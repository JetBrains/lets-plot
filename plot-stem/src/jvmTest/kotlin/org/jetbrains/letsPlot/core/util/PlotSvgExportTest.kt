package org.jetbrains.letsPlot.core.util

import demoAndTestShared.parsePlotSpec
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.letsPlot.commons.geometry.DoubleVector
import org.jetbrains.letsPlot.commons.xml.Xml
import org.jetbrains.letsPlot.commons.xml.Xml.XmlNode
import org.jetbrains.letsPlot.core.util.PlotExportCommon.SizeUnit
import kotlin.test.Test

class PlotSvgExportTest {
    @Test
    fun `single point sized in radial units fits the polar panel`() {
        assertThat(polarPointRadius("y")).isBetween(30.0, 100.0)
    }

    @Test
    fun `radial size follows the flipped polar axis`() {
        assertThat(polarPointRadius("x", theta = "y")).isBetween(30.0, 100.0)
    }

    private fun polarPointRadius(unit: String, theta: String = "x"): Double {
        val spec = parsePlotSpec("""
            {
              "kind": "plot",
              "coord": {"name": "polar", "theta": "$theta"},
              "layers": [{
                "geom": "point", "x": 0, "y": 0, "size": 10,
                "size_unit": "$unit", "color": "#123456"
              }]
            }
        """.trimIndent())
        val svg = MonolithicCommon.buildSvgImageFromRawSpecs(spec, DoubleVector(400, 400)) { }

        fun findPoint(node: XmlNode.Element): XmlNode.Element? {
            if (node.name == "circle" && node.attributes.values.any { "#123456" in it }) return node
            return node.children.filterIsInstance<XmlNode.Element>().firstNotNullOfOrNull(::findPoint)
        }

        val point = findPoint(Xml.parse(svg).root as XmlNode.Element) ?: error("Missing polar point")
        return point.attributes.getValue("r").toDouble()
    }

    val plotSpec = parsePlotSpec("""
            |{
            |  "kind": "plot",
            |  "layers": [
            |    {
            |      "geom": "point",
            |      "mapping": {
            |        "x": [ 1.0, 2.0, 3.0, 4.0, 5.0 ]
            |      }
            |    }
            |  ]
            |}
        """.trimMargin())

    @Test
    fun `buildSvg(ggsize(222, 111))`() {
        val plotSpecWithGgSize = plotSpec.toMutableMap().apply {
            this["ggsize"] = mapOf(
                "width" to 222.0,
                "height" to 111.0
            )
        }

        val svg = MonolithicCommon.buildSvgImageFromRawSpecs(
            plotSpec = plotSpecWithGgSize,
            plotSize = null
        ) { _ -> }

        val root = Xml.parse(svg).root as XmlNode.Element
        assertThat(root.attributes["width"]).isEqualTo("222.0")
        assertThat(root.attributes["height"]).isEqualTo("111.0")
        assertThat(root.attributes).doesNotContainKey("viewBox")
    }

    @Test
    fun `buildSvg(ggsize(222, 111), w=400, h=200)`() {
        val plotSpecWithGgSize = plotSpec.toMutableMap().apply {
            this["ggsize"] = mapOf(
                "width" to 222.0,
                "height" to 111.0
            )
        }

        val svg = MonolithicCommon.buildSvgImageFromRawSpecs(
            plotSpec = plotSpecWithGgSize,
            plotSize = DoubleVector(400, 200)
        ) { _ -> }

        val root = Xml.parse(svg).root as XmlNode.Element
        assertThat(root.attributes["width"]).isEqualTo("400.0")
        assertThat(root.attributes["height"]).isEqualTo("200.0")
        assertThat(root.attributes).doesNotContainKey("viewBox")
    }

    @Test
    fun `buildSvg()`() {
        val svg = MonolithicCommon.buildSvgImageFromRawSpecs(
            plotSpec = plotSpec,
            plotSize = null
        ) { _ -> }

        val root = Xml.parse(svg).root as XmlNode.Element
        assertThat(root.attributes["width"]).isEqualTo("600.0")
        assertThat(root.attributes["height"]).isEqualTo("400.0")
        assertThat(root.attributes).doesNotContainKey("viewBox")
    }

    @Test
    fun `buildSvg(w=500, h=300) in jvm default unit is px`() {
        val svg = MonolithicCommon.buildSvgImageFromRawSpecs(
            plotSpec = plotSpec,
            plotSize = DoubleVector(500, 300)
        ) { _ -> }

        val root = Xml.parse(svg).root as XmlNode.Element
        assertThat(root.attributes["width"]).isEqualTo("500.0")
        assertThat(root.attributes["height"]).isEqualTo("300.0")
        assertThat(root.attributes).doesNotContainKey("viewBox")
    }

    @Test
    fun `buildSvg(w=8, h=6, unit='in')`() {
        val svg = MonolithicCommon.buildSvgImageFromRawSpecs(
            plotSpec = plotSpec,
            plotSize = DoubleVector(8, 6),
            sizeUnit = SizeUnit.IN
        ) { _ -> }

        val root = Xml.parse(svg).root as XmlNode.Element
        assertThat(root.attributes["width"]).isEqualTo("8.0in")
        assertThat(root.attributes["height"]).isEqualTo("6.0in")
        assertThat(root.attributes["viewBox"]).isEqualTo("0 0 768.0 576.0")
    }

    @Test
    fun `buildSvg(w=8, h=6, unit=null) with explicit null unit should return inches`() {
        val svg = MonolithicCommon.buildSvgImageFromRawSpecs(
            plotSpec = plotSpec,
            plotSize = DoubleVector(8, 6),
            sizeUnit = null
        ) { _ -> }

        val root = Xml.parse(svg).root as XmlNode.Element
        assertThat(root.attributes["width"]).isEqualTo("8.0in")
        assertThat(root.attributes["height"]).isEqualTo("6.0in")
        assertThat(root.attributes["viewBox"]).isEqualTo("0 0 768.0 576.0")
    }
}
