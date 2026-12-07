package com.pessoal.forja.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class CloudBackupUi(
    val endpoint: String = "",
    val token: String = "",
    val backupId: String = CloudBackup.DEFAULT_BACKUP_ID,
    val enabled: Boolean = false,
    val wifiOnly: Boolean = false,
    val status: String = "",
    val lastSyncedAt: Long = 0L,
    val lastSyncedSha: String = "",
    val conflict: Boolean = false,
    val versions: List<RemoteBackupVersion> = emptyList()
) {
    val configured: Boolean get() = endpoint.isNotBlank() && token.isNotBlank()
    val lastSyncLabel: String
        get() = if (lastSyncedAt <= 0) {
            "Nenhuma sincronização ainda."
        } else {
            "Última sincronização: ${CloudBackup.formatDate(lastSyncedAt)}"
        }
}

object CloudBackupRules {

    private val ID_PATTERN = Regex("[a-z0-9-]{3,64}")

    fun normalizeEndpoint(raw: String): String? {
        val value = raw.trim().trimEnd('/')
        if (!value.startsWith("https://")) return null
        val rest = value.removePrefix("https://")
        val host = rest.substringBefore('/')
        if (host.isBlank() || host.any { it.isWhitespace() }) return null
        return value
    }

    fun validBackupId(raw: String): Boolean = ID_PATTERN.matches(raw.trim())

    fun validate(endpoint: String, token: String, backupId: String): String? {
        if (normalizeEndpoint(endpoint) == null) {
            return "Use uma URL HTTPS do Worker, por exemplo https://forja-backup.seu-usuario.workers.dev"
        }
        if (token.isBlank()) return "Informe o token do Worker (secret SYNC_TOKEN)."
        if (!validBackupId(backupId)) {
            return "O identificador deve ter de 3 a 64 caracteres: letras minúsculas, números e hífen."
        }
        return null
    }

    fun hasConflict(remoteSha: String?, localSha: String, lastSyncedSha: String?): Boolean {
        if (remoteSha.isNullOrBlank()) return false
        if (remoteSha == localSha) return false
        return remoteSha != lastSyncedSha
    }

    fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }
}

/**
 * Configuração e agendamento do backup na nuvem.
 * Nomes fixos do Worker: binding R2 [BINDING], bucket [BUCKET], secret [TOKEN_SECRET].
 */
object CloudBackup {

    const val DEFAULT_BACKUP_ID = "forja-pessoal"
    const val BINDING = "BACKUPS"
    const val BUCKET = "forja-backups"
    const val TOKEN_SECRET = "SYNC_TOKEN"
    const val WORKER_NAME = "forja-backup"

    private const val PREFS = "cloud_backup"
    private const val KEY_ENDPOINT = "endpoint"
    private const val KEY_BACKUP_ID = "backup_id"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_STATUS = "status"
    private const val KEY_LAST_AT = "last_synced_at"
    private const val KEY_LAST_SHA = "last_synced_sha"
    private const val KEY_CONFLICT = "conflict"
    private const val WORK_NAME = "forja_cloud_backup"

    fun load(context: Context): CloudBackupUi {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return CloudBackupUi(
            endpoint = prefs.getString(KEY_ENDPOINT, "").orEmpty(),
            token = SecretStore.get(context),
            backupId = prefs.getString(KEY_BACKUP_ID, DEFAULT_BACKUP_ID).orEmpty(),
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
            status = prefs.getString(KEY_STATUS, "").orEmpty(),
            lastSyncedAt = prefs.getLong(KEY_LAST_AT, 0L),
            lastSyncedSha = prefs.getString(KEY_LAST_SHA, "").orEmpty(),
            conflict = prefs.getBoolean(KEY_CONFLICT, false)
        )
    }

    /** Salva e agenda. Retorna uma mensagem de erro, ou null em caso de sucesso. */
    fun save(
        context: Context,
        endpoint: String,
        token: String,
        backupId: String,
        enabled: Boolean,
        wifiOnly: Boolean
    ): String? {
        val normalized = CloudBackupRules.normalizeEndpoint(endpoint)
        if (endpoint.isNotBlank() && normalized == null) {
            return "Use uma URL HTTPS do Worker."
        }
        if (enabled) {
            CloudBackupRules.validate(normalized.orEmpty(), token, backupId)?.let { return it }
        }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_ENDPOINT, normalized.orEmpty())
            .putString(KEY_BACKUP_ID, backupId.trim().ifBlank { DEFAULT_BACKUP_ID })
            .putBoolean(KEY_ENABLED, enabled)
            .putBoolean(KEY_WIFI_ONLY, wifiOnly)
            .apply()
        SecretStore.put(context, token.trim())
        schedule(context)
        return null
    }

    fun schedule(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!load(context).enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val network = if (load(context).wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val request = PeriodicWorkRequestBuilder<CloudBackupWorker>(7, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun markSynced(context: Context, sha256: String, status: String? = null) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_AT, System.currentTimeMillis())
            .putString(KEY_LAST_SHA, sha256)
            .putBoolean(KEY_CONFLICT, false)
            .apply()
        if (status != null) markStatus(context, status)
    }

    fun markConflict(context: Context, remoteAt: String?) {
        val detail = if (remoteAt.isNullOrBlank()) "" else " (nuvem de ${formatRemoteDate(remoteAt)})"
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CONFLICT, true)
            .putString(
                KEY_STATUS,
                "A nuvem tem uma versão diferente$detail. Restaure-a ou envie mesmo assim."
            )
            .apply()
    }

    fun markStatus(context: Context, message: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATUS, message)
            .apply()
    }

    fun formatDate(value: Long): String =
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date(value))

    private fun formatRemoteDate(raw: String): String = runCatching {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
        format.parse(raw)?.time?.let(::formatDate) ?: raw
    }.getOrDefault(raw)
}

class CloudBackupException(
    message: String,
    val permanent: Boolean = false
) : IOException(message)

data class RemoteBackup(
    val sha256: String,
    val uploadedAt: String
)

data class RemoteBackupVersion(
    val name: String,
    val size: Long,
    val uploadedAt: String
)

class CloudBackupClient(
    private val endpoint: String,
    private val token: String
) {
    private val base = endpoint.trimEnd('/')

    fun health() = retrying { healthOnce() }

    private fun healthOnce() {
        val connection = open("GET", "/v1/health", null)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw error(connection, code)
        } finally {
            connection.disconnect()
        }
    }

    fun head(backupId: String): RemoteBackup? = retrying { headOnce(backupId) }

    private fun headOnce(backupId: String): RemoteBackup? {
        val connection = open("HEAD", latestPath(backupId), null)
        try {
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (code !in 200..299) throw error(connection, code)
            return RemoteBackup(
                sha256 = connection.getHeaderField("x-sha256").orEmpty(),
                uploadedAt = connection.getHeaderField("x-uploaded-at").orEmpty()
            )
        } finally {
            connection.disconnect()
        }
    }

    fun upload(backupId: String, json: String): RemoteBackup =
        retrying { uploadOnce(backupId, json) }

    private fun uploadOnce(backupId: String, json: String): RemoteBackup {
        val bytes = json.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_BYTES) {
            throw CloudBackupException("O backup passou do limite de 30 MB.", permanent = true)
        }
        val connection = open("PUT", latestPath(backupId), bytes.size)
        try {
            connection.outputStream.use { it.write(bytes) }
            val code = connection.responseCode
            if (code !in 200..299) throw error(connection, code)
            val body = readBody(connection, 4096).toString(Charsets.UTF_8)
            val root = JSONObject(body)
            return RemoteBackup(
                sha256 = root.optString("sha256"),
                uploadedAt = root.optString("uploadedAt")
            )
        } finally {
            connection.disconnect()
        }
    }

    fun download(backupId: String): String = retrying { downloadOnce(backupId) }

    private fun downloadOnce(backupId: String): String {
        val connection = open("GET", latestPath(backupId), null)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw error(connection, code)
            val bytes = readBody(connection, MAX_BYTES + 1)
            if (bytes.size > MAX_BYTES) {
                throw CloudBackupException("O backup da nuvem passou de 30 MB.", permanent = true)
            }
            return bytes.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    fun listVersions(backupId: String): List<RemoteBackupVersion> = retrying {
        val connection = open("GET", versionsPath(backupId), null)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw error(connection, code)
            val root = JSONObject(
                readBody(connection, MAX_VERSIONS_BYTES).toString(Charsets.UTF_8)
            )
            val array = root.optJSONArray("versions") ?: JSONArray()
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val name = item.optString("name")
                if (!VERSION_NAME_PATTERN.matches(name)) return@mapNotNull null
                RemoteBackupVersion(
                    name = name,
                    size = item.optLong("size"),
                    uploadedAt = item.optString("uploadedAt")
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    fun downloadVersion(backupId: String, name: String): String = retrying {
        if (!VERSION_NAME_PATTERN.matches(name)) {
            throw CloudBackupException("Versão de backup inválida.", permanent = true)
        }
        val connection = open("GET", versionPath(backupId, name), null)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw error(connection, code)
            val bytes = readBody(connection, MAX_BYTES + 1)
            if (bytes.size > MAX_BYTES) {
                throw CloudBackupException("O backup da nuvem passou de 30 MB.", permanent = true)
            }
            bytes.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    /** Repete falhas transitórias (rede e 5xx) com backoff; 4xx continua imediato. */
    private fun <T> retrying(block: () -> T): T {
        var lastError: Throwable? = null
        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                return block()
            } catch (error: CloudBackupException) {
                lastError = error
                if (error.permanent || attempt == MAX_ATTEMPTS - 1) throw error
            } catch (error: IOException) {
                lastError = error
                if (attempt == MAX_ATTEMPTS - 1) throw error
            }
            Thread.sleep(800L * (attempt + 1) * (attempt + 1))
        }
        throw lastError ?: CloudBackupException("Falha de rede inesperada.")
    }

    private fun latestPath(backupId: String): String =
        "/v1/backups/${backupId.trim()}/latest"

    private fun versionsPath(backupId: String): String =
        "/v1/backups/${backupId.trim()}/versions"

    private fun versionPath(backupId: String, name: String): String =
        "/v1/backups/${backupId.trim()}/versions/$name"

    private fun open(method: String, path: String, bodySize: Int?): HttpURLConnection {
        val connection = URL(base + path).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 20_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Accept", "application/json")
        if (bodySize != null) {
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(bodySize)
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        return connection
    }

    private fun error(connection: HttpURLConnection, code: Int): CloudBackupException {
        val detail = runCatching {
            readBody(connection, 2048).toString(Charsets.UTF_8).trim()
        }.getOrNull().orEmpty()
        val message = when (code) {
            400 -> "O Worker recusou a configuração do backup."
            401, 403 -> "Token inválido. Confira o secret SYNC_TOKEN no Worker."
            404 -> "Backup não encontrado na nuvem."
            413 -> "O backup passou do limite de 30 MB."
            429 -> "Muitas tentativas. Aguarde e tente de novo."
            in 500..599 -> "O Worker falhou ($code). Tente novamente."
            else -> "A nuvem respondeu com erro $code."
        }
        val permanent = code in 400..499 && code != 429
        return CloudBackupException(
            if (detail.isBlank()) message else "$message ${detail.take(160)}",
            permanent
        )
    }

    private fun readBody(connection: HttpURLConnection, limit: Int): ByteArray {
        val stream = runCatching { connection.inputStream }.getOrNull()
            ?: connection.errorStream
            ?: return ByteArray(0)
        return stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > limit) {
                    throw CloudBackupException("Resposta grande demais.", permanent = true)
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    }

    private companion object {
        const val MAX_BYTES = 30_000_000
        const val MAX_VERSIONS_BYTES = 256_000
        const val MAX_ATTEMPTS = 3
        val VERSION_NAME_PATTERN = Regex("[0-9]{13}-[a-z0-9]{1,16}\\.json")
    }
}

object CloudBackupSync {

    suspend fun test(context: Context): String = withContext(Dispatchers.IO) {
        val ui = CloudBackup.load(context)
        CloudBackupRules.validate(ui.endpoint, ui.token, ui.backupId)?.let { return@withContext it }
        try {
            val client = CloudBackupClient(ui.endpoint, ui.token)
            client.health()
            val remote = client.head(ui.backupId)
            val detail = if (remote == null) {
                "Nenhum backup na nuvem ainda."
            } else {
                "Nuvem: ${CloudBackup.formatDate(parseRemoteDate(remote.uploadedAt))}."
            }
            "Conexão OK. $detail"
        } catch (error: Throwable) {
            Diagnostics.log(context, "cloud_backup", "falha no teste", error)
            "Falha: ${message(error)}"
        }
    }

    /**
     * Envia o backup. [force] só deve ser usado depois de o usuário ver o aviso de conflito.
     * Nunca altera dados locais.
     */
    suspend fun upload(context: Context, force: Boolean): String = withContext(Dispatchers.IO) {
        val ui = CloudBackup.load(context)
        CloudBackupRules.validate(ui.endpoint, ui.token, ui.backupId)?.let { return@withContext it }
        val export = BackupManager(context.applicationContext, AppDatabase.get(context)).exportJson()
        val localSha = CloudBackupRules.sha256(export.json)
        val client = CloudBackupClient(ui.endpoint, ui.token)
        val remote = client.head(ui.backupId)
        if (remote?.sha256 == localSha) {
            CloudBackup.markSynced(
                context,
                localSha,
                "A nuvem já estava atualizada (${export.setCount} séries)."
            )
            return@withContext "A nuvem já está atualizada."
        }
        if (!force && CloudBackupRules.hasConflict(remote?.sha256, localSha, ui.lastSyncedSha)) {
            CloudBackup.markConflict(context, remote?.uploadedAt)
            return@withContext "A nuvem tem uma versão diferente. Restaure ou envie mesmo assim."
        }
        val sent = client.upload(ui.backupId, export.json)
        val sha = sent.sha256.ifBlank { localSha }
        CloudBackup.markSynced(
            context,
            sha,
            "Backup enviado (${export.setCount} séries) em ${CloudBackup.formatDate(System.currentTimeMillis())}."
        )
        "Backup enviado (${export.setCount} séries)."
    }

    suspend fun listVersions(context: Context): List<RemoteBackupVersion> =
        withContext(Dispatchers.IO) {
            val ui = CloudBackup.load(context)
            CloudBackupRules.validate(ui.endpoint, ui.token, ui.backupId)?.let {
                throw CloudBackupException(it, permanent = true)
            }
            CloudBackupClient(ui.endpoint, ui.token).listVersions(ui.backupId)
        }

    suspend fun restoreVersion(context: Context, name: String): String =
        withContext(Dispatchers.IO) {
            val ui = CloudBackup.load(context)
            CloudBackupRules.validate(ui.endpoint, ui.token, ui.backupId)?.let {
                throw CloudBackupException(it, permanent = true)
            }
            CloudBackupClient(ui.endpoint, ui.token).downloadVersion(ui.backupId, name)
        }

    /** Baixa o JSON. Quem chama deve criar um backup local antes de importar. */
    suspend fun download(context: Context): String = withContext(Dispatchers.IO) {
        val ui = CloudBackup.load(context)
        CloudBackupRules.validate(ui.endpoint, ui.token, ui.backupId)?.let {
            throw CloudBackupException(it, permanent = true)
        }
        CloudBackupClient(ui.endpoint, ui.token).download(ui.backupId)
    }

    private fun parseRemoteDate(raw: String): Long = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
            .parse(raw)?.time ?: System.currentTimeMillis()
    }.getOrDefault(System.currentTimeMillis())

    private fun message(error: Throwable): String =
        error.message ?: "erro inesperado de rede"
}
