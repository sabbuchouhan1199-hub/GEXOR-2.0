package com.gexor.runtime

import android.content.Context

// Platform crash reporting is intentionally not configured yet.
@Suppress("UNUSED_PARAMETER")
object Diagnostics {
    fun initialize(context: Context) = Unit
    internal fun event(code: String) = Unit
}
