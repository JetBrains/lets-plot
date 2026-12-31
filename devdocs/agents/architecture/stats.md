# Stats

Sources:

- `plot-base/src/commonMain/kotlin/org/jetbrains/letsPlot/core/plot/base/stat/`: the stats
- `plot-stem/src/commonMain/kotlin/org/jetbrains/letsPlot/core/spec/StatProto.kt`: creates a stat from the layer options

This page has no confirmed rules yet.

## Related stats

- `summary` and `summarybin` are separate classes: `SummaryStat` and `SummaryBinStat`.
  They read `fun`, `fun_min`, `fun_max` and `quantiles` through the same function,
  `StatProto.getSummaryAggFunctions()`.
  A change in only `configureSummaryStat()` does not change `summarybin`.

## Code for one stat in shared classes

Not decided, to be discussed: may shared classes such as `LayerConfig` and `PlotConfigBackend` contain code
for one particular stat?

Two cases exist. They are facts, not permission to add more:

- `LayerConfig.initYOrientation()` has a list of stats for the automatic orientation.
- `PlotConfigBackend` has a list of smooth stat variables to keep: `SMOOTH_STAT_VARS_TO_KEEP`.

Sources: `config/LayerConfig.kt` and `back/PlotConfigBackend.kt` in
`plot-stem/src/commonMain/kotlin/org/jetbrains/letsPlot/core/spec/`.

## Traps

- `DensityStatUtil.stdDev()` is private and divides by n. The R function `sd()` divides by n - 1.
  Do not copy `stdDev()` when you need the sample standard deviation.
  See issue #1530. Remove this trap when the issue is fixed.
