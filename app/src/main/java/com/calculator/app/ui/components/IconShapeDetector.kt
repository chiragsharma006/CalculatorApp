package com.calculator.app.ui.components

import android.graphics.RectF
import android.graphics.Region
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Inspects the OS launcher's active [AdaptiveIconDrawable.getIconMask] to determine
 * whether the device uses round icons (circle / teardrop) vs square-family icons
 * (square / rounded square / squircle).
 */
object IconShapeDetector {

    /**
     * Returns true when at least 3 of the 4 inset diagonal probe corners at
     * (13%, 87%) lie outside the normalized icon mask (true for circle and teardrop masks,
     * false for squircle, rounded-square, and square masks).
     */
    fun isRoundMaskFromCornerOutsideCount(cornersOutsideCount: Int): Boolean {
        return cornersOutsideCount >= 3
    }

    fun areSystemAppIconsRound(): Boolean {
        return try {
            val drawable = AdaptiveIconDrawable(null, null)
            drawable.setBounds(0, 0, 100, 100)
            val maskPath = drawable.iconMask
            val bounds = RectF()
            @Suppress("DEPRECATION")
            maskPath.computeBounds(bounds, true)
            if (bounds.width() <= 1f || bounds.height() <= 1f) {
                return true
            }

            val clip = Region(
                floor(bounds.left.toDouble()).toInt(),
                floor(bounds.top.toDouble()).toInt(),
                ceil(bounds.right.toDouble()).toInt() + 1,
                ceil(bounds.bottom.toDouble()).toInt() + 1
            )
            val region = Region().apply { setPath(maskPath, clip) }

            val x1 = (bounds.left + bounds.width() * 0.045f).roundToInt()
            val x2 = (bounds.left + bounds.width() * 0.955f).roundToInt()
            val y1 = (bounds.top + bounds.height() * 0.045f).roundToInt()
            val y2 = (bounds.top + bounds.height() * 0.955f).roundToInt()

            val outsideCount = listOf(
                x1 to y1,
                x2 to y1,
                x1 to y2,
                x2 to y2
            ).count { (x, y) -> !region.contains(x, y) }

            isRoundMaskFromCornerOutsideCount(outsideCount)
        } catch (_: Throwable) {
            true
        }
    }
}

@Composable
fun rememberAreAppIconsRound(): Boolean {
    val configuration = LocalConfiguration.current
    return remember(configuration) {
        IconShapeDetector.areSystemAppIconsRound()
    }
}
