package com.homefit.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.homefit.app.MainActivity
import com.homefit.app.R
import com.homefit.app.domain.model.WorkoutStatus
import com.homefit.app.entryPoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first

class HomeFitWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now()
        val all = context.entryPoint().workouts().templates(today.minusDays(60), today.plusDays(14)).first()
        val next = all.firstOrNull { it.date >= today && (it.status == WorkoutStatus.PLANNED || it.status == WorkoutStatus.MOVED) }
        // Серия: выполненные подряд тренировки; сегодняшняя невыполненная её не обрывает
        val streak = all.filter { it.date < today || (it.date == today && it.status == WorkoutStatus.DONE) }
            .reversed().takeWhile { it.status == WorkoutStatus.DONE }.size
        val line = next?.let {
            it.date.format(DateTimeFormatter.ofPattern("EEE, d MMM")) + " · %02d:%02d".format(it.time.hour, it.time.minute)
        } ?: context.getString(R.string.next_none)
        provideContent {
            val color = androidx.glance.unit.ColorProvider(androidx.compose.ui.graphics.Color(0xFF00281A))
            Column(GlanceModifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF34D399)).padding(12.dp)) {
                Text(line, style = TextStyle(color = color))
                Text(context.getString(R.string.streak, streak), style = TextStyle(color = color))
                Spacer(GlanceModifier.height(8.dp))
                Button(context.getString(R.string.start), actionStartActivity<MainActivity>())
            }
        }
    }
}

class HomeFitWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HomeFitWidget()
}
