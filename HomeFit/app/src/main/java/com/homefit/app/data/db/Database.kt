package com.homefit.app.data.db

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.homefit.app.domain.model.*
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

class Converters {
    @TypeConverter fun fromList(v: List<String>): String = v.joinToString("|")
    @TypeConverter fun toList(v: String): List<String> = v.split("|").filter { it.isNotEmpty() }
    @TypeConverter fun fromDate(v: LocalDate): Long = v.toEpochDay()
    @TypeConverter fun toDate(v: Long): LocalDate = LocalDate.ofEpochDay(v)
    @TypeConverter fun fromTime(v: LocalTime): Int = v.toSecondOfDay()
    @TypeConverter fun toTime(v: Int): LocalTime = LocalTime.ofSecondOfDay(v.toLong())
}

@Dao
interface CatalogDao {
    @Query("SELECT * FROM Equipment") fun equipment(): Flow<List<Equipment>>
    @Query("SELECT * FROM MuscleGroup") fun muscles(): Flow<List<MuscleGroup>>
    @Query("SELECT * FROM Exercise") fun exercises(): Flow<List<Exercise>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun seedEquipment(items: List<Equipment>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun seedMuscles(items: List<MuscleGroup>)
    @Upsert suspend fun saveEquipment(item: Equipment)
    @Upsert suspend fun saveExercises(items: List<Exercise>)
}

@Dao
interface UserDao {
    @Query("SELECT * FROM UserProfile WHERE id = 1") fun profile(): Flow<UserProfile?>
    @Upsert suspend fun saveProfile(profile: UserProfile)
    @Query("SELECT * FROM WeightEntry ORDER BY date DESC") fun weights(): Flow<List<WeightEntry>>
    @Upsert suspend fun saveWeight(entry: WeightEntry)
    @Query("SELECT * FROM Achievement") fun achievements(): Flow<List<Achievement>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun unlock(a: Achievement)
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM WorkoutTemplate WHERE date BETWEEN :from AND :to ORDER BY date, time")
    fun templates(from: LocalDate, to: LocalDate): Flow<List<WorkoutTemplate>>
    @Query("SELECT * FROM ExerciseEntry WHERE templateId = :id ORDER BY position")
    fun entries(id: Long): Flow<List<ExerciseEntry>>
    @Query("DELETE FROM WorkoutTemplate WHERE date BETWEEN :from AND :to AND status = 'PLANNED'")
    suspend fun deletePlanned(from: LocalDate, to: LocalDate)
    @Insert suspend fun insertTemplate(t: WorkoutTemplate): Long
    @Update suspend fun updateTemplate(t: WorkoutTemplate)
    @Insert suspend fun insertEntries(items: List<ExerciseEntry>)
    @Transaction
    suspend fun createPlan(t: WorkoutTemplate, items: List<ExerciseEntry>): Long {
        val id = insertTemplate(t)
        insertEntries(items.map { it.copy(templateId = id) })
        return id
    }
    @Query("SELECT * FROM WorkoutSession ORDER BY startedAt DESC") fun sessions(): Flow<List<WorkoutSession>>
    @Query("SELECT * FROM SetLog WHERE sessionId = :id ORDER BY exercisePosition, setIndex")
    fun sets(id: Long): Flow<List<SetLog>>
    @Query("SELECT * FROM WorkoutSession WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun activeSession(): Flow<WorkoutSession?>
    @Delete suspend fun deleteSession(s: WorkoutSession)
    @Query("SELECT weightKg FROM SetLog WHERE exerciseId = :id AND done = 1 AND weightKg IS NOT NULL ORDER BY id DESC LIMIT 1")
    suspend fun lastWeight(id: String): Double?
    @Query("SELECT l.* FROM SetLog l JOIN WorkoutSession s ON s.id = l.sessionId WHERE l.exerciseId = :id AND s.finishedAt IS NOT NULL ORDER BY s.startedAt DESC, l.setIndex LIMIT 100")
    suspend fun history(id: String): List<SetLog>
    @Query("SELECT * FROM SetLog WHERE done = 1") fun doneSets(): Flow<List<SetLog>>
    @Upsert suspend fun saveSession(s: WorkoutSession): Long
    @Upsert suspend fun saveSet(s: SetLog)
}

@Database(
    entities = [UserProfile::class, Equipment::class, MuscleGroup::class, Exercise::class,
        WorkoutTemplate::class, ExerciseEntry::class, WorkoutSession::class, SetLog::class,
        WeightEntry::class, Achievement::class],
    version = 2,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun catalog(): CatalogDao
    abstract fun user(): UserDao
    abstract fun workouts(): WorkoutDao
}
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE WorkoutSession ADD COLUMN templateId INTEGER")
    }
}
