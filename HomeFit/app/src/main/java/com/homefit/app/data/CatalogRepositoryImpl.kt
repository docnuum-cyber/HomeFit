package com.homefit.app.data

import com.homefit.app.data.db.CatalogDao
import com.homefit.app.domain.CatalogRepository
import com.homefit.app.domain.model.Equipment
import javax.inject.Inject

class CatalogRepositoryImpl @Inject constructor(private val dao: CatalogDao) : CatalogRepository {
    override val equipment = dao.equipment()
    override val muscles = dao.muscles()
    override val exercises = dao.exercises()
    override suspend fun saveEquipment(item: Equipment) = dao.saveEquipment(item)
}
