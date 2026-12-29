package com.homefit.app.di

import com.homefit.app.data.SettingsRepositoryImpl
import com.homefit.app.domain.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    abstract fun bindSettings(impl: SettingsRepositoryImpl): SettingsRepository
}
