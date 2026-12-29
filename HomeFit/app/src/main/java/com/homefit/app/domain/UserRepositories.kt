package com.homefit.app.domain

import com.homefit.app.domain.model.*
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun profile(): Flow<UserProfile?>
    suspend fun saveProfile(profile: UserProfile)
    fun weights(): Flow<List<WeightEntry>>
    suspend fun saveWeight(entry: WeightEntry)
    fun achievements(): Flow<List<Achievement>>
    suspend fun unlock(a: Achievement)
}

interface WorkoutRepository {
    fun templates(from: LocalDate, to: LocalDate): Flow<List<WorkoutTemplate>>
    fun entries(id: Long): Flow<List<ExerciseEntry>>
    suspend fun deletePlanned(from: LocalDate, to: LocalDate)
    suspend fun updateTemplate(t: WorkoutTemplate)
    suspend fun createPlan(t: WorkoutTemplate, items: List<ExerciseEntry>): Long
    fun sessions(): Flow<List<WorkoutSession>>
    fun sets(id: Long): Flow<List<SetLog>>
    fun activeSession(): Flow<WorkoutSession?>
    suspend fun deleteSession(s: WorkoutSession)
    suspend fun lastWeight(id: String): Double?
    suspend fun history(id: String): List<SetLog>
    fun doneSets(): Flow<List<SetLog>>
    suspend fun saveSession(s: WorkoutSession): Long
    suspend fun saveSet(s: SetLog)
}
