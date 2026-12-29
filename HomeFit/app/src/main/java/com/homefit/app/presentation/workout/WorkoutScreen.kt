package com.homefit.app.presentation.workout

import com.homefit.app.presentation.common.LocalImperial
import com.homefit.app.presentation.common.shown
import com.homefit.app.presentation.common.toKg
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homefit.app.R
import com.homefit.app.domain.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WorkoutScreen(vm: WorkoutViewModel = hiltViewModel()) {
    val active by vm.active.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val ru = LocalConfiguration.current.locales[0].language == "ru"
    val a = active
    if (a == null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text(stringResource(R.string.tab_workout), style = MaterialTheme.typography.headlineLarge)
            val t = today
            if (t == null) Text(stringResource(R.string.no_today))
            else Button({ vm.start(t) }, Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = 56.dp)) {
                Text(stringResource(R.string.start))
            }
        }
        return
    }
    // Экран не гаснет во время тренировки
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val scope = rememberCoroutineScope()
    var choice by remember { mutableStateOf<Pair<List<SetLog>, List<Exercise>>?>(null) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            items(a.sets.groupBy { it.exercisePosition }.toSortedMap().values.toList(),
                key = { it.first().exercisePosition }) { sets ->
                val first = sets.first()
                val x = exercises.firstOrNull { it.id == first.exerciseId }
                val entry = a.entries.firstOrNull { it.position == first.exercisePosition }
                val timed = entry?.durationSec != null
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text((if (ru) x?.nameRu else x?.nameEn) ?: first.exerciseId, style = MaterialTheme.typography.titleMedium)
                        Text((if (ru) x?.descriptionRu else x?.descriptionEn).orEmpty(), style = MaterialTheme.typography.bodySmall)
                        var suggest by remember(first.exerciseId) { mutableStateOf(false) }
                        var applied by remember { mutableStateOf(emptyMap<Long, SetLog>()) }
                        LaunchedEffect(first.exerciseId) {
                            suggest = sets.none { it.done } &&
                                vm.ready(first.exerciseId, entry?.reps ?: entry?.durationSec ?: 0)
                        }
                        if (suggest) {
                            Text(stringResource(R.string.ready), color = MaterialTheme.colorScheme.primary)
                            Row {
                                TextButton({ applied = vm.increase(sets, x?.isBodyweight == false, timed); suggest = false }) {
                                    Text(stringResource(R.string.apply))
                                }
                                TextButton({ suggest = false }) { Text(stringResource(R.string.later)) }
                                TextButton({ vm.disable(first.exerciseId); suggest = false }) { Text(stringResource(R.string.never)) }
                            }
                        }
                        sets.forEach { set ->
                            // Ключ по значениям после «Применить» обновляет поля ввода
                            key(set.id, set.exerciseId, applied[set.id]) {
                                SetRow(set, applied[set.id] ?: set, timed, x?.isBodyweight == false) { changed ->
                                    vm.save(changed)
                                    if (changed.done && !set.done) vm.startTimer(entry?.restSec ?: 0)
                                }
                            }
                        }
                        Row {
                            if (timed) TextButton({ vm.startTimer(first.reps) }) { Text(stringResource(R.string.timer_start)) }
                            // Замена доступна, пока ни один подход не отмечен
                            if (sets.none { it.done }) TextButton({
                                scope.launch {
                                    choice = sets to vm.alternatives(first.exerciseId, a.sets.map { it.exerciseId }.toSet())
                                }
                            }) { Text(stringResource(R.string.replace)) }
                        }
                    }
                }
            }
        }
        Timer(vm)
        Button({ vm.finish(a) }, Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp)) {
            Text(stringResource(R.string.finish))
        }
    }

    choice?.let { (sets, options) ->
        AlertDialog(
            onDismissRequest = { choice = null },
            title = { Text(stringResource(R.string.replace)) },
            text = {
                LazyColumn {
                    if (options.isEmpty()) item { Text(stringResource(R.string.no_alternatives)) }
                    items(options) { o ->
                        TextButton({ vm.replace(sets, o); choice = null }) { Text(if (ru) o.nameRu else o.nameEn) }
                    }
                }
            },
            confirmButton = { TextButton({ choice = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun SetRow(set: SetLog, initial: SetLog, timed: Boolean, weighted: Boolean, onChange: (SetLog) -> Unit) {
    // Локальный текст, чтобы курсор не прыгал при записи в базу
    val imperial = LocalImperial.current
    val first = initial.weightKg?.shown(imperial)?.toString().orEmpty()
    var reps by remember { mutableStateOf(initial.reps.toString()) }
    var weight by remember { mutableStateOf(first) }
    fun current() = set.copy(
        reps = reps.toIntOrNull() ?: set.reps,
        // Без правки поля сохраняем исходные килограммы, чтобы не копить ошибку округления
        weightKg = when {
            !weighted -> null
            weight == first -> initial.weightKg
            else -> weight.replace(',', '.').toDoubleOrNull()?.toKg(imperial)
        },
    )
    val label = stringResource(R.string.set_number, set.setIndex + 1)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Checkbox(set.done, { onChange(current().copy(done = it)) }, Modifier.semantics { contentDescription = label })
        OutlinedTextField(
            reps, { reps = it; onChange(current()) }, Modifier.weight(1f), singleLine = true,
            label = { Text(stringResource(if (timed) R.string.seconds else R.string.reps)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        if (weighted) OutlinedTextField(
            weight, { weight = it; onChange(current()) }, Modifier.weight(1f), singleLine = true,
            label = { Text(stringResource(if (imperial) R.string.weight_lb else R.string.weight_short)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
    }
}

@Composable
private fun Timer(vm: WorkoutViewModel) {
    val end by vm.timerEnd.collectAsStateWithLifecycle()
    var left by remember { mutableIntStateOf(0) }
    LaunchedEffect(end) {
        if (end == 0L) { left = 0; return@LaunchedEffect }
        while (SystemClock.elapsedRealtime() < end) {
            left = ((end - SystemClock.elapsedRealtime() + 999) / 1000).toInt()
            delay(200)
        }
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
        delay(600)
        tone.release()
        vm.startTimer(0)
    }
    if (end != 0L) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.rest_left, left), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
        TextButton({ vm.startTimer(0) }) { Text(stringResource(R.string.timer_skip)) }
    }
}
