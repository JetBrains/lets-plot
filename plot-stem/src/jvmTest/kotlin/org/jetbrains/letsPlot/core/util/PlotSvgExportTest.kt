package org.jetbrains.letsPlot.core.util

import demoAndTestShared.parsePlotSpec
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.letsPlot.commons.geometry.DoubleVector
import org.jetbrains.letsPlot.commons.xml.Xml
import org.jetbrains.letsPlot.commons.xml.Xml.XmlNode
import org.jetbrains.letsPlot.core.util.PlotExportCommon.SizeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class PlotSvgExportTest {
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

    @Test
    fun legendLinesUseMappedAlpha() {
        for (geom in listOf("line", "path", "lollipop")) {
            val spec = parsePlotSpec(
                """
                |{
                |  "kind": "plot",
                |  "data": {
                |    "x": [1, 2, 1, 2],
                |    "y": [1, 1, 2, 2],
                |    "series": ["North", "North", "South", "South"]
                |  },
                |  "mapping": {"x": "x", "y": "y", "group": "series", "alpha": "series"},
                |  "scales": [{"aesthetic": "alpha", "values": [0.25, 0.75]}],
                |  "layers": [{"geom": "$geom", "color": "#234b73"}]
                |}
                """.trimMargin()
            )
            val svg = MonolithicCommon.buildSvgImageFromRawSpecs(spec, plotSize = null) { _ -> }
            val root = Xml.parse(svg).root as XmlNode.Element
            val legend = root.elements().last { node ->
                val classes = node.elements().mapNotNull { it.attributes["class"] }.toSet()
                "legend-title" in classes && "legend-item" in classes
            }
            val lineOpacities = legend.elements()
                .filter { it.name == "line" && it.attributes["stroke"] == "rgb(35,75,115)" }
                .map { it.attributes.getValue("stroke-opacity").toDouble() }
                .toList()

            assertEquals(listOf(64 / 255.0, 191 / 255.0), lineOpacities, geom)
        }
    }

    private fun XmlNode.Element.elements(): Sequence<XmlNode.Element> = sequence {
        yield(this@elements)
        for (child in children.filterIsInstance<XmlNode.Element>()) {
            yieldAll(child.elements())
        }
    }
}
