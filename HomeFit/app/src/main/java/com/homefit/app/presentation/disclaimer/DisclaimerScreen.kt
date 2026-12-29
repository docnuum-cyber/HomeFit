package com.homefit.app.presentation.disclaimer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.homefit.app.R

@Composable
fun DisclaimerScreen(onAccept: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(24.dp)) {
            // Текст прокручивается при крупном шрифте, кнопка всегда видна
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(48.dp))
                Text(stringResource(R.string.disclaimer_title), style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.disclaimer_text), style = MaterialTheme.typography.bodyLarge)
            }
            Button(onAccept, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.disclaimer_accept))
            }
        }
    }
}
