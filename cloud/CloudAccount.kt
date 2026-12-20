package com.music.bitchord.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.backup.DriveBackup
import com.music.bitchord.data.backup.CloudGoogle
import com.music.bitchord.data.backup.CloudAuth
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
private fun LegacyAccount(
    current: String?, deleting: Boolean, onDismiss: () -> Unit, onDone: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf(current.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val action = if (deleting) "Delete account" else "Sign in"
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (deleting) "Delete PodiumAir account?" else "PodiumAir Cloud") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(when {
                    deleting -> "Enter your password to permanently delete this account and all its cloud backups. Listening on this phone stays here."
                    else -> "Sign in with your previous PodiumAir username and password, then link Google in Cloud settings."
                })
                OutlinedTextField(username,{ username = it.trim().lowercase().take(24) },
                    label = { Text("Username") }, enabled = !busy && current == null, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
                OutlinedTextField(password,{ password = it }, enabled = !busy, singleLine = true,
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                failure?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && username.isNotBlank() && password.isNotEmpty(), onClick = {
                busy = true
                failure = null
                scope.launch {
                    try {
                        if (deleting) DriveBackup.deleteAccount(context,username,password)
                        else DriveBackup.signIn(context,username,password,false)
                        password = ""
                        onDone()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failure = e.message ?: "Unable to connect. Try again."
                    } finally {
                        busy = false
                    }
                }
            }) {
                Text(action, color = if (deleting) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") } },
    )
}


@Composable
internal fun CloudAccount(
    current: String?, deleting: Boolean, onDismiss: () -> Unit, onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by CloudGoogle.status.collectAsState()
    var legacy by rememberSaveable { mutableStateOf(current != null && !CloudAuth.isGoogle(current)) }
    var started by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val initialSuccess = rememberSaveable { status.success }
    LaunchedEffect(status.success) {
        if (started && status.success != 0L && status.success != initialSuccess) onDone()
    }
    if (legacy) {
        LegacyAccount(current, deleting, onDismiss, onDone)
    } else if (deleting) {
        AlertDialog(
            onDismissRequest = { if (!busy) onDismiss() },
            title = { Text("Delete PodiumAir account?") },
            text = {
                Column {
                    Text("This permanently deletes your PodiumAir Cloud account and its backups. Music and listening history on this phone stay here.")
                    failure?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            DriveBackup.deleteGoogleAccount(context)
                            onDone()
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { failure = "Account deletion could not be completed. Try again." }
                        finally { busy = false }
                    }
                }) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } },
        )
    } else {
        AlertDialog(
            onDismissRequest = { if (!status.busy) onDismiss() },
            title = { Text("PodiumAir Cloud") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sign in with Google to back up your listening history and settings. Your YouTube Music account is separate.")
                    if (status.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (started) status.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (current == null) TextButton(onClick = { legacy = true }) { Text("Already have a PodiumAir username?") }
                }
            },
            confirmButton = {
                TextButton(enabled = !status.busy, onClick = {
                    started = true
                    scope.launch { CloudGoogle.start(context) }
                }) { Text("Sign in with Google") }
            },
            dismissButton = { TextButton(enabled = !status.busy, onClick = onDismiss) { Text("Cancel") } },
        )
    }
}
