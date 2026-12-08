package com.pessoal.forja.sync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class SyncActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SyncScreen()
                }
            }
        }
    }
}

@Composable
private fun SyncScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val manager = remember { SyncManager(context) }
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf(manager.load()) }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Sincronização online", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = prefs.serverUrl,
            onValueChange = { prefs = prefs.copy(serverUrl = it) },
            label = { Text("URL do servidor") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = prefs.email,
            onValueChange = { prefs = prefs.copy(email = it) },
            label = { Text("E-mail") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Senha") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                busy = true
                scope.launch {
                    manager.save(prefs.copy(token = manager.load().token, userId = manager.load().userId))
                    val r = manager.register(prefs.email, password)
                    status = r.getOrElse { it.message ?: "Erro" }
                    prefs = manager.load()
                    busy = false
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Registrar") }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                busy = true
                scope.launch {
                    manager.save(prefs.copy(token = manager.load().token, userId = manager.load().userId))
                    val r = manager.login(prefs.email, password)
                    status = r.getOrElse { it.message ?: "Erro" }
                    prefs = manager.load()
                    busy = false
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Entrar") }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                busy = true
                scope.launch {
                    val current = manager.load()
                    manager.save(current.copy(serverUrl = prefs.serverUrl, email = prefs.email))
                    val r = manager.sync()
                    status = r.getOrElse { it.message ?: "Erro" }
                    prefs = manager.load()
                    busy = false
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Sincronizar") }
        Spacer(Modifier.height(12.dp))
        if (status.isNotBlank()) {
            Text(status, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Última sync: ${if (prefs.lastSyncAt > 0) prefs.lastSyncAt else "nunca"}",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
