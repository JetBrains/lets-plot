package org.jetbrains.letsPlot.core.util

import demoAndTestShared.parsePlotSpec
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.letsPlot.commons.xml.Xml
import org.jetbrains.letsPlot.commons.xml.Xml.XmlNode
import kotlin.test.Test

class BlankLineTypeExportTest {
    @Test
    fun blankSegmentKeepsTheArrowheadWithoutAStrokeDashArray() {
        for (lineType in listOf("0", "\"blank\"")) {
            val marks = exportSegment(lineType)
            val segment = marks.single { it.name == "line" }
            val arrow = marks.single { it.name == "path" }

            assertThat(segment.attributes["stroke-opacity"]).isEqualTo("0.0")
            assertThat(segment.attributes).doesNotContainKey("stroke-dasharray")
            assertThat(arrow.attributes["stroke-opacity"]).isEqualTo("1.0")
            assertThat(arrow.attributes["fill"]).isEqualTo("rgb(100,57,115)")
            assertThat(arrow.attributes["fill-opacity"]).isEqualTo("1.0")
        }
    }

    @Test
    fun dashedSegmentKeepsItsStrokeDashArray() {
        val segment = exportSegment("2").single { it.name == "line" }
        assertThat(segment.attributes["stroke-opacity"]).isEqualTo("1.0")
        assertThat(segment.attributes).containsKey("stroke-dasharray")
    }

    private fun exportSegment(lineType: String): List<XmlNode.Element> {
        val spec = parsePlotSpec(
            """
            |{
            |  "kind": "plot",
            |  "layers": [{
            |    "geom": "segment", "linetype": $lineType,
            |    "x": 1, "xend": 2, "y": 1, "yend": 2, "color": "#643973",
            |    "arrow": {"name": "arrow", "type": "closed"}
            |  }]
            |}
            """.trimMargin()
        )
        val svg = MonolithicCommon.buildSvgImageFromRawSpecs(spec, plotSize = null) { _ -> }
        return Xml.parse(svg).root.elements().filter { it.attributes["stroke"] == "rgb(100,57,115)" }.toList()
    }

    private fun XmlNode.elements(): Sequence<XmlNode.Element> = sequence {
        if (this@elements is XmlNode.Element) {
            yield(this@elements)
            for (child in this@elements.children) yieldAll(child.elements())
        }
    }
}
