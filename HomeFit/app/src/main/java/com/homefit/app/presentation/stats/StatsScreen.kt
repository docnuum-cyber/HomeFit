package com.homefit.app.presentation.stats

import com.homefit.app.presentation.common.LocalImperial
import com.homefit.app.presentation.common.shown
import com.homefit.app.presentation.common.toKg
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homefit.app.R
import com.homefit.app.domain.model.WeightEntry
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Composable
private fun Title(id: Int) =
    Text(stringResource(id), Modifier.padding(top = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)

@Composable
fun StatsScreen(vm: StatsViewModel = hiltViewModel()) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val ru = LocalConfiguration.current.locales[0].language == "ru"
    val imperial = LocalImperial.current
    var period by rememberSaveable { mutableIntStateOf(1) }
    var adding by rememberSaveable { mutableStateOf(false) }

    // Пустые периоды остаются на графике нулями
    val today = LocalDate.now()
    fun bucket(d: LocalDate) = when (period) {
        0 -> d
        1 -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        else -> d.withDayOfMonth(1)
    }
    val count = listOf(14, 8, 6)[period]
    val keys = (count - 1L downTo 0L).map {
        bucket(when (period) { 0 -> today.minusDays(it); 1 -> today.minusWeeks(it); else -> today.minusMonths(it) })
    }
    val grouped = stats.days.groupBy { bucket(it.date) }
    val format = DateTimeFormatter.ofPattern(if (period == 2) "MM.yy" else "dd.MM")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.tab_stats), style = MaterialTheme.typography.headlineLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(R.string.by_day, R.string.by_week, R.string.by_month).forEachIndexed { i, label ->
                FilterChip(period == i, { period = i }, label = { Text(stringResource(label)) })
            }
        }
        Title(R.string.tonnage)
        Chart(keys.map { k -> k.format(format) to grouped[k].orEmpty().sumOf { it.tonnage }.shown(imperial) })
        Title(R.string.reps_chart)
        Chart(keys.map { k -> k.format(format) to grouped[k].orEmpty().sumOf { it.reps }.toDouble() })
        Title(R.string.frequency)
        Heatmap(stats.trained)

        Title(R.string.muscle_load)
        val max = stats.muscles.maxOfOrNull { it.second } ?: 0
        stats.muscles.forEach { (group, sets) ->
            // Недоработанная — меньше трети от самой нагруженной
            val low = max > 0 && sets * 3 < max
            Text("${if (ru) group.nameRu else group.nameEn}: $sets" + if (low) " · " + stringResource(R.string.underworked) else "")
            LinearProgressIndicator(
                progress = { if (max == 0) 0f else sets.toFloat() / max },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                color = if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }

        Title(R.string.body_weight)
        Chart(weights.take(30).reversed().map { it.date.format(DateTimeFormatter.ofPattern("dd.MM")) to it.weightKg.shown(imperial) }, line = true)
        OutlinedButton({ adding = true }) { Text(stringResource(R.string.log_weight)) }

        Title(R.string.badges)
        val names = mapOf("a_first" to R.string.a_first, "a_ten" to R.string.a_ten, "a_fifty" to R.string.a_fifty,
            "a_weeks" to R.string.a_weeks, "a_ton" to R.string.a_ton)
        names.forEach { (key, label) ->
            val open = achievements.any { it.key == key }
            Text((if (open) "★ " else "☆ ") + stringResource(label))
        }
    }
    if (adding) WeightDialog(weights.firstOrNull { it.date == today }, onClose = { adding = false }) {
        vm.saveWeight(it)
        adding = false
    }
}

@Composable
private fun WeightDialog(old: WeightEntry?, onClose: () -> Unit, onSave: (WeightEntry) -> Unit) {
    val labels = listOf(R.string.weight, R.string.fat, R.string.chest, R.string.waist, R.string.hips, R.string.arm, R.string.thigh)
    // Повторная запись за день редактирует прежние значения, а не стирает их
    val imperial = LocalImperial.current
    val values = remember {
        listOf(old?.weightKg?.shown(imperial), old?.bodyFatPercent, old?.chestCm, old?.waistCm, old?.hipsCm, old?.armCm, old?.thighCm)
            .map { it?.toString().orEmpty() }.toMutableStateList()
    }
    var note by remember { mutableStateOf(old?.note.orEmpty()) }
    fun num(i: Int) = values[i].replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onClose,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                labels.forEachIndexed { i, label ->
                    OutlinedTextField(values[i], { values[i] = it }, label = { Text(stringResource(label)) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.note)) })
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(WeightEntry(LocalDate.now(), num(0)!!.toKg(imperial), num(1), num(2), num(3), num(4), num(5), num(6), note)) },
                enabled = num(0)?.toKg(imperial)?.let { it in 30.0..300.0 } == true,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
    )
}
