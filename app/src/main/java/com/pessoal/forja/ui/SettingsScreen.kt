package com.pessoal.forja.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pessoal.forja.BuildConfig
import com.pessoal.forja.data.AutoBackup
import com.pessoal.forja.data.CloudBackupUi
import com.pessoal.forja.data.RemoteBackupVersion
import com.pessoal.forja.data.SettingsData
import com.pessoal.forja.data.UserProfileEntity
import com.pessoal.forja.media.MediaDownloadProgress
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: SettingsData,
    mediaDownload: MediaDownloadProgress,
    exerciseCount: Int,
    sessionCount: Int,
    profile: UserProfileEntity,
    cloudBackup: CloudBackupUi,
    autoFinishWorkout: Boolean,
    onDefaultRest: (Int) -> Unit,
    onAutoFinish: (Boolean) -> Unit,
    onReminders: (Boolean, Int, Int, String) -> Unit,
    onEditProfile: () -> Unit,
    onDownloadMedia: () -> Unit,
    onCancelDownload: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onOpenDataHealth: () -> Unit,
    onSaveCloud: (String, String, String, Boolean, Boolean) -> Unit,
    onTestCloud: () -> Unit,
    onUploadCloud: (Boolean) -> Unit,
    onDownloadCloud: () -> Unit,
    onLoadCloudVersions: () -> Unit,
    onRestoreCloudVersion: (String) -> Unit
) {
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var confirmCloudRestore by remember { mutableStateOf(false) }
    var showVersions by remember { mutableStateOf(false) }
    var pendingVersion by remember { mutableStateOf<RemoteBackupVersion?>(null) }
    var cloudEndpoint by remember { mutableStateOf(cloudBackup.endpoint) }
    var cloudToken by remember { mutableStateOf(cloudBackup.token) }
    var cloudBackupId by remember { mutableStateOf(cloudBackup.backupId) }
    var cloudEnabled by remember { mutableStateOf(cloudBackup.enabled) }
    var cloudWifiOnly by remember { mutableStateOf(cloudBackup.wifiOnly) }
    var remindersEnabled by remember(settings) { mutableStateOf(settings.remindersEnabled) }
    var reminderHour by remember(settings) { mutableStateOf(settings.reminderHour) }
    var reminderDays by remember(settings) {
        mutableStateOf(
            settings.reminderDaysCsv.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..7 }
                .toSet()
        )
    }
    val context = LocalContext.current
    val notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun updateReminders(enabled: Boolean = remindersEnabled, hour: Int = reminderHour) {
        remindersEnabled = enabled
        reminderHour = hour
        if (enabled) requestNotificationPermission()
        onReminders(
            enabled,
            hour,
            settings.reminderMinute,
            reminderDays.sorted().joinToString(",")
        )
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportBackup) }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(onExportCsv) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> pendingImport = uri }
    val scope = rememberCoroutineScope()
    var autoBackupTree by remember { mutableStateOf(AutoBackup.treeUri(context)) }
    var autoBackupMessage by remember { mutableStateOf<String?>(null) }
    val autoBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching { AutoBackup.setTree(context, uri) }
                .onFailure { autoBackupMessage = "Não foi possível usar essa pasta." }
            autoBackupTree = AutoBackup.treeUri(context)
            scope.launch {
                autoBackupMessage = runCatching { AutoBackup.run(context) }
                    .getOrElse { "Falha no backup: ${it.message ?: "erro inesperado"}" }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Text(
            text = "AJUSTES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Configurações",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(18.dp))

        SettingsCard {
            Text(
                text = "PERFIL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${goalLabel(profile.goal)} • ${levelLabel(profile.level)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${profile.daysPerWeek} dias por semana • ${profile.durationMinutes} min",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Equipamentos: ${profile.equipmentCsv.ifBlank { "nenhum" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onEditProfile) {
                Text("Editar perfil e regenerar plano")
            }
        }

        Spacer(Modifier.height(12.dp))

        SettingsCard {
            Text(
                text = "DESCANSO PADRÃO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90, 120).forEach { seconds ->
                    FilterChip(
                        selected = settings.defaultRestSeconds == seconds,
                        onClick = { onDefaultRest(seconds) },
                        label = { Text("${seconds}s") }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CONCLUIR AUTOMATICAMENTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Encerra o treino quando todas as séries de trabalho forem marcadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Switch(checked = autoFinishWorkout, onCheckedChange = onAutoFinish)
            }
        }

        Spacer(Modifier.height(12.dp))
        SettingsCard {
            Text(
                text = "LEMBRETES DE TREINO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Escolha dias e horário para receber um aviso.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            FilterChip(
                selected = remindersEnabled,
                onClick = { updateReminders(enabled = !remindersEnabled) },
                enabled = remindersEnabled || reminderDays.isNotEmpty(),
                label = { Text(if (remindersEnabled) "Lembretes ativos" else "Ativar lembretes") }
            )
            if (reminderDays.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Selecione ao menos um dia para ativar os lembretes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!notificationsGranted) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Notificações bloqueadas no Android. Os lembretes e o timer podem não aparecer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
                    .forEachIndexed { index, label ->
                        val day = index + 1
                        FilterChip(
                            selected = day in reminderDays,
                            onClick = {
                                reminderDays = if (day in reminderDays) {
                                    reminderDays - day
                                } else {
                                    reminderDays + day
                                }
                                updateReminders()
                            },
                            label = { Text(label) }
                        )
                    }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6, 8, 12, 18, 20).forEach { hour ->
                    FilterChip(
                        selected = reminderHour == hour,
                        onClick = { updateReminders(hour = hour) },
                        label = { Text("${hour}h") }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SettingsCard {
            Text(
                text = "BIBLIOTECA OFFLINE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Baixe imagens e vídeos uma vez para treinar sem internet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            if (mediaDownload.running) {
                val total = mediaDownload.total.coerceAtLeast(1)
                val fraction = (mediaDownload.done.toFloat() / total).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = fraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Baixando ${mediaDownload.done}/${mediaDownload.total}" +
                        if (mediaDownload.failed > 0) " • ${mediaDownload.failed} falhas" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onCancelDownload) {
                    Text("Cancelar download")
                }
            } else {
                if (mediaDownload.message != null) {
                    Text(
                        text = mediaDownload.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Button(onClick = onDownloadMedia) {
                    Text("Baixar biblioteca offline")
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SettingsCard {
            Text(
                text = "BACKUP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Exporte ou importe treinos, séries, favoritos e configurações em JSON.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("forja-backup.json") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Exportar")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Importar")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { csvLauncher.launch("forja-historico.csv") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Exportar histórico em CSV")
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "CSV inclui séries de treino e sessões de alongamento (separador ponto e vírgula).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "BACKUP AUTOMÁTICO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Semanal, em uma pasta escolhida por você.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { autoBackupLauncher.launch(null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (autoBackupTree == null) "Escolher pasta" else "Trocar pasta")
            }
            if (autoBackupTree != null) {
                TextButton(
                    onClick = {
                        AutoBackup.setTree(context, null)
                        autoBackupTree = null
                        autoBackupMessage = null
                    }
                ) {
                    Text("Desativar backup automático")
                }
                Text(
                    text = AutoBackup.lastBackupLabel(context),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            autoBackupMessage?.let { feedback ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SettingsCard {
            Text(
                text = "BACKUP NA NUVEM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Envio semanal automático para seu Worker + R2. A restauração é sempre manual.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = cloudEndpoint,
                onValueChange = { cloudEndpoint = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("URL do Worker") },
                placeholder = { Text("https://forja-backup.seu-usuario.workers.dev") },
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = cloudToken,
                onValueChange = { cloudToken = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Token (secret SYNC_TOKEN)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = cloudBackupId,
                onValueChange = { cloudBackupId = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Identificador do backup") },
                supportingText = { Text("Use o mesmo em outro aparelho para restaurar.") },
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cloudEnabled,
                    onClick = { cloudEnabled = !cloudEnabled },
                    label = { Text(if (cloudEnabled) "Automático ativo" else "Ativar automático") }
                )
                FilterChip(
                    selected = cloudWifiOnly,
                    onClick = { cloudWifiOnly = !cloudWifiOnly },
                    label = { Text("Só Wi-Fi") }
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSaveCloud(
                            cloudEndpoint,
                            cloudToken,
                            cloudBackupId,
                            cloudEnabled,
                            cloudWifiOnly
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Salvar")
                }
                OutlinedButton(
                    onClick = onTestCloud,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Testar")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onUploadCloud(false) },
                    enabled = cloudBackup.configured,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Enviar agora")
                }
                OutlinedButton(
                    onClick = { confirmCloudRestore = true },
                    enabled = cloudBackup.configured,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Restaurar")
                }
            }
            if (cloudBackup.conflict) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onUploadCloud(true) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enviar mesmo assim (sobrescreve a nuvem)")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    onLoadCloudVersions()
                    showVersions = true
                },
                enabled = cloudBackup.configured,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Versões anteriores")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = cloudBackup.status.ifBlank { cloudBackup.lastSyncLabel },
                style = MaterialTheme.typography.bodySmall,
                color = if (cloudBackup.conflict) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Worker: secret SYNC_TOKEN • binding BACKUPS • bucket forja-backups",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))
        SettingsCard {
            Text(
                text = "SINCRONIZAÇÃO ONLINE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Offline-first com Cloudflare Workers + D1 + R2.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(context, com.pessoal.forja.sync.SyncActivity::class.java)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Abrir sincronização")
            }
        }

        Spacer(Modifier.height(12.dp))
        SettingsCard {
            Text(
                text = "DADOS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "$exerciseCount exercícios • $sessionCount treinos concluídos",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenDataHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Saúde dos dados e diagnóstico")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Forja ${BuildConfig.VERSION_NAME} • Offline e gratuito • Uso pessoal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Catálogo baseado em metadados do BeFit. Imagens e vídeos são baixados apenas para uso pessoal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Ilustrações locais: Everkinetic / Bryl Lim · CC BY-SA 4.0",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(24.dp))
    }

    val importUri = pendingImport
    if (importUri != null) {
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Importar backup?") },
            text = {
                Text(
                    "Isso substitui todos os treinos, séries, favoritos e configurações atuais. " +
                        "Exporte um backup antes de continuar."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImport = null
                        onImportBackup(importUri)
                    }
                ) {
                    Text("Substituir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showVersions) {
        AlertDialog(
            onDismissRequest = { showVersions = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Versões na nuvem") },
            text = {
                if (cloudBackup.versions.isEmpty()) {
                    Text("Nenhuma versão disponível. Envie um backup primeiro.")
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        cloudBackup.versions.forEach { version ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = versionLabel(version.uploadedAt),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "${(version.size / 1024).coerceAtLeast(1)} KB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        pendingVersion = version
                                        showVersions = false
                                    }
                                ) {
                                    Text("Restaurar")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVersions = false }) { Text("Fechar") }
            }
        )
    }

    val version = pendingVersion
    if (version != null) {
        AlertDialog(
            onDismissRequest = { pendingVersion = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restaurar esta versão?") },
            text = {
                Text(
                    "Isso substitui os dados atuais pelos de ${versionLabel(version.uploadedAt)}. " +
                        "Uma cópia local de segurança é criada antes de importar."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingVersion = null
                        onRestoreCloudVersion(version.name)
                    }
                ) {
                    Text("Restaurar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingVersion = null }) { Text("Cancelar") }
            }
        )
    }

    if (confirmCloudRestore) {
        AlertDialog(
            onDismissRequest = { confirmCloudRestore = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restaurar da nuvem?") },
            text = {
                Text(
                    "Isso substitui todos os dados atuais pelos da nuvem. Uma cópia local de " +
                        "segurança é criada antes de importar."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCloudRestore = false
                        onDownloadCloud()
                    }
                ) {
                    Text("Restaurar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCloudRestore = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

private fun versionLabel(raw: String): String = runCatching {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
    parser.parse(raw)?.let { date ->
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(date)
    } ?: raw
}.getOrDefault(raw)

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}
