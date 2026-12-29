package com.homefit.app

import androidx.compose.runtime.CompositionLocalProvider
import com.homefit.app.presentation.common.LocalImperial
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homefit.app.domain.ThemeMode
import com.homefit.app.presentation.disclaimer.DisclaimerScreen
import com.homefit.app.presentation.navigation.AppNavigation
import com.homefit.app.presentation.onboarding.OnboardingScreen
import com.homefit.app.presentation.theme.HomeFitTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.settings.collectAsStateWithLifecycle()
            val profileState by viewModel.hasProfile.collectAsStateWithLifecycle()
            val settings = state ?: return@setContent
            val hasProfile = profileState ?: return@setContent
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Иконки системных панелей следуют теме приложения, а не системы
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            HomeFitTheme(dark) {
              CompositionLocalProvider(LocalImperial provides settings.imperialUnits) {
                when {
                    !settings.disclaimerAccepted -> DisclaimerScreen(onAccept = viewModel::acceptDisclaimer)
                    !hasProfile -> OnboardingScreen(onDone = {})
                    else -> AppNavigation(settings.themeMode, viewModel::setTheme)
                }
              }
            }
        }
    }
}
