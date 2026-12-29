package com.homefit.app.di

import android.content.Context
import androidx.room.Room
import com.homefit.app.data.*
import com.homefit.app.data.db.AppDatabase
import com.homefit.app.data.db.MIGRATION_1_2
import com.homefit.app.domain.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "homefit.db")
            .addMigrations(MIGRATION_1_2).build()

    @Provides fun catalogDao(db: AppDatabase) = db.catalog()
    @Provides fun userDao(db: AppDatabase) = db.user()
    @Provides fun workoutDao(db: AppDatabase) = db.workouts()

    @Provides fun catalog(impl: CatalogRepositoryImpl): CatalogRepository = impl
    @Provides fun user(impl: UserRepositoryImpl): UserRepository = impl
    @Provides fun workout(impl: WorkoutRepositoryImpl): WorkoutRepository = impl
}
