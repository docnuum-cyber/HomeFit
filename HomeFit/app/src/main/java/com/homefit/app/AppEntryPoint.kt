package com.homefit.app

import android.content.Context
import com.homefit.app.domain.SettingsRepository
import com.homefit.app.domain.WorkoutRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppEntryPoint {
    fun settings(): SettingsRepository
    fun workouts(): WorkoutRepository
}

fun Context.entryPoint(): AppEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, AppEntryPoint::class.java)
