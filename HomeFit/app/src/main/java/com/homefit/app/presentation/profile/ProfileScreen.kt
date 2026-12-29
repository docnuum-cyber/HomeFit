package com.homefit.app.presentation.profile

import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.homefit.app.data.BackupManager
import kotlinx.coroutines.flow.MutableStateFlow
import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.platform.LocalContext
import com.homefit.app.domain.AppSettings
import com.homefit.app.domain.SettingsRepository
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.homefit.app.domain.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.homefit.app.R
import com.homefit.app.domain.ThemeMode

@HiltViewModel
class ProfileViewModel @Inject constructor(
    users: UserRepository,
    private val repo: SettingsRepository,
    private val backup: BackupManager,
) : ViewModel() {
    val settings = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())
    fun reminder(on: Boolean, minute: Int) = viewModelScope.launch { repo.setReminder(on, minute) }
    val message = MutableStateFlow<Int?>(null)
    fun imperial(on: Boolean) = viewModelScope.launch { repo.setImperialUnits(on) }
    fun export(uri: Uri) = perform { backup.export(uri) }
    fun import(uri: Uri) = perform { backup.import(uri) }
    private fun perform(action: suspend () -> Unit) = viewModelScope.launch {
        message.value = runCatching { action() }.fold({ R.string.done }, { R.string.failed })
    }
    fun progression(on: Boolean) = viewModelScope.launch { repo.setProgression(on) }
    val profile = users.profile().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun ProfileScreen(
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onEdit: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val language = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text(stringResource(R.string.tab_profile), style = MaterialTheme.typography.headlineLarge)
        profile?.let {
            Section(R.string.bmi)
            Text("%.1f".format(it.bmi), style = MaterialTheme.typography.displaySmall)
        }
        Button(onEdit, Modifier.fillMaxWidth()) { Text(stringResource(R.string.edit_profile)) }

        val s by viewModel.settings.collectAsStateWithLifecycle()
        val context = LocalContext.current
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) viewModel.reminder(true, s.reminderMinute)
        }
        Toggle(R.string.reminders, s.remindersOn) { on ->
            if (on && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else viewModel.reminder(on, s.reminderMinute)
        }
        TextButton({
            TimePickerDialog(context, { _, h, m -> viewModel.reminder(s.remindersOn, h * 60 + m) },
                s.reminderMinute / 60, s.reminderMinute % 60, true).show()
        }) { Text("%02d:%02d".format(s.reminderMinute / 60, s.reminderMinute % 60)) }
        Toggle(R.string.progression, s.progressionOn, { viewModel.progression(it) }
        Toggle(R.string.imperial, s.imperialUnits) { viewModel.imperial(it) }

        Section(R.string.data)
        val message by viewModel.message.collectAsStateWithLifecycle()
        var pending by remember { mutableStateOf<Uri?>(null) }
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
            it?.let(viewModel::export)
        }
        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pending = it }
        OutlinedButton({ save.launch("homefit-backup.json") }) { Text(stringResource(R.string.export)) }
        OutlinedButton({ open.launch(arrayOf("application/json", "application/octet-stream")) }) { Text(stringResource(R.string.import_data)) }
        message?.let { Text(stringResource(it)) }
        pending?.let { uri ->
            AlertDialog(
                onDismissRequest = { pending = null },
                text = { Text(stringResource(R.string.import_warning)) },
                confirmButton = { TextButton({ viewModel.import(uri); pending = null }) { Text(stringResource(R.string.import_data)) } },
                dismissButton = { TextButton({ pending = null }) { Text(stringResource(R.string.close)) } },
            )
        }

        Section(R.string.settings_theme)
        Option(stringResource(R.string.option_system), themeMode == ThemeMode.SYSTEM) { onThemeChange(ThemeMode.SYSTEM) }
        Option(stringResource(R.string.theme_light), themeMode == ThemeMode.LIGHT) { onThemeChange(ThemeMode.LIGHT) }
        Option(stringResource(R.string.theme_dark), themeMode == ThemeMode.DARK) { onThemeChange(ThemeMode.DARK) }

        Section(R.string.settings_language)
        Option(stringResource(R.string.option_system), language == "") { setLanguage("") }
        Option("Русский", language == "ru") { setLanguage("ru") }
        Option("English", language == "en") { setLanguage("en") }

        Section(R.string.disclaimer_title)
        Text(stringResource(R.string.disclaimer_text))
    }
}

private fun setLanguage(tag: String) =
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))

@Composable
private fun Section(title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun Toggle(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
private fun Option(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(label)
    }
}
