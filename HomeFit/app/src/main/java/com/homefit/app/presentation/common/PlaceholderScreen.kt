package com.homefit.app.presentation.common

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Временная заглушка, заменяется в следующих фазах. */
@Composable
fun PlaceholderScreen(title: Int, message: Int) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(message), style = MaterialTheme.typography.bodyLarge)
    }
}
