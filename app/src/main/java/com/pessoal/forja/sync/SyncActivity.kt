package com.pessoal.forja.sync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.pessoal.forja.ui.theme.ForjaTheme
import kotlinx.coroutines.launch

class SyncActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ForjaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Text(
            text = "SINCRONIZAÇÃO",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Sincronização online",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Offline-first com Cloudflare Workers + D1 + R2. Backup automático semanal opcional.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            busy = true
                            scope.launch {
                                manager.save(prefs.copy(token = manager.load().token, userId = manager.load().userId))
                                val r = manager.register(prefs.email, password)
                                status = r.getOrElse { it.message ?: "Erro" }
                                prefs = manager.load()
                                SyncManager.schedule(context)
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Registrar") }
                    OutlinedButton(
                        onClick = {
                            busy = true
                            scope.launch {
                                manager.save(prefs.copy(token = manager.load().token, userId = manager.load().userId))
                                val r = manager.login(prefs.email, password)
                                status = r.getOrElse { it.message ?: "Erro" }
                                prefs = manager.load()
                                SyncManager.schedule(context)
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Entrar") }
                }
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
                ) { Text("Sincronizar agora") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            val r = manager.pull()
                            status = r.getOrElse { it.message ?: "Erro" }
                            prefs = manager.load()
                            busy = false
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Restaurar da nuvem") }

                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BACKUP AUTOMÁTICO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Envio semanal em segundo plano.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.autoSyncEnabled,
                        onCheckedChange = { enabled ->
                            prefs = prefs.copy(autoSyncEnabled = enabled)
                            manager.save(prefs)
                            SyncManager.schedule(context)
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.wifiOnly,
                        onClick = {
                            prefs = prefs.copy(wifiOnly = !prefs.wifiOnly)
                            manager.save(prefs)
                            SyncManager.schedule(context)
                        },
                        label = { Text(if (prefs.wifiOnly) "Só Wi-Fi" else "Qualquer rede") }
                    )
                }

                if (prefs.conflict) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "A nuvem tem uma versão mais recente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            busy = true
                            scope.launch {
                                val r = manager.push(force = true)
                                status = r.getOrElse { it.message ?: "Erro" }
                                prefs = manager.load()
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Enviar mesmo assim (sobrescreve a nuvem)") }
                }

                Spacer(Modifier.height(12.dp))
                if (status.isNotBlank()) {
                    Text(
                        status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    "Última sync: ${if (prefs.lastSyncAt > 0) prefs.lastSyncAt else "nunca"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (prefs.lastAutoSyncAt > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Último auto-sync: ${prefs.lastAutoSyncAt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
