package com.homefit.app.domain

import com.homefit.app.domain.model.*
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.roundToInt

enum class SplitChoice { AUTO, FULL, UPPER_LOWER, PPL, CIRCUIT }

private val timedIds = setOf("plank", "side_plank", "wall_sit", "dead_hang", "support_hold",
    "hollow_hold", "db_farmer_walk", "neck_iso_front", "neck_iso_side", "tongue_press")

val Exercise.isTimed: Boolean
    get() = id in timedIds || type in setOf(ExerciseType.CARDIO, ExerciseType.STRETCH, ExerciseType.MOBILITY)

/** Подходит ли упражнение под инвентарь, уровень и ограничения пользователя. */
fun Exercise.suits(profile: UserProfile, owned: Set<String>): Boolean {
    val maxLevel = when (profile.level) { Level.BEGINNER_ZERO -> 1; Level.BEGINNER -> 2; else -> 3 }
    val gentle = profile.level == Level.BEGINNER_ZERO ||
        profile.restrictions.any { it == "knee_safe" || it == "heart_safe" }
    return requiredEquipment.all { it == "none" || it in owned } && difficulty <= maxLevel &&
        tags.containsAll(profile.restrictions) && !(gentle && "explosive" in tags)
}

data class Workout(val template: WorkoutTemplate, val entries: List<ExerciseEntry>)

class PlanGenerator @Inject constructor() {
    private val allGroups = listOf("legs", "chest", "back", "glutes", "shoulders", "core", "arms", "calves")
    private val lower = setOf("legs", "glutes", "calves")

    fun generate(
        profile: UserProfile, prefs: PlanPrefs, exercises: List<Exercise>, muscles: List<MuscleGroup>,
        owned: Set<String>, dates: List<LocalDate>, recent: List<Set<String>>, split: SplitChoice,
    ): List<Workout> {
        val parents = muscles.associate { it.id to it.parentId }
        // Поднимаемся по иерархии до группы, которую пользователь выбирает на экране
        fun group(id: String): String {
            var g = id
            while (parents[g] != null && parents[g] !in setOf("lower", "upper")) g = parents.getValue(g)!!
            return g
        }
        val maxLevel = when (profile.level) { Level.BEGINNER_ZERO -> 1; Level.BEGINNER -> 2; else -> 3 }
        val safe = exercises.filter { it.suits(profile, owned) }
        val goal = profile.goal
        val types = when (goal) {
            Goal.FLEXIBILITY -> setOf(ExerciseType.STRETCH, ExerciseType.MOBILITY)
            Goal.FAT_LOSS, Goal.ENDURANCE -> setOf(ExerciseType.STRENGTH, ExerciseType.ISOLATION, ExerciseType.CARDIO)
            Goal.BACK_HEALTH -> setOf(ExerciseType.STRENGTH, ExerciseType.ISOLATION, ExerciseType.MOBILITY)
            else -> setOf(ExerciseType.STRENGTH, ExerciseType.ISOLATION)
        }
        val targets = when {
            prefs.muscles.isNotEmpty() -> prefs.muscles.toList()
            goal == Goal.BACK_HEALTH -> listOf("back", "core")
            else -> allGroups
        }
        val novice = maxLevel == 1
        val (sets, reps, rest) = when (goal) {
            Goal.FAT_LOSS -> Triple(3, 15, 45)
            Goal.MUSCLE_GAIN -> Triple(if (novice) 3 else 4, 10, 90)
            Goal.STRENGTH -> Triple(if (novice) 3 else 4, 5, 150)
            Goal.ENDURANCE -> Triple(if (novice) 2 else 3, 18, 40)
            Goal.TONING -> Triple(3, 12, 60)
            Goal.FLEXIBILITY -> Triple(2, 0, 15)
            Goal.BACK_HEALTH -> Triple(2, 12, 60)
        }

        fun entry(e: Exercise, s: Int, r: Int, restSec: Int, note: String = ""): ExerciseEntry {
            val byTime = e.isTimed
            return ExerciseEntry(templateId = 0, exerciseId = e.id, position = 0, sets = s,
                reps = if (byTime) null else r, durationSec = if (byTime) 40 else null, restSec = restSec, note = note)
        }
        fun seconds(list: List<ExerciseEntry>) = list.sumOf { it.sets * ((it.durationSec ?: (it.reps!! * 4)) + it.restSec) }

        val history = recent.toMutableList()
        return dates.mapIndexedNotNull { day, date ->
            val type = when (split) {
                SplitChoice.FULL -> SplitType.FULL_BODY
                SplitChoice.CIRCUIT -> SplitType.CIRCUIT
                SplitChoice.UPPER_LOWER -> if (day % 2 == 0) SplitType.UPPER else SplitType.LOWER
                SplitChoice.PPL -> listOf(SplitType.PUSH, SplitType.PULL, SplitType.LEGS)[day % 3]
                SplitChoice.AUTO -> when {
                    goal == Goal.FAT_LOSS -> SplitType.CIRCUIT
                    prefs.muscles.isNotEmpty() -> SplitType.CUSTOM
                    prefs.days.size >= 4 -> if (day % 2 == 0) SplitType.UPPER else SplitType.LOWER
                    else -> SplitType.FULL_BODY
                }
            }
            val wanted = when (type) {
                SplitType.UPPER -> targets.filter { it !in lower }
                SplitType.LOWER, SplitType.LEGS -> targets.filter { it in lower || it == "core" }
                SplitType.PUSH -> targets.filter { it in setOf("chest", "shoulders", "arms") }
                SplitType.PULL -> targets.filter { it in setOf("back", "arms", "core") }
                else -> targets
            }.ifEmpty { targets }
            // Для жима и тяги руки делятся на трицепс и бицепс
            fun fits(e: Exercise) = !(type == SplitType.PUSH && "biceps" in e.primaryMuscles) &&
                !(type == SplitType.PULL && "triceps" in e.primaryMuscles)
            val used = history.takeLast(2).flatten().toSet()
            val main = mutableListOf<Exercise>()
            var i = day
            while (main.size < prefs.exerciseCount && i < day + wanted.size * prefs.exerciseCount) {
                val g = wanted[i++ % wanted.size]
                safe.filter { e -> e.type in types && e !in main && fits(e) && e.primaryMuscles.any { group(it) == g } }
                    .shuffled().minByOrNull { (if (it.id in used) 2 else 0) + (if ("compound" in it.tags) 0 else 1) }
                    ?.let(main::add)
            }
            if (main.isEmpty()) return@mapIndexedNotNull null

            val easy = safe.filter { it.requiredEquipment == listOf("none") }
            val march = easy.filter { it.id == "march" }.map { entry(it, 1, 0, 0, "warmup").copy(durationSec = 120) }
            val joints = easy.filter { it.type == ExerciseType.MOBILITY }.shuffled().take(3)
                .map { entry(it, 1, 0, 20, "warmup") }
            val activation = easy.filter { e -> e.difficulty == 1 && e.type == ExerciseType.STRENGTH && e.primaryMuscles.any { group(it) in wanted } }
                .shuffled().take(1).map { entry(it, 1, 10, 30, "warmup") }
            val cooldown = easy.filter { it.type == ExerciseType.STRETCH }.shuffled()
                .sortedByDescending { e -> e.primaryMuscles.any { group(it) in wanted } }
                .take(4).map { entry(it, 1, 0, 20, "cooldown") }
            val warmup = march + joints + activation

            var work = main.sortedBy { if ("compound" in it.tags) 0 else 1 }.map { entry(it, sets, reps, rest) }
            // Ручная длительность: сначала убираем подходы (до двух), потом упражнения (до трёх)
            val limit = prefs.durationMin * 60 - seconds(warmup + cooldown)
            while (prefs.durationMin > 0 && seconds(work) > limit) {
                val n = work.indexOfLast { it.sets > 2 }
                work = when {
                    n >= 0 -> work.mapIndexed { k, e -> if (k == n) e.copy(sets = e.sets - 1) else e }
                    work.size > 3 -> work.dropLast(1)
                    else -> break
                }
            }
            history += main.map { it.id }.toSet()
            val all = (warmup + work + cooldown).mapIndexed { k, e -> e.copy(position = k) }
            Workout(
                WorkoutTemplate(date = date, time = LocalTime.of(prefs.minute / 60, prefs.minute % 60),
                    durationMin = (seconds(all) / 60.0).roundToInt(), goal = goal, targetMuscles = wanted, splitType = type),
                all,
            )
        }
    }
}
