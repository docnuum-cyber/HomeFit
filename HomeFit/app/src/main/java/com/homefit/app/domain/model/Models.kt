package com.homefit.app.domain.model

import androidx.room.*
import java.time.LocalDate
import java.time.LocalTime

// Модели одновременно служат таблицами Room, чтобы не дублировать классы и мапперы
enum class Gender { MALE, FEMALE, OTHER }
enum class Level { BEGINNER_ZERO, BEGINNER, INTERMEDIATE, ADVANCED }
enum class Goal { FAT_LOSS, MUSCLE_GAIN, STRENGTH, ENDURANCE, TONING, FLEXIBILITY, BACK_HEALTH }
enum class Restriction(val safeTag: String) {
    KNEES("knee_safe"), BACK("back_safe"), SHOULDERS("shoulder_safe"), HEART("heart_safe")
}
enum class EquipmentCategory { FREE_WEIGHT, MACHINE, BODYWEIGHT, CARDIO, ACCESSORY }
enum class ExerciseType { STRENGTH, ISOLATION, CARDIO, MOBILITY, STRETCH }
enum class SplitType { FULL_BODY, UPPER, LOWER, PUSH, PULL, LEGS, CIRCUIT, CUSTOM }
enum class WorkoutStatus { PLANNED, DONE, SKIPPED, MOVED }

@Entity
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val age: Int, val weightKg: Double, val heightCm: Double,
    val gender: Gender, val level: Level, val goal: Goal,
    val targetWeightKg: Double? = null,
    val restrictions: List<String> = emptyList(),
) {
    val bmi: Double get() = if (heightCm > 0) weightKg / (heightCm / 100 * heightCm / 100) else 0.0
}

@Entity
data class Equipment(
    @PrimaryKey val id: String, val nameRu: String, val nameEn: String,
    val icon: String, val category: EquipmentCategory,
    val hasWeight: Boolean = false, val weightKg: Double? = null,
    val isCustom: Boolean = false, val isOwned: Boolean = false,
)

@Entity
data class MuscleGroup(@PrimaryKey val id: String, val nameRu: String, val nameEn: String, val parentId: String?)

@Entity
data class Exercise(
    @PrimaryKey val id: String,
    val nameRu: String, val nameEn: String,
    val descriptionRu: String, val descriptionEn: String,
    val primaryMuscles: List<String>, val secondaryMuscles: List<String>,
    val requiredEquipment: List<String>,
    val difficulty: Int, val type: ExerciseType, val imageIcon: String,
    val isBodyweight: Boolean, val tags: List<String>,
)

@Entity(indices = [Index("date")])
data class WorkoutTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate, val time: LocalTime, val durationMin: Int,
    val goal: Goal, val targetMuscles: List<String>,
    val splitType: SplitType, val status: WorkoutStatus = WorkoutStatus.PLANNED,
)

@Entity(
    foreignKeys = [ForeignKey(entity = WorkoutTemplate::class, parentColumns = ["id"],
        childColumns = ["templateId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("templateId")],
)
data class ExerciseEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long, val exerciseId: String, val position: Int,
    val sets: Int, val reps: Int? = null, val durationSec: Int? = null,
    val restSec: Int, val weightKg: Double? = null, val note: String = "",
)

@Entity(indices = [Index("date")])
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate, val startedAt: Long, val finishedAt: Long? = null, val durationMin: Int = 0,
    val templateId: Long? = null,
)

@Entity(
    foreignKeys = [ForeignKey(entity = WorkoutSession::class, parentColumns = ["id"],
        childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long, val exerciseId: String, val exercisePosition: Int, val setIndex: Int,
    val reps: Int, val weightKg: Double? = null, val done: Boolean = false,
)

@Entity
data class WeightEntry(
    @PrimaryKey val date: LocalDate, val weightKg: Double,
    val bodyFatPercent: Double? = null, val chestCm: Double? = null, val waistCm: Double? = null,
    val hipsCm: Double? = null, val armCm: Double? = null, val thighCm: Double? = null,
    val note: String = "",
)

@Entity
data class Achievement(@PrimaryKey val key: String, val unlockedAt: Long, val seen: Boolean = false)
