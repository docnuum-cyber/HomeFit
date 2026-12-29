package com.homefit.app.presentation.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

// Область: id мышцы, x, y, ширина, высота в сетке 200×200. Слева вид спереди, справа сзади
private val zones = listOf(
    "neck" to intArrayOf(42, 27, 16, 9), "shoulders" to intArrayOf(20, 38, 60, 12),
    "chest" to intArrayOf(33, 51, 34, 24), "core" to intArrayOf(36, 77, 28, 33),
    "arms" to intArrayOf(19, 51, 12, 55), "arms" to intArrayOf(69, 51, 12, 55),
    "legs" to intArrayOf(33, 113, 16, 48), "legs" to intArrayOf(51, 113, 16, 48),
    "back" to intArrayOf(133, 38, 34, 68), "glutes" to intArrayOf(133, 108, 34, 22),
    "legs" to intArrayOf(133, 132, 16, 30), "legs" to intArrayOf(151, 132, 16, 30),
    "calves" to intArrayOf(134, 164, 14, 32), "calves" to intArrayOf(152, 164, 14, 32),
)

/** Декоративная мини-схема; выбор доступен чипами, поэтому TalkBack её пропускает. */
@Composable
fun MuscleMap(selected: Set<String>) {
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxWidth().height(200.dp).padding(vertical = 8.dp)) {
        val s = size.height / 200f
        val left = (size.width - 200 * s) / 2
        for (x in listOf(50f, 150f)) drawCircle(off, 12 * s, Offset(left + x * s, 14 * s))
        zones.forEach { (id, r) ->
            drawRoundRect(
                if (id in selected) on else off,
                Offset(left + r[0] * s, r[1] * s), Size(r[2] * s, r[3] * s), CornerRadius(5 * s),
            )
        }
    }
}
