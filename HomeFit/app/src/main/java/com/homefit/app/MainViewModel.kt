package com.homefit.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homefit.app.domain.SettingsRepository
import com.homefit.app.domain.ThemeMode
import com.homefit.app.domain.UserRepository
import kotlinx.coroutines.flow.map
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: SettingsRepository,
    users: UserRepository,
) : ViewModel() {
    // null — настройки ещё загружаются, чтобы дисклеймер не мигал
    val settings = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // null — ещё загружается; false — нужен онбординг
    val hasProfile = users.profile().map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun acceptDisclaimer() = viewModelScope.launch { repository.acceptDisclaimer() }
}
