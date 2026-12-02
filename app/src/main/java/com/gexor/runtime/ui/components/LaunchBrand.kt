package com.gexor.runtime.ui.components

import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.splashscreen.SplashScreen

fun SplashScreen.revealWordmark() {
    setOnExitAnimationListener { splash ->
        val layer = splash.view as? FrameLayout
        if (layer == null) {
            splash.remove()
            return@setOnExitAnimationListener
        }
        val icon = splash.iconView
        val label = TextView(layer.context).apply {
            text = "GEXOR"
            textSize = 18f
            letterSpacing = 0.18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            alpha = 0f
        }
        layer.addView(label, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        // The vector's ink ends at 78/108 of its square viewport.
        label.translationY = icon.y + icon.height * 0.75f
        label.animate().alpha(1f).setDuration(190).withEndAction {
            layer.animate().alpha(0f).setDuration(200).withEndAction { splash.remove() }.start()
        }.start()
    }
}
