package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * A clock, the Swift's `clock` symbol: Material's core icons have none (its `Schedule` is in the extended set, which
 * is a large dependency for one picture). A ring with two hands, in Material's 24 by 24 grid.
 */
val ClockIcon: ImageVector by lazy {
    materialIcon(name = "Clock") {
        materialPath {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
            reflectiveCurveToRelative(10f, -4.48f, 10f, -10f)
            reflectiveCurveTo(17.52f, 2f, 12f, 2f)
            close()
            moveTo(12f, 20f)
            curveToRelative(-4.41f, 0f, -8f, -3.59f, -8f, -8f)
            reflectiveCurveToRelative(3.59f, -8f, 8f, -8f)
            reflectiveCurveToRelative(8f, 3.59f, 8f, 8f)
            reflectiveCurveToRelative(-3.59f, 8f, -8f, 8f)
            close()
            moveTo(11f, 7f)
            horizontalLineToRelative(1.5f)
            verticalLineToRelative(5.2f)
            lineToRelative(4.5f, 2.7f)
            lineToRelative(-0.75f, 1.23f)
            lineTo(11f, 13f)
            close()
        }
    }
}
