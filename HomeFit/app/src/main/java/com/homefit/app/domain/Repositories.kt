package com.homefit.app.domain

import com.homefit.app.domain.model.*
import kotlinx.coroutines.flow.Flow

interface CatalogRepository {
    val equipment: Flow<List<Equipment>>
    val muscles: Flow<List<MuscleGroup>>
    val exercises: Flow<List<Exercise>>
    suspend fun saveEquipment(item: Equipment)
}
