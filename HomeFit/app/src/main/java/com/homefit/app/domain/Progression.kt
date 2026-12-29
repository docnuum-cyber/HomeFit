package com.homefit.app.domain

import com.homefit.app.domain.model.SetLog

object Progression {
    /** Прошлые тренировки по упражнению, от новых к старым. */
    fun sessions(rows: List<SetLog>): List<List<SetLog>> =
        rows.groupBy { it.sessionId }.values.filter { sets -> sets.any { it.done } }

    /** Два раза подряд выполнены все подходы с целевыми повторами и тем же весом. */
    fun ready(history: List<List<SetLog>>, planned: Int): Boolean {
        val two = history.take(2)
        return two.size == 2 && two.all { s -> s.all { it.done && it.reps >= planned } } &&
            two.map { s -> s.maxOf { it.weightKg ?: 0.0 } }.distinct().size == 1
    }
}
