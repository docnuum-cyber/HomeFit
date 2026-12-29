package com.homefit.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.homefit.app.data.db.AppDatabase
import com.homefit.app.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val VERSION = 1

class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
) {
    // Родительские таблицы идут раньше дочерних
    private val tables = listOf("UserProfile", "Equipment", "MuscleGroup", "Exercise", "WorkoutTemplate",
        "ExerciseEntry", "WorkoutSession", "SetLog", "WeightEntry", "Achievement")

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val data = JSONObject()
        db.runInTransaction {
            tables.forEach { table ->
                val rows = JSONArray()
                db.openHelper.writableDatabase.query("SELECT * FROM $table").use { c ->
                    while (c.moveToNext()) {
                        val row = JSONObject()
                        for (i in 0 until c.columnCount) row.put(c.getColumnName(i), when (c.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                            Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                            else -> c.getString(i)
                        })
                        rows.put(row)
                    }
                }
                data.put(table, rows)
            }
        }
        val s = settings.settings.first()
        val prefs = JSONObject()
            .put("theme", s.themeMode.name).put("imperial", s.imperialUnits)
            .put("reminders", s.remindersOn).put("reminderMinute", s.reminderMinute)
            .put("progression", s.progressionOn).put("noProgression", JSONArray(s.noProgression))
            .put("muscles", JSONArray(s.plan.muscles)).put("days", JSONArray(s.plan.days))
            .put("planMinute", s.plan.minute).put("duration", s.plan.durationMin).put("count", s.plan.exerciseCount)
        val json = JSONObject().put("format", "homefit").put("version", VERSION).put("tables", data).put("settings", prefs)
        context.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(json.toString()) }
    }

    suspend fun import(uri: Uri) = withContext(Dispatchers.IO) {
        val json = JSONObject(context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() })
        require(json.getString("format") == "homefit" && json.getInt("version") == VERSION)
        val data = json.getJSONObject("tables")
        val p = json.getJSONObject("settings")
        fun strings(key: String) = p.getJSONArray(key).let { a -> List(a.length()) { a.getString(it) } }
        // Настройки разбираются до изменения базы, чтобы битый файл ничего не стёр
        val theme = ThemeMode.valueOf(p.getString("theme"))
        val plan = PlanPrefs(strings("muscles").toSet(), strings("days").map(String::toInt).toSet(),
            p.getInt("planMinute"), p.getInt("duration"), p.getInt("count"))
        // Любая ошибка откатывает транзакцию целиком
        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            tables.asReversed().forEach { sql.execSQL("DELETE FROM $it") }
            tables.forEach { table ->
                val rows = data.getJSONArray(table)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val values = ContentValues()
                    row.keys().forEach { key ->
                        require(key.matches(Regex("\\w+")))
                        when (val v = row.get(key)) {
                            JSONObject.NULL -> values.putNull(key)
                            is Int -> values.put(key, v)
                            is Long -> values.put(key, v)
                            is Number -> values.put(key, v.toDouble())
                            else -> values.put(key, v.toString())
                        }
                    }
                    sql.insert(table, SQLiteDatabase.CONFLICT_REPLACE, values)
                }
            }
        }
        settings.setThemeMode(theme)
        settings.setImperialUnits(p.getBoolean("imperial"))
        settings.setReminder(p.getBoolean("reminders"), p.getInt("reminderMinute"))
        settings.setProgression(p.getBoolean("progression"))
        strings("noProgression").forEach { settings.disableProgression(it) }
        settings.savePlan(plan)
    }
}
