package com.homefit.app.data

import com.homefit.app.data.db.*
import com.homefit.app.domain.*
import com.homefit.app.domain.model.*
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class UserRepositoryImpl @Inject constructor(private val dao: UserDao) : UserRepository {
    override fun profile(): Flow<UserProfile?> = dao.profile()
    override suspend fun saveProfile(profile: UserProfile) = dao.saveProfile(profile)
    override fun weights(): Flow<List<WeightEntry>> = dao.weights()
    override suspend fun saveWeight(entry: WeightEntry) = dao.saveWeight(entry)
    override fun achievements(): Flow<List<Achievement>> = dao.achievements()
    override suspend fun unlock(a: Achievement) = dao.unlock(a)
}

class WorkoutRepositoryImpl @Inject constructor(private val dao: WorkoutDao) : WorkoutRepository {
    override fun templates(from: LocalDate, to: LocalDate): Flow<List<WorkoutTemplate>> = dao.templates(from, to)
    override fun entries(id: Long): Flow<List<ExerciseEntry>> = dao.entries(id)
    override suspend fun deletePlanned(from: LocalDate, to: LocalDate) = dao.deletePlanned(from, to)
    override suspend fun updateTemplate(t: WorkoutTemplate) = dao.updateTemplate(t)
    override suspend fun createPlan(t: WorkoutTemplate, items: List<ExerciseEntry>): Long = dao.createPlan(t, items)
    override fun sessions(): Flow<List<WorkoutSession>> = dao.sessions()
    override fun sets(id: Long): Flow<List<SetLog>> = dao.sets(id)
    override fun activeSession() = dao.activeSession()
    override suspend fun deleteSession(s: WorkoutSession) = dao.deleteSession(s)
    override suspend fun lastWeight(id: String) = dao.lastWeight(id)
    override suspend fun history(id: String) = dao.history(id)
    override fun doneSets() = dao.doneSets()
    override suspend fun saveSession(s: WorkoutSession): Long = dao.saveSession(s)
    override suspend fun saveSet(s: SetLog) = dao.saveSet(s)
}
