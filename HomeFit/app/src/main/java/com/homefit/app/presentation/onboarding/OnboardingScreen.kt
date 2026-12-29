@file:OptIn(ExperimentalLayoutApi::class)

package com.homefit.app.presentation.onboarding

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homefit.app.R
import com.homefit.app.domain.model.*
import java.time.DayOfWeek
import java.time.format.TextStyle

private val titles = listOf(R.string.step_body, R.string.step_goal, R.string.step_equipment, R.string.step_muscles, R.string.step_schedule)

@Composable
fun OnboardingScreen(onDone: () -> Unit, vm: OnboardingViewModel = hiltViewModel()) {
    val state by vm.draft.collectAsStateWithLifecycle()
    val d = state ?: return
    var step by rememberSaveable { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    BackHandler(step > 0) { step-- }
    val canNext = !saving && when (step) {
        0 -> d.bodyValid
        4 -> d.plan.days.isNotEmpty()
        else -> true
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(24.dp)) {
            LinearProgressIndicator(progress = { (step + 1) / 5f }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Text(stringResource(titles[step]), style = MaterialTheme.typography.headlineMedium)
            key(step) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    when (step) {
                        0 -> BodyStep(d, vm::edit)
                        1 -> GoalStep(d, vm::edit)
                        2 -> EquipmentStep(d, vm)
                        3 -> MuscleStep(d, vm)
                        else -> ScheduleStep(d, vm::edit)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step > 0) OutlinedButton({ step-- }) { Text(stringResource(R.string.back)) }
                Button(
                    onClick = {
                        if (step < 4) step++ else { saving = true; vm.save { saving = false; step = 0; onDone() } }
                    },
                    enabled = canNext,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(if (step < 4) R.string.next else R.string.save)) }
            }
        }
    }
}

private typealias Edit = ((Draft) -> Draft) -> Unit

@Composable
private fun Label(id: Int) =
    Text(stringResource(id), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)

@Composable
private fun <T> Chips(options: List<Pair<T, String>>, selected: (T) -> Boolean, onClick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected(value), { onClick(value) }, label = { Text(label) })
        }
    }
}

private fun <T> Set<T>.toggle(v: T) = if (v in this) this - v else this + v

@Composable
private fun NumberField(value: String, label: Int, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth().padding(top = 8.dp),
        label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
private fun BodyStep(d: Draft, edit: Edit) {
    NumberField(d.age, R.string.age) { v -> edit { it.copy(age = v) } }
    NumberField(d.weight, if (d.imperial) R.string.weight_lb else R.string.weight) { v -> edit { it.copy(weight = v) } }
    NumberField(d.height, R.string.height) { v -> edit { it.copy(height = v) } }
    NumberField(d.target, if (d.imperial) R.string.weight_target_lb else R.string.target_weight) { v -> edit { it.copy(target = v) } }
    Label(R.string.gender)
    val names = listOf(R.string.g_male, R.string.g_female, R.string.g_other).map { stringResource(it) }
    Chips(Gender.entries.zip(names), { it == d.gender }) { v -> edit { it.copy(gender = v) } }
}

@Composable
private fun GoalStep(d: Draft, edit: Edit) {
    val levels = listOf(R.string.l_beginner_zero, R.string.l_beginner, R.string.l_intermediate, R.string.l_advanced).map { stringResource(it) }
    val goals = listOf(R.string.goal_fat_loss, R.string.goal_muscle_gain, R.string.goal_strength, R.string.goal_endurance,
        R.string.goal_toning, R.string.goal_flexibility, R.string.goal_back_health).map { stringResource(it) }
    val limits = listOf(R.string.r_knees, R.string.r_back, R.string.r_shoulders, R.string.r_heart).map { stringResource(it) }
    Label(R.string.level)
    Chips(Level.entries.zip(levels), { it == d.level }) { v -> edit { it.copy(level = v) } }
    Label(R.string.goal)
    Chips(Goal.entries.zip(goals), { it == d.goal }) { v -> edit { it.copy(goal = v) } }
    Label(R.string.restrictions)
    Chips(Restriction.entries.map { it.safeTag }.zip(limits), { it in d.restrictions }) { v ->
        edit { it.copy(restrictions = it.restrictions.toggle(v)) }
    }
}

@Composable
private fun isRussian() = LocalConfiguration.current.locales[0].language == "ru"

@Composable
private fun EquipmentStep(d: Draft, vm: OnboardingViewModel) {
    val all by vm.equipment.collectAsStateWithLifecycle()
    val ru = isRussian()
    var name by rememberSaveable { mutableStateOf("") }
    Chips(all.filter { it.id != "none" }.map { it.id to if (ru) it.nameRu else it.nameEn }, { it in d.owned }) { v ->
        vm.edit { it.copy(owned = it.owned.toggle(v)) }
    }
    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.custom_name)) })
    TextButton({ vm.addEquipment(name.trim()); name = "" }, enabled = name.isNotBlank()) {
        Text(stringResource(R.string.add))
    }
}

@Composable
private fun MuscleStep(d: Draft, vm: OnboardingViewModel) {
    val all by vm.muscles.collectAsStateWithLifecycle()
    val ru = isRussian()
    Text(stringResource(R.string.muscles_hint))
    MuscleMap(d.plan.muscles)
    // Выбор на уровне групп: грудь, спина, ноги и т. д.; шея — отдельной областью
    val groups = all.filter { it.parentId in setOf("lower", "upper") || it.id == "core" || it.id == "neck" }
    Chips(groups.map { it.id to if (ru) it.nameRu else it.nameEn }, { it in d.plan.muscles }) { v ->
        vm.edit { it.copy(plan = it.plan.copy(muscles = it.plan.muscles.toggle(v))) }
    }
}

@Composable
private fun ScheduleStep(d: Draft, edit: Edit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val plan = d.plan
    Label(R.string.days)
    Chips(DayOfWeek.entries.map { it.value to it.getDisplayName(TextStyle.SHORT, locale) }, { it in plan.days }) { v ->
        edit { it.copy(plan = it.plan.copy(days = it.plan.days.toggle(v))) }
    }
    Label(R.string.time)
    OutlinedButton({
        TimePickerDialog(context, { _, h, m -> edit { it.copy(plan = it.plan.copy(minute = h * 60 + m)) } },
            plan.minute / 60, plan.minute % 60, true).show()
    }) { Text("%02d:%02d".format(plan.minute / 60, plan.minute % 60)) }
    Label(R.string.duration)
    val durations = listOf(0 to stringResource(R.string.auto)) +
        listOf(20, 30, 45, 60).map { it to stringResource(R.string.minutes, it) }
    Chips(durations, { it == plan.durationMin }) { v -> edit { it.copy(plan = it.plan.copy(durationMin = v)) } }
    Text(stringResource(R.string.count, plan.exerciseCount), Modifier.padding(top = 16.dp))
    Slider(
        value = plan.exerciseCount.toFloat(),
        onValueChange = { v -> edit { it.copy(plan = it.plan.copy(exerciseCount = v.toInt())) } },
        valueRange = 3f..10f, steps = 6,
    )
}
