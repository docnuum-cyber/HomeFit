package com.homefit.app.notifications

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.homefit.app.MainActivity
import com.homefit.app.R
import com.homefit.app.domain.Progression
import com.homefit.app.entryPoint
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

object Reminder {
    /** Неточный будильник: не требует разрешения на точные, может сработать с задержкой. */
    fun schedule(context: Context, on: Boolean, minute: Int, days: Set<Int>) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(context, 1, Intent(context, ReminderReceiver::class.java).setAction("remind"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarms.cancel(intent)
        if (!on) return
        val now = LocalDateTime.now()
        val next = (0L..7L).map { LocalDate.now().plusDays(it).atTime(LocalTime.of(minute / 60, minute % 60)) }
            .firstOrNull { it.isAfter(now) && it.dayOfWeek.value in days } ?: return
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
            next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.entryPoint()
                val s = app.settings().settings.first()
                if (intent.action == "remind" && s.remindersOn) show(context, stagnating(context))
                Reminder.schedule(context, s.remindersOn, s.reminderMinute, s.plan.days)
            } finally {
                pending.finish()
            }
        }
    }

    // Три недели и более без роста веса и повторов при выполненных подходах
    private suspend fun stagnating(context: Context): Boolean {
        val app = context.entryPoint()
        if (!app.settings().settings.first().progressionOn) return false
        val dates = app.workouts().sessions().first().associate { it.id to it.date }
        val latest = dates.keys.firstOrNull() ?: return false
        return app.workouts().sets(latest).first().map { it.exerciseId }.distinct().any { id ->
            val history = Progression.sessions(app.workouts().history(id))
            val old = history.firstOrNull { dates[it.first().sessionId]?.isBefore(LocalDate.now().minusWeeks(3)) == true }
            val new = history.firstOrNull()
            old != null && new != null && new.all { it.done } &&
                new.maxOf { it.weightKg ?: 0.0 } <= old.maxOf { it.weightKg ?: 0.0 } &&
                new.maxOf { it.reps } <= old.maxOf { it.reps }
        }
    }

    private fun show(context: Context, stagnating: Boolean) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel("reminders", context.getString(R.string.reminders), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val note = NotificationCompat.Builder(context, "reminders")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.remind_title))
            .setContentText(context.getString(if (stagnating) R.string.remind_progress else R.string.remind_text))
            .setContentIntent(open).setAutoCancel(true).build()
        try { manager.notify(1, note) } catch (_: SecurityException) { }
    }
}
