/*
 * Copyright (c) 2026. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.spec.config

import org.jetbrains.letsPlot.commons.intern.datetime.TimeZone
import org.jetbrains.letsPlot.commons.values.Color
import org.jetbrains.letsPlot.core.commons.data.DataType
import org.jetbrains.letsPlot.core.commons.data.SeriesUtil
import org.jetbrains.letsPlot.core.plot.base.*
import org.jetbrains.letsPlot.core.plot.base.data.DataFrameUtil
import org.jetbrains.letsPlot.core.plot.base.stat.Stats
import org.jetbrains.letsPlot.core.plot.base.tooltip.conf.TooltipBehavior
import org.jetbrains.letsPlot.core.plot.base.util.YOrientationBaseUtil
import org.jetbrains.letsPlot.core.plot.base.util.afterOrientation
import org.jetbrains.letsPlot.core.plot.builder.MarginSide
import org.jetbrains.letsPlot.core.plot.builder.VarBinding
import org.jetbrains.letsPlot.core.plot.builder.annotation.AnnotationSpecification
import org.jetbrains.letsPlot.core.plot.builder.assemble.CustomLegendOptions
import org.jetbrains.letsPlot.core.plot.builder.assemble.PosProvider
import org.jetbrains.letsPlot.core.plot.builder.data.OrderOptionUtil.OrderOption
import org.jetbrains.letsPlot.core.plot.builder.data.OrderOptionUtil.OrderOption.Companion.mergeWith
import org.jetbrains.letsPlot.core.plot.builder.sampling.Sampling
import org.jetbrains.letsPlot.core.spec.GeomProto
import org.jetbrains.letsPlot.core.spec.Option
import org.jetbrains.letsPlot.core.spec.Option.Layer
import org.jetbrains.letsPlot.core.spec.Option.Layer.ANNOTATIONS
import org.jetbrains.letsPlot.core.spec.Option.Layer.DEFAULT_LEGEND_GROUP_NAME
import org.jetbrains.letsPlot.core.spec.Option.Layer.GEOM
import org.jetbrains.letsPlot.core.spec.Option.Layer.INHERIT_AES
import org.jetbrains.letsPlot.core.spec.Option.Layer.MANUAL_KEY
import org.jetbrains.letsPlot.core.spec.Option.Layer.MAP_JOIN
import org.jetbrains.letsPlot.core.spec.Option.Layer.MARGINAL
import org.jetbrains.letsPlot.core.spec.Option.Layer.Marginal
import org.jetbrains.letsPlot.core.spec.Option.Layer.NONE
import org.jetbrains.letsPlot.core.spec.Option.Layer.ORIENTATION
import org.jetbrains.letsPlot.core.spec.Option.Layer.POS
import org.jetbrains.letsPlot.core.spec.Option.Layer.SHOW_LEGEND
import org.jetbrains.letsPlot.core.spec.Option.Layer.STAT
import org.jetbrains.letsPlot.core.spec.Option.Layer.TOOLTIPS
import org.jetbrains.letsPlot.core.spec.Option.LinesSpec.KIND
import org.jetbrains.letsPlot.core.spec.Option.LinesSpec.Kind.SMOOTH_STAT_SUMMARY_ANNOTATION
import org.jetbrains.letsPlot.core.spec.Option.Mapping
import org.jetbrains.letsPlot.core.spec.Option.Mapping.toOption
import org.jetbrains.letsPlot.core.spec.Option.Meta.DATA_META
import org.jetbrains.letsPlot.core.spec.Option.PlotBase.DATA
import org.jetbrains.letsPlot.core.spec.Option.PlotBase.MAPPING
import org.jetbrains.letsPlot.core.spec.PosProto
import org.jetbrains.letsPlot.core.spec.StatProto
import org.jetbrains.letsPlot.core.spec.config.DataConfigUtil.combinedDiscreteMapping
import org.jetbrains.letsPlot.core.spec.config.DataConfigUtil.layerMappingsAndCombinedData
import org.jetbrains.letsPlot.core.spec.conversion.AesOptionConversion

class LayerConfig constructor(
    layerOptions: Map<String, Any>,
    plotData: DataFrame,
    plotMappings: Map<String, String>,
    plotExplicitGroupingVars: List<String>?,
    plotDataMeta: Map<*, *>,
    plotOrderOptions: List<OrderOption>,
    val geomProto: GeomProto,
    val aopConversion: AesOptionConversion,
    private val clientSide: Boolean,
    val tz: TimeZone?,
) : OptionsAccessor(
    layerOptions,
    initLayerDefaultOptions(layerOptions, geomProto)
) {

    val geoMappings: Map<Aes<*>, DataFrame.Variable>
    val dtypeByVarName: Map<String, DataType>
    val statKind: StatKind = StatKind.safeValueOf(getStringSafe(STAT))
    val stat: Stat = StatProto.createStat(statKind, options = this)
    val labelFormat: String? = getString(Option.Geom.Text.LABEL_FORMAT)

    val posProvider: PosProvider =
        PosProto.createPosProvider(
            LayerConfigUtil.positionAdjustmentOptions(layerOptions = this, geomProto)
        )

    val isLiveMap: Boolean = geomProto.geomKind == GeomKind.LIVE_MAP

    private val explicitConstantAes = Mapping.REAL_AES_OPTION_NAMES
        .filter(::hasOwn)
        .map(Mapping::toAes)

    // Color aesthetics
    val colorByAes: Aes<Color> = getPaintAes(Aes.COLOR, explicitConstantAes)
    val fillByAes: Aes<Color> = getPaintAes(Aes.FILL, explicitConstantAes)
    val renderedAes: List<Aes<*>> = GeomMeta.renders(geomProto.geomKind, colorByAes, fillByAes)
    val isLegendDisabled: Boolean
        get() = when (has(SHOW_LEGEND)) {
            true -> !getBoolean(SHOW_LEGEND, true)
            else -> false
        }
    val customLegendOptions: CustomLegendOptions?
        get() {
            val option = get(MANUAL_KEY) ?: return null

            val legendOptions = when (option) {
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    option as Map<String, Any>
                }

                is String -> mapOf(Layer.LayerKey.LABEL to option)
                else -> throw IllegalArgumentException("$MANUAL_KEY expected a string or option map, but was '$option'")
            }.let(::OptionsAccessor)

            val label = legendOptions.getString(Layer.LayerKey.LABEL) ?: return null
            val aesValues = LayerConfigUtil.initConstants(
                legendOptions,
                consumedAesSet = Aes.values().toSet(),
                aopConversion
            )
            val groupName = legendOptions.getString(Layer.LayerKey.GROUP).let { name ->
                if (name == null || name == DEFAULT_LEGEND_GROUP_NAME) "" else name
            }
            return CustomLegendOptions(
                label = label,
                group = groupName,
                index = legendOptions.getInteger(Layer.LayerKey.INDEX),
                aesValues = aesValues
            )
        }

    private val _samplings: List<Sampling> = when (clientSide) {
        true -> emptyList()
        else -> initSampling(this, geomProto.geomKind, geomProto.preferredSampling())
    }

    val samplings: List<Sampling>
        get() {
            check(!clientSide)
            return _samplings
        }

    val isYOrientation: Boolean

    // Marginal layers
    val isMarginal: Boolean = getBoolean(MARGINAL, false)
    val marginalSide: MarginSide = if (isMarginal) {
        when (val side = getStringSafe(Marginal.SIDE).lowercase()) {
            Marginal.SIDE_LEFT -> MarginSide.LEFT
            Marginal.SIDE_RIGHT -> MarginSide.RIGHT
            Marginal.SIDE_TOP -> MarginSide.TOP
            Marginal.SIDE_BOTTOM -> MarginSide.BOTTOM
            else -> throw IllegalArgumentException("${Marginal.SIDE} expected l|r|t|b but was '$side'")
        }
    } else {
        MarginSide.LEFT
    }
    val marginalSize: Double = getDoubleDef(Marginal.SIZE, Marginal.SIZE_DEFAULT)


    internal val aggregateOperation: ((List<Double?>) -> Double?) = when (getString(POS)) {
        PosProto.STACK -> SeriesUtil::sum
        else -> { v: List<Double?> -> SeriesUtil.mean(v, defaultValue = null) }
    }

    var orderOptions: List<OrderOption>
        private set

    val explicitGroupingVarNames: List<String>?

    val varBindings: List<VarBinding>
    val constantsMap: Map<Aes<*>, Any>

    val tooltips: TooltipBehavior
    val annotations: AnnotationSpecification

    private val combinedDiscreteMappings: Map<String, String>

    internal var ownData: DataFrame
        private set

    private var combinedDataValid = true
    var combinedData: DataFrame
        private set
        get() {
            check(combinedDataValid)
            return field
        }

    init {
        ownData = ConfigUtil.createDataFrame(get(DATA))

        // Explicit grouping.
        explicitGroupingVarNames = run {
            @Suppress("NAME_SHADOWING")
            val plotExplicitGroupingVars = when (getBoolean(INHERIT_AES, true)) {
                true -> plotExplicitGroupingVars
                else -> null
            }
            val layerGroupingVars = OptionsAccessor
                .over(getMap(MAPPING))
                .getAsStringListQ(Mapping.GROUP)
            when {
                plotExplicitGroupingVars == null -> layerGroupingVars
                layerGroupingVars == null -> plotExplicitGroupingVars
                else -> plotExplicitGroupingVars + layerGroupingVars
            }?.distinct()
        }

        @Suppress("NAME_SHADOWING")
        val plotMappings = when (getBoolean(INHERIT_AES, true)) {
            true -> plotMappings
            else -> emptyMap()
        }
        val layerMappings = getMap(MAPPING)
            .filterNot { (aes, _) -> aes == Mapping.GROUP }
            .mapValues { (_, variable) -> variable as String }

        combinedDiscreteMappings = combinedDiscreteMapping(
            commonMappings = plotMappings,
            ownMappings = layerMappings,
            commonDiscreteAes = DataMetaUtil.getAsDiscreteAesSet(plotDataMeta),
            ownDiscreteAes = DataMetaUtil.getAsDiscreteAesSet(getMap(DATA_META))
        )

        isYOrientation = initYOrientation(plotData, plotMappings, layerMappings, combinedDiscreteMappings)

        val consumedAesSet: Set<Aes<*>> = renderedAes.toSet().let {
            when (clientSide) {
                true -> it
                false -> it + stat.consumes()
            }
        }.afterOrientation(isYOrientation)

        // Combine plot and layer mappings.
        // Only keep those mappings which can be consumed by this layer.
        val consumedAesMappings = (plotMappings + layerMappings).filterKeys { aesName ->
            when (aesName) {
                Mapping.GROUP -> throw IllegalStateException("'${Mapping.GROUP}' is not an aesthetic")
                else -> {
                    val aes = Mapping.toAes(aesName)
                    consumedAesSet.contains(aes)
                }
            }
        }

        val (aesMappings, geoMappings, rawCombinedData) = layerMappingsAndCombinedData(
            layerOptions = layerOptions,
            geomKind = geomProto.geomKind,
            stat = stat,
            sharedData = plotData,
            layerData = ownData,
            combinedDiscreteMappings = combinedDiscreteMappings,
            consumedAesMappings = consumedAesMappings,
            explicitConstantAes = explicitConstantAes,
            isYOrientation = isYOrientation,
            clientSide = clientSide
        )

        this.geoMappings = geoMappings
        val baseDTypes = DataMetaUtil.getDTypesByVarName(plotDataMeta) +
                DataMetaUtil.getDTypesByVarName(getMap(DATA_META))

        val discreteVarsDTypes = if (clientSide) {
            combinedDiscreteMappings
                .entries.associate { (aes, varName) ->
                    DataMetaUtil.asDiscreteName(aes, varName) to baseDTypes.getOrElse(varName) { DataType.UNKNOWN }
                }
        } else {
            emptyMap()
        }

        dtypeByVarName = baseDTypes + discreteVarsDTypes


        // init AES constants excluding mapped AES
        constantsMap = LayerConfigUtil.initConstants(
            layerOptions = this,
            consumedAesSet = consumedAesSet - aesMappings.keys,
            aopConversion = aopConversion
        )

        // An explicit ..y.. selects the summary output. The stat still needs the inherited input.
        val summaryAes = Aes.Y.afterOrientation(isYOrientation)
        val inputMappings = if (!clientSide && statKind == StatKind.SUMMARY &&
            aesMappings[summaryAes] == Stats.Y && layerMappings[summaryAes.name] == Stats.Y.name
        ) {
            val inherited = plotMappings[summaryAes.name]
            val input = rawCombinedData.variables().firstOrNull { it.isOrigin && it.name == inherited }
            if (input != null) aesMappings + (summaryAes to input) else aesMappings
        } else {
            aesMappings
        }

        varBindings = LayerConfigUtil.createBindings(
            rawCombinedData,
            inputMappings,
            consumedAesSet,
            clientSide
        )

        // tooltip list
        tooltips = initTooltipsSpec(
            tooltipOptions = get(TOOLTIPS) ?: emptyMap<String, Any>(),
            varBindings = varBindings.filter { it.aes in renderedAes }, // use rendered only (without stat.consumes())
            constantsMap,
            explicitGroupingVarNames,
            geomKind = geomProto.geomKind,
            statKind = statKind,
        )

        annotations = if (has(ANNOTATIONS)) {
            initAnnotationSpec(
                annotationOptions = getSafe(ANNOTATIONS),
                varBindings = varBindings.filter { it.aes in renderedAes }, // use rendered only (without stat.consumes())
                constantsMap, explicitGroupingVarNames
            )
        } else {
            AnnotationSpecification.NONE
        }

        orderOptions = initOrderOptions(plotOrderOptions, layerOptions, varBindings, consumedAesMappings, clientSide)

        // Apply data meta
        combinedData = DataConfigUtil.combinedDataWithDataMeta(
            rawCombinedData = rawCombinedData,
            varBindings = varBindings,
            plotDataMeta = plotDataMeta,
            ownDataMeta = getMap(DATA_META),
            asDiscreteAesSet = combinedDiscreteMappings.keys,
            orderOptions = orderOptions,
            aggregateOperation = aggregateOperation,
            clientSide = clientSide
        )
    }

    private fun initYOrientation(
        plotData: DataFrame,
        plotMappings: Map<String, String>,
        layerMappings: Map<String, String>,
        combinedDiscreteMappings: Map<String, String>
    ): Boolean {
        if (hasOwn(ORIENTATION)) {
            getString(ORIENTATION)?.lowercase()?.let {
                // Return explicitly defined orientation
                return when (it) {
                    "y" -> true
                    "x" -> false
                    else -> throw IllegalArgumentException("$ORIENTATION expected x|y but was $it")
                }
            }
        }

        // Auto-detection of orientation

        if (clientSide) {
            // On client-side orientation should be detected as "X"
            return false
        }

        fun isAesDiscrete(aes: Aes<*>): Boolean {
            return DataConfigUtil.isAesDiscrete(
                aes,
                plotData,
                ownData,
                plotMappings,
                layerMappings,
                combinedDiscreteMappings
            )
        }

        fun isYOrientedByAes(verticalAesthetics: Set<Aes<*>>): Boolean {
            val combinedMappings = plotMappings + layerMappings
            val hasVerticalAesthetics =
                verticalAesthetics.any { aes -> toOption(aes) in combinedMappings || aes in explicitConstantAes }
            if (hasVerticalAesthetics) {
                return false
            }
            val horizontalAesthetics = verticalAesthetics.map { YOrientationBaseUtil.flipAes(it) }
            val hasHorizontalAesthetics =
                horizontalAesthetics.any { aes -> toOption(aes) in combinedMappings || aes in explicitConstantAes }
            if (hasHorizontalAesthetics) {
                return true
            }
            return false
        }

        val isYOriented = when {
            statKind in listOf(
                StatKind.COUNT,
                StatKind.SUMMARY,
                StatKind.BOXPLOT,
                StatKind.BOXPLOT_OUTLIER,
                StatKind.YDOTPLOT,
                StatKind.YDENSITY
            ) -> {
                !isAesDiscrete(Aes.X) && isAesDiscrete(Aes.Y)
            }

            geomProto.geomKind in listOf(
                GeomKind.BAR,
                GeomKind.VIOLIN,
                GeomKind.SINA,
                GeomKind.LOLLIPOP,
                GeomKind.Y_DOT_PLOT
            ) -> {
                !isAesDiscrete(Aes.X) && isAesDiscrete(Aes.Y)
            }

            geomProto.geomKind == GeomKind.BOX_PLOT -> {
                isYOrientedByAes(setOf(Aes.YMIN, Aes.LOWER, Aes.MIDDLE, Aes.UPPER, Aes.YMAX))
            }

            geomProto.geomKind == GeomKind.BRACKET -> {
                isYOrientedByAes(setOf(Aes.XMIN, Aes.XMAX))
            }

            geomProto.geomKind == GeomKind.BRACKET_DODGE -> {
                !isAesDiscrete(Aes.X) && isAesDiscrete(Aes.Y)
            }

            geomProto.geomKind in listOf(
                GeomKind.CROSS_BAR,
                GeomKind.ERROR_BAR,
                GeomKind.LINE_RANGE,
                GeomKind.POINT_RANGE,
                GeomKind.RIBBON
            ) -> {
                isYOrientedByAes(setOf(Aes.YMIN, Aes.YMAX))
            }

            else -> false
        }
        if (isYOriented) {
            setOrientationY()
        }
        return isYOriented
    }

    fun hasVarBinding(varName: String): Boolean {
        for (binding in varBindings) {
            if (binding.variable.name == varName) {
                return true
            }
        }
        return false
    }

    fun replaceOwnData(dataFrame: DataFrame?) {
        check(!clientSide)   // This class is immutable on the client-side
        require(dataFrame != null)
        update(DATA, DataFrameUtil.toMap(dataFrame))
        ownData = dataFrame

        // Invalidate layer' "combined data"
        combinedDataValid = false
    }

    private fun setOrientationY() {
        check(!clientSide)
        update(ORIENTATION, "y")
    }

    fun isExplicitGrouping(varName: String): Boolean {
        return explicitGroupingVarNames != null && varName in explicitGroupingVarNames
    }

    fun getVariableForAes(aes: Aes<*>): DataFrame.Variable? {
        return varBindings.find { it.aes == aes }?.variable
    }

    // Returns the original variable name for meta-variables
    // (e.g., "category" instead of "color.category" for color=as_discrete("category") mapping).
    fun getOriginalVariableName(aes: Aes<*>): String? {
        return combinedDiscreteMappings[aes.name] ?: getVariableForAes(aes)?.name
    }

    fun getMapJoin(): Pair<List<*>, List<*>>? {
        if (!hasOwn(MAP_JOIN)) {
            return null
        }

        val mapJoin = getList(MAP_JOIN)
        require(mapJoin.size == 2) { "map_join require 2 parameters" }

        val (dataVar, mapVar) = mapJoin
        require(dataVar != null)
        require(mapVar != null)
        require(dataVar is List<*>) {
            "Wrong map_join parameter type: should be a list of strings, but was ${dataVar::class.simpleName}"
        }
        require(mapVar is List<*>) {
            "Wrong map_join parameter type: should be a list of string, but was ${mapVar::class.simpleName}"
        }

        return Pair(dataVar, mapVar)
    }

    // Decided that color/fill_by only affects mappings, constants always use original aes color/fill.
    // And the constant cancels mappings => the constant cancels color/fill_by.
    private fun getPaintAes(aes: Aes<Color>, explicitConstantAes: List<Aes<*>>): Aes<Color> {

        return when (aes) {
            in explicitConstantAes -> aes
            else -> {
                val optionName = when (aes) {
                    Aes.COLOR -> Layer.COLOR_BY
                    Aes.FILL -> Layer.FILL_BY
                    else -> aes.name
                }

                val colorBy: Aes<Color>? = getString(optionName)?.let { aesName ->
                    val aesByName = Mapping.toAes(aesName)
                    require(Aes.isColor(aesByName)) { "'$optionName' should be an aesthetic related to color" }
                    @Suppress("UNCHECKED_CAST")
                    aesByName as Aes<Color>
                }

                when (colorBy) {
                    null -> aes
                    in explicitConstantAes -> aes
                    else -> colorBy
                }
            }
        }
    }


    private companion object {

        private fun initLayerDefaultOptions(
            layerOptions: Map<*, *>,
            geomProto: GeomProto
        ): Map<String, Any> {
            require(layerOptions.containsKey(GEOM) || layerOptions.containsKey(STAT)) {
                "Either 'geom' or 'stat' must be specified."
            }

            val defaults = HashMap<String, Any>()
            defaults.putAll(geomProto.defaultOptions())

            var statName: String? = layerOptions[STAT] as String?
            if (statName == null) {
                statName = defaults[STAT] as String
            }

            return defaults + StatProto.defaultOptions(statName, geomProto.geomKind)
        }

        private fun initSampling(opts: OptionsAccessor, geomKind: GeomKind, defaultSampling: Sampling): List<Sampling> {
            return if (opts.has(Layer.SAMPLING)) {
                SamplingConfig.create(opts.getSafe(Layer.SAMPLING), geomKind)
            } else {
                listOf(defaultSampling)
            }
        }

        private fun initTooltipsSpec(
            tooltipOptions: Any,  // An options map or just string "none"
            varBindings: List<VarBinding>,
            constantsMap: Map<Aes<*>, Any>,
            explicitGroupingVarNames: List<String>?,
            geomKind: GeomKind,
            statKind: StatKind,
        ): TooltipBehavior {
            return when (tooltipOptions) {
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    TooltipConfig(
                        geomKind = geomKind,
                        statKind = statKind,
                        opts = tooltipOptions as Map<String, Any>,
                        constantsMap = constantsMap,
                        groupingVarNames = explicitGroupingVarNames,
                        varBindings = varBindings
                    ).createTooltips()
                }

                NONE -> TooltipBehavior.NONE

                else -> error("Incorrect tooltips specification")
            }
        }

        private fun initAnnotationSpec(
            annotationOptions: Any,  // An options map or just string "none"
            varBindings: List<VarBinding>,
            constantsMap: Map<Aes<*>, Any>,
            explicitGroupingVarNames: List<String>?
        ): AnnotationSpecification {
            return when (annotationOptions) {
                is Map<*, *> -> {
                    if (annotationOptions[KIND] == SMOOTH_STAT_SUMMARY_ANNOTATION) {
                        @Suppress("UNCHECKED_CAST")
                        SmoothStatSummaryAnnotationConfig(
                            opts = annotationOptions as Map<String, Any>,
                            varBindings = varBindings,
                            constantsMap = constantsMap,
                            groupingVarNames = explicitGroupingVarNames
                        ).createAnnotations()
                    } else {
                        @Suppress("UNCHECKED_CAST")
                        AnnotationConfig(
                            opts = annotationOptions as Map<String, Any>,
                            varBindings = varBindings,
                            constantsMap = constantsMap,
                            groupingVarNames = explicitGroupingVarNames
                        ).createAnnotations()
                    }
                }

                NONE -> {
                    AnnotationSpecification.NONE
                }

                else -> {
                    error("Incorrect annotation specification")
                }
            }
        }

        private fun initOrderOptions(
            plotOrderOptions: List<OrderOption>,
            layerOptions: Map<String, Any>,
            varBindings: List<VarBinding>,
            combinedMappingOptions: Map<String, String>,
            clientSide: Boolean
        ): List<OrderOption> {
            val mappedVariables = varBindings.map { it.variable.name }

            @Suppress("NAME_SHADOWING")
            val plotOrderOptions = plotOrderOptions.filter { orderOption ->
                orderOption.variableName in mappedVariables
            }

            val ownOrderOptions = DataMetaUtil.getOrderOptions(
                layerOptions,
                combinedMappingOptions,
                clientSide
            )
            val orderOptions = plotOrderOptions + ownOrderOptions

            return orderOptions.let {
                if (clientSide) {
                    it.groupingBy(OrderOption::variableName)
                        .reduce { _, combined, element -> combined.mergeWith(element) }
                        .values.toList()
                } else {
                    // On the server side order options are used just to keep variables after
                    it
                }
            }
        }
    }
}
