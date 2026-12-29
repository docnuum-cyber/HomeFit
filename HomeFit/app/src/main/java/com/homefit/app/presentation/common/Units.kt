package com.homefit.app.presentation.common

import androidx.compose.runtime.compositionLocalOf
import kotlin.math.roundToInt

/** true — фунты. В базе вес всегда хранится в килограммах. */
val LocalImperial = compositionLocalOf { false }

private const val LB = 2.2046226
fun Double.shown(imperial: Boolean) = if (imperial) (this * LB * 10).roundToInt() / 10.0 else this
fun Double.toKg(imperial: Boolean) = if (imperial) this / LB else this
