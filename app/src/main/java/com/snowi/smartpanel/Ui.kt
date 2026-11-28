package com.snowi.smartpanel

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View

object C {
    const val BG = 0xFF07070D.toInt()
    const val CARD = 0xFF12121C.toInt()
    const val GLASS = 0xEE10101A.toInt()
    const val LINE = 0x33FFFFFF
    const val TEXT = 0xFFF2F3FA.toInt()
    const val SUB = 0xFF8D90A8.toInt()
    const val A1 = 0xFF7C5CFF.toInt()
    const val A2 = 0xFF00E5FF.toInt()
}

fun Context.dp(v: Number): Int = (v.toFloat() * resources.displayMetrics.density).toInt()

fun View.rounded(color: Int, radiusDp: Float, strokeColor: Int = 0, strokeDp: Int = 0) {
    background = GradientDrawable().apply {
        setColor(color)
        cornerRadius = context.dp(radiusDp).toFloat()
        if (strokeDp > 0) setStroke(context.dp(strokeDp), strokeColor)
    }
}

fun View.gradient(radiusDp: Float, vertical: Boolean = false) {
    background = GradientDrawable(
        if (vertical) GradientDrawable.Orientation.TOP_BOTTOM else GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(C.A1, C.A2)
    ).apply { cornerRadius = context.dp(radiusDp).toFloat() }
}

fun View.dp(v: Number): Int = context.dp(v)
