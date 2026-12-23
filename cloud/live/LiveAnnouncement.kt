package com.music.bitchord.data.backup

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

@Composable
internal fun LiveAnnouncement() {
    val config by LiveConfig.current.collectAsState()
    val message = config.announcement
    if (message.isBlank()) return
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("podium_live_config", Context.MODE_PRIVATE)
    }
    var dismissed by remember(message) { mutableStateOf(prefs.getString("dismissed", "") == message) }
    if (dismissed) return
    val close = {
        dismissed = true
        prefs.edit().putString("dismissed", message).apply()
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Podium Air") },
        text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(android.R.string.ok)) } },
    )
}
