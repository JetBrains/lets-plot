/*
 * Copyright (c) 2023. JetBrains s.r.o.
 * Use of this source code is governed by the MIT license that can be found in the LICENSE file.
 */

package org.jetbrains.letsPlot.core.plot.base.geom

class Bin2dGeom : TileGeom() {
    init {
        // The stat supplies the actual bin sizes even when there is only one center.
        widthUnit = DimensionUnit.IDENTITY
        heightUnit = DimensionUnit.IDENTITY
    }

    companion object {
        const val HANDLES_GROUPS = false
    }
}