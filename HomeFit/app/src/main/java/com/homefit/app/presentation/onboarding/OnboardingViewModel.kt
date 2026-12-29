package com.homefit.app.presentation.onboarding

import com.homefit.app.presentation.common.shown
import com.homefit.app.presentation.common.toKg
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homefit.app.domain.*
import com.homefit.app.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class Draft(
    val age: String = "", val weight: String = "", val height: String = "", val target: String = "",
    val gender: Gender = Gender.OTHER, val level: Level = Level.BEGINNER_ZERO,
    val goal: Goal = Goal.TONING, val restrictions: Set<String> = emptySet(),
    val owned: Set<String> = emptySet(), val plan: PlanPrefs = PlanPrefs(),
    val imperial: Boolean = false,
) {
    private fun num(s: String) = s.replace(',', '.').toDoubleOrNull()
    val bodyValid get() = age.toIntOrNull() in 14..100 &&
        num(weight)?.toKg(imperial)?.let { it in 30.0..300.0 } == true &&
        num(height)?.let { it in 100.0..250.0 } == true &&
        (target.isBlank() || num(target)?.toKg(imperial)?.let { it in 30.0..300.0 } == true)

    fun toProfile() = UserProfile(
        age = age.toInt(), weightKg = num(weight)!!.toKg(imperial), heightCm = num(height)!!,
        gender = gender, level = level, goal = goal,
        targetWeightKg = num(target)?.toKg(imperial), restrictions = restrictions.toList(),
    )
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val users: UserRepository,
    private val catalog: CatalogRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _draft = MutableStateFlow<Draft?>(null)
    val draft = _draft.asStateFlow()
    val equipment = catalog.equipment.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val muscles = catalog.muscles.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init { load() }

    private fun load() = viewModelScope.launch {
        val p = users.profile().first()
        // При первом запуске сидер может ещё не закончить — ждём непустой список
        val owned = catalog.equipment.first { it.isNotEmpty() }.filter { it.isOwned }.map { it.id }.toSet()
        val prefs = settings.settings.first()
        val plan = prefs.plan
        val lb = prefs.imperialUnits
        _draft.value = if (p == null) Draft(owned = owned, plan = plan, imperial = lb) else Draft(
            p.age.toString(), p.weightKg.shown(lb).toString(), p.heightCm.toString(),
            p.targetWeightKg?.shown(lb)?.toString().orEmpty(), p.gender, p.level, p.goal,
            p.restrictions.toSet(), owned, plan, lb,
        )
    }

    fun edit(change: (Draft) -> Draft) = _draft.update { it?.let(change) }

    fun addEquipment(name: String) = viewModelScope.launch {
        val id = "custom_" + UUID.randomUUID()
        catalog.saveEquipment(
            Equipment(id, name, name, "FitnessCenter", EquipmentCategory.ACCESSORY, isCustom = true, isOwned = true),
        )
        edit { it.copy(owned = it.owned + id) }
    }

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val d = _draft.value ?: return@launch
        equipment.value.forEach {
            val owned = it.id == "none" || it.id in d.owned
            if (owned != it.isOwned) catalog.saveEquipment(it.copy(isOwned = owned))
        }
        settings.savePlan(d.plan)
        // Профиль сохраняется последним: его появление закрывает онбординг
        users.saveProfile(d.toProfile())
        onDone()
    }
}
