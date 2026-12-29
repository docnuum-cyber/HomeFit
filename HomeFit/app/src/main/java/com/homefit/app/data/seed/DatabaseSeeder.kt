package com.homefit.app.data.seed

import android.content.Context
import com.homefit.app.data.db.CatalogDao
import com.homefit.app.domain.model.Exercise
import com.homefit.app.domain.model.ExerciseType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** Идемпотентная загрузка: новые партии из assets/exercises подхватываются при запуске. */
class DatabaseSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: CatalogDao,
) {
    suspend fun seed() = withContext(Dispatchers.IO) {
        dao.seedEquipment(seedEquipment)
        dao.seedMuscles(seedMuscles)
        context.assets.list("exercises").orEmpty().forEach { file ->
            val json = JSONArray(context.assets.open("exercises/$file").bufferedReader().use { it.readText() })
            dao.saveExercises(List(json.length()) { i ->
                val o = json.getJSONObject(i)
                fun list(key: String) = o.getJSONArray(key).let { a -> List(a.length()) { a.getString(it) } }
                Exercise(
                    o.getString("id"), o.getString("nameRu"), o.getString("nameEn"),
                    o.getString("descriptionRu"), o.getString("descriptionEn"),
                    list("primary"), list("secondary"), list("equipment"),
                    o.getInt("difficulty"), ExerciseType.valueOf(o.getString("type")),
                    "FitnessCenter", o.getBoolean("bodyweight"), list("tags"),
                )
            })
        }
    }
}
