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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun CloudAccount(
    current: String?, deleting: Boolean, onDismiss: () -> Unit, onDone: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var create by remember { mutableStateOf(current == null && !deleting) }
    var username by remember { mutableStateOf(current.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val action = when {
        deleting -> "Delete account"
        create -> "Create account"
        else -> "Sign in"
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (deleting) "Delete PodiumAir account?" else "PodiumAir Cloud") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(when {
                    deleting -> "Enter your password to permanently delete this account and all its cloud backups. Listening on this phone stays here."
                    create -> "Create a PodiumAir account to back up your listening history and selected settings to Supabase. Save your password. There is no email reset."
                    else -> "Sign in with your PodiumAir account to sync listening history and selected settings."
                })
                OutlinedTextField(username,{ username = it.trim().lowercase().take(24) },
                    label = { Text("Username") }, enabled = !busy && current == null, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
                if (create) Text("3–24 letters, numbers or underscores",style=MaterialTheme.typography.bodySmall)
                OutlinedTextField(password,{ password = it }, enabled = !busy, singleLine = true,
                    label = { Text(if (create) "Password · 10+ characters" else "Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (create) OutlinedTextField(repeat,{ repeat = it }, enabled = !busy, singleLine = true,
                    label = { Text("Confirm password") }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (current == null && !deleting) TextButton(enabled = !busy, onClick = {
                    create = !create
                    failure = null
                    repeat = ""
                }) { Text(if (create) "Already registered? Sign in" else "Create a PodiumAir account") }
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
                        require(!create || password == repeat) { "Passwords do not match." }
                        if (deleting) DriveBackup.deleteAccount(context,username,password)
                        else DriveBackup.signIn(context,username,password,create)
                        password = ""
                        repeat = ""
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
