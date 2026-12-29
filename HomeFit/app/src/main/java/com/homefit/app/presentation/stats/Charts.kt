package com.homefit.app.presentation.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Столбцы или линия. TalkBack читает значения из contentDescription. */
@Composable
fun Chart(points: List<Pair<String, Double>>, line: Boolean = false) {
    if (points.isEmpty()) { Text("—"); return }
    val color = MaterialTheme.colorScheme.primary
    val max = points.maxOf { it.second }
    // Линия веса не начинается с нуля, иначе изменения не видны
    val min = if (line) points.minOf { it.second } - 1 else 0.0
    val span = (max - min).takeIf { it > 0 } ?: 1.0
    Text("%.0f".format(max), style = MaterialTheme.typography.labelSmall)
    Canvas(
        Modifier.fillMaxWidth().height(140.dp).padding(vertical = 4.dp)
            .semantics { contentDescription = points.joinToString { "${it.first}: ${"%.1f".format(it.second)}" } },
    ) {
        val step = size.width / points.size
        val at = points.mapIndexed { i, p ->
            Offset(step * i + step / 2, size.height - ((p.second - min) / span).toFloat() * size.height)
        }
        if (line) {
            at.zipWithNext { a, b -> drawLine(color, a, b, strokeWidth = 3.dp.toPx()) }
            at.forEach { drawCircle(color, 4.dp.toPx(), it) }
        } else at.forEach {
            drawRoundRect(color, Offset(it.x - step * 0.35f, it.y), Size(step * 0.7f, size.height - it.y), CornerRadius(4.dp.toPx()))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(points.first().first, style = MaterialTheme.typography.labelSmall)
        if (points.size > 1) Text(points.last().first, style = MaterialTheme.typography.labelSmall)
    }
}

/** 12 недель: колонка — неделя, строка — день с понедельника. */
@Composable
fun Heatmap(trained: Set<LocalDate>) {
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.surfaceVariant
    val today = LocalDate.now()
    val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(11)
    val count = trained.count { it >= start }
    Canvas(Modifier.size(width = 240.dp, height = 140.dp).semantics { contentDescription = "$count" }) {
        val cell = 20.dp.toPx()
        for (i in 0 until 84) {
            val date = start.plusDays(i.toLong())
            if (date > today) break
            drawRoundRect(if (date in trained) on else off, Offset(i / 7 * cell, i % 7 * cell),
                Size(cell * 0.85f, cell * 0.85f), CornerRadius(3.dp.toPx()))
        }
    }
}
