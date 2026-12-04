package com.gexor.runtime.ui.components

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.splashscreen.SplashScreen
import com.gexor.runtime.ui.theme.GexorMotion
import kotlin.math.roundToInt

/** Fit the lockup below the visible icon ink; skip it if the available space is too small. */
internal fun brandLabelTop(iconTop: Int, iconHeight: Int, gap: Int, labelHeight: Int, layerHeight: Int): Int? {
    if (iconHeight <= 0 || labelHeight <= 0 || layerHeight <= 0) return null
    val top = iconTop + (iconHeight * 78f / 108f).roundToInt() + gap
    return top.takeIf { it >= 0 && it + labelHeight + gap <= layerHeight }
}

internal const val BRAND_EXIT_DURATION_MS = 2000L
internal val brandHoldDurationMs get() = BRAND_EXIT_DURATION_MS - GexorMotion.COMPONENT_MS - GexorMotion.SCREEN_MS

fun SplashScreen.revealWordmark() {
    setOnExitAnimationListener { splash ->
        val layer = splash.view as? ViewGroup
        if (layer == null || !ValueAnimator.areAnimatorsEnabled() || !layer.isAttachedToWindow ||
            layer.width <= 0 || layer.height <= 0) {
            splash.remove()
            return@setOnExitAnimationListener
        }
        val icon = splash.iconView
        val density = layer.resources.displayMetrics.density
        val gap = (8 * density).roundToInt()
        val horizontalPadding = (16 * density).roundToInt()
        val label = LinearLayout(layer.context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(horizontalPadding, 0, horizontalPadding, 0)
            alpha = 0f
            addView(TextView(context).apply {
                text = GEXOR_NAME
                textSize = 22f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                letterSpacing = 0.22f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(245, 245, 245))
            })
            addView(TextView(context).apply {
                text = GEXOR_TAGLINE
                textSize = 12f
                letterSpacing = 0.08f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(189, 189, 189))
            })
        }
        label.measure(
            View.MeasureSpec.makeMeasureSpec(layer.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(layer.height, View.MeasureSpec.AT_MOST)
        )
        val origin = IntArray(2)
        val iconLocation = IntArray(2)
        layer.getLocationInWindow(origin)
        icon.getLocationInWindow(iconLocation)
        val top = brandLabelTop(iconLocation[1] - origin[1], icon.height, gap, label.measuredHeight, layer.height)
        if (top == null) {
            splash.remove()
            return@setOnExitAnimationListener
        }
        // Overlay is independent of the platform's child layout parameters.
        label.layout(0, top, layer.width, top + label.measuredHeight)
        layer.overlay.add(label)
        var removed = false
        fun finish() {
            if (removed) return
            removed = true
            layer.overlay.remove(label)
            splash.remove()
        }
        val animator = AnimatorSet().apply {
            playSequentially(
                ObjectAnimator.ofFloat(label, View.ALPHA, 0f, 1f).apply { duration = GexorMotion.COMPONENT_MS.toLong() },
                ObjectAnimator.ofFloat(layer, View.ALPHA, 1f, 0f).apply { duration = GexorMotion.SCREEN_MS.toLong(); startDelay = brandHoldDurationMs }
            )
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = finish()
                override fun onAnimationCancel(animation: Animator) = finish()
            })
        }
        layer.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                v.removeOnAttachStateChangeListener(this)
                if (!removed) animator.cancel()
            }
        })
        animator.start()
    }
}
