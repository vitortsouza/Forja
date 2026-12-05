package com.pessoal.forja.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Backup JSON semanal em uma pasta escolhida pelo usuário via SAF.
 * A URI da árvore é persistida; o Worker mantém a periodicidade.
 */
object AutoBackup {

    private const val PREFS = "auto_backup"
    private const val KEY_TREE = "tree_uri"
    private const val KEY_LAST = "last_backup"
    private const val WORK_NAME = "forja_auto_backup"

    fun treeUri(context: Context): Uri? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TREE, null)
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }

    fun setTree(context: Context, uri: Uri?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (uri == null) {
            prefs.edit().remove(KEY_TREE).apply()
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
            return
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs.edit().putString(KEY_TREE, uri.toString()).apply()
        schedule(context)
    }

    fun schedule(context: Context) {
        if (treeUri(context) == null) return
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun lastBackup(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST, 0L)

    fun lastBackupLabel(context: Context): String {
        val value = lastBackup(context)
        if (value <= 0) return "Nenhum backup automático ainda."
        val format = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR"))
        return "Último backup: ${format.format(Date(value))}"
    }

    suspend fun run(context: Context): String {
        val tree = treeUri(context) ?: return "Escolha uma pasta para o backup automático."
        val directory = DocumentFile.fromTreeUri(context, tree)
            ?: error("A pasta escolhida não está mais acessível.")
        val name = "forja-backup-" +
            SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".json"
        val file = directory.createFile("application/json", name)
            ?: error("Não foi possível criar o arquivo de backup.")
        val count = BackupManager(context.applicationContext, AppDatabase.get(context))
            .export(file.uri)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST, System.currentTimeMillis())
            .apply()
        return "Backup automático salvo ($count séries)."
    }
}
