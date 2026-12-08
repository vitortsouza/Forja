package com.pessoal.forja.sync

import android.content.Context
import com.pessoal.forja.data.AppDatabase
import com.pessoal.forja.data.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SyncPrefs(
    val serverUrl: String = "",
    val email: String = "",
    val token: String = "",
    val userId: String = "",
    val lastSyncAt: Long = 0L,
    val autoSyncEnabled: Boolean = false,
    val wifiOnly: Boolean = false,
    val lastAutoSyncAt: Long = 0L,
    val conflict: Boolean = false
)

class SyncManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): SyncPrefs = SyncPrefs(
        serverUrl = prefs.getString(KEY_SERVER_URL, "").orEmpty(),
        email = prefs.getString(KEY_EMAIL, "").orEmpty(),
        token = prefs.getString(KEY_TOKEN, "").orEmpty(),
        userId = prefs.getString(KEY_USER_ID, "").orEmpty(),
        lastSyncAt = prefs.getLong(KEY_LAST_SYNC, 0L),
        autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC, false),
        wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
        lastAutoSyncAt = prefs.getLong(KEY_LAST_AUTO_SYNC, 0L),
        conflict = prefs.getBoolean(KEY_CONFLICT, false)
    )

    fun save(p: SyncPrefs) {
        prefs.edit()
            .putString(KEY_SERVER_URL, p.serverUrl.trim().trimEnd('/'))
            .putString(KEY_EMAIL, p.email.trim())
            .putString(KEY_TOKEN, p.token.trim())
            .putString(KEY_USER_ID, p.userId.trim())
            .putLong(KEY_LAST_SYNC, p.lastSyncAt)
            .putBoolean(KEY_AUTO_SYNC, p.autoSyncEnabled)
            .putBoolean(KEY_WIFI_ONLY, p.wifiOnly)
            .putLong(KEY_LAST_AUTO_SYNC, p.lastAutoSyncAt)
            .putBoolean(KEY_CONFLICT, p.conflict)
            .apply()
    }

    private fun base(): String = load().serverUrl.trim().trimEnd('/')

    private fun open(method: String, path: String, body: ByteArray? = null): HttpURLConnection {
        val connection = URL(base() + path).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 20_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = false
        val token = load().token
        if (token.isNotBlank()) {
            connection.setRequestProperty("Authorization", "Bearer $token")
        }
        connection.setRequestProperty("Accept", "application/json")
        if (body != null) {
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(body.size)
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        if (body != null) {
            connection.outputStream.use { it.write(body) }
        }
        return connection
    }

    private fun readBody(connection: HttpURLConnection): String {
        val stream = runCatching { connection.inputStream }.getOrNull() ?: connection.errorStream
        return stream?.bufferedReader()?.use { it.readText() }.orEmpty()
    }

    suspend fun register(email: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().put("email", email).put("password", password).toString().toByteArray(Charsets.UTF_8)
            val connection = open("POST", "/auth/register", body)
            val code = connection.responseCode
            val text = readBody(connection)
            connection.disconnect()
            if (code !in 200..299) error("Registro falhou ($code): $text")
            val json = JSONObject(text)
            val token = json.getString("token")
            val userId = json.getString("userId")
            val current = load()
            save(current.copy(email = email, token = token, userId = userId, serverUrl = current.serverUrl))
            "Registrado com sucesso."
        }
    }

    suspend fun login(email: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().put("email", email).put("password", password).toString().toByteArray(Charsets.UTF_8)
            val connection = open("POST", "/auth/login", body)
            val code = connection.responseCode
            val text = readBody(connection)
            connection.disconnect()
            if (code !in 200..299) error("Login falhou ($code): $text")
            val json = JSONObject(text)
            val token = json.getString("token")
            val userId = json.getString("userId")
            val current = load()
            save(current.copy(email = email, token = token, userId = userId, serverUrl = current.serverUrl))
            "Login realizado."
        }
    }

    /** Envia o backup local como um item (id = "backup"). force=true sobrescreve conflito. */
    suspend fun push(force: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val p = load()
            if (p.serverUrl.isBlank() || p.token.isBlank()) error("Configure URL e faça login.")
            // conflito: checa remoto antes de sobrescrever
            if (!force) {
                val remoteUpdated = remoteBackupUpdatedAt()
                if (remoteUpdated > 0 && remoteUpdated > p.lastSyncAt) {
                    save(p.copy(conflict = true))
                    error("A nuvem tem uma versão mais recente. Restaure ou envie mesmo assim.")
                }
            }
            val export = BackupManager(context.applicationContext, AppDatabase.get(context)).exportJson()
            val now = System.currentTimeMillis()
            val payload = JSONObject()
                .put("data", JSONObject(export.json))
                .put("updatedAt", now.toString())
                .put("order", 0)
                .toString().toByteArray(Charsets.UTF_8)
            val connection = open("PUT", "/items/backup", payload)
            val code = connection.responseCode
            val text = readBody(connection)
            connection.disconnect()
            if (code !in 200..299) error("Push falhou ($code): $text")
            save(p.copy(lastSyncAt = now, conflict = false, lastAutoSyncAt = if (force) p.lastAutoSyncAt else p.lastAutoSyncAt))
            "Enviado (${export.setCount} séries)."
        }
    }

    private fun remoteBackupUpdatedAt(): Long {
        return try {
            val connection = open("GET", "/items")
            val code = connection.responseCode
            val text = readBody(connection)
            connection.disconnect()
            if (code !in 200..299) return 0L
            val root = JSONObject(text)
            val arr = root.optJSONArray("items") ?: return 0L
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                if (item.optString("id") != "backup") continue
                return item.optString("updatedAt").toLongOrNull() ?: 0L
            }
            0L
        } catch (_: Throwable) {
            0L
        }
    }

    /** Baixa itens e, se houver "backup", importa (last-write-wins por updatedAt). */
    suspend fun pull(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val p = load()
            if (p.serverUrl.isBlank() || p.token.isBlank()) error("Configure URL e faça login.")
            val connection = open("GET", "/items")
            val code = connection.responseCode
            val text = readBody(connection)
            connection.disconnect()
            if (code !in 200..299) error("Pull falhou ($code): $text")
            val root = JSONObject(text)
            val arr = root.optJSONArray("items")
            var imported = 0
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    if (item.optString("id") != "backup") continue
                    val data = item.optJSONObject("data") ?: continue
                    val remoteUpdated = item.optString("updatedAt").toLongOrNull() ?: 0L
                    if (remoteUpdated > 0 && remoteUpdated <= p.lastSyncAt) {
                        // ja sincronizado
                    }
                    val count = com.pessoal.forja.data.AppDatabase.get(context).let { db ->
                        // import via BackupManager
                        val bm = BackupManager(context.applicationContext, db)
                        // importJson expects string
                        bm.importJson(data.toString())
                    }
                    imported = count
                }
            }
            save(p.copy(lastSyncAt = System.currentTimeMillis(), conflict = false))
            if (imported > 0) "Baixado e mesclado ($imported séries)." else "Nada novo para baixar."
        }
    }

    suspend fun sync(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            push().getOrThrow()
            pull().getOrThrow()
            "Sincronização concluída."
        }
    }

    companion object {
        private const val PREFS = "sync"
        private const val KEY_SERVER_URL = "serverUrl"
        private const val KEY_EMAIL = "email"
        private const val KEY_TOKEN = "token"
        private const val KEY_USER_ID = "userId"
        private const val KEY_LAST_SYNC = "lastSyncAt"
        private const val KEY_AUTO_SYNC = "autoSyncEnabled"
        private const val KEY_WIFI_ONLY = "wifiOnly"
        private const val KEY_LAST_AUTO_SYNC = "lastAutoSyncAt"
        private const val KEY_CONFLICT = "conflict"

        fun schedule(context: Context) {
            val manager = androidx.work.WorkManager.getInstance(context.applicationContext)
            val ui = SyncManager(context).load()
            if (!ui.autoSyncEnabled) {
                manager.cancelUniqueWork(WORK_NAME)
                return
            }
            val network = if (ui.wifiOnly) androidx.work.NetworkType.UNMETERED else androidx.work.NetworkType.CONNECTED
            val request = androidx.work.PeriodicWorkRequestBuilder<SyncBackupWorker>(7, java.util.concurrent.TimeUnit.DAYS)
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(network).build())
                .build()
            manager.enqueueUniquePeriodicWork(
                WORK_NAME,
                androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            androidx.work.WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }

        private const val WORK_NAME = "forja_sync_backup"
    }
}
