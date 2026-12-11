package com.cleansweep.whatsapp.ui

import android.app.Activity
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Edge-to-edge insets for the plain-View screens.
 *
 * Android 15 enforces edge-to-edge for target 35+, so the guessed 48 dp top
 * padding is not enough: it leaves content under the status bar on one device
 * and adds a gap on another. Apply the real bars once at each root.
 */
object Insets {

    fun edgeToEdge(
        activity: Activity,
        root: View,
        topGapDp: Int = 12,
        bottomGapDp: Int = 16
    ) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val density = root.resources.displayMetrics.density
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                view.paddingLeft,
                bars.top + (topGapDp * density).toInt(),
                view.paddingRight,
                bars.bottom + (bottomGapDp * density).toInt()
            )
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }
}
