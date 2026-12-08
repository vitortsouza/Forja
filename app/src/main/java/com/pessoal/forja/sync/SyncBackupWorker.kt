package com.pessoal.forja.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class SyncBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val manager = SyncManager(applicationContext)
        val prefs = manager.load()
        if (!prefs.autoSyncEnabled) return Result.success()
        if (prefs.serverUrl.isBlank() || prefs.token.isBlank()) return Result.success()
        return runCatching {
            manager.push().getOrThrow()
            manager.save(prefs.copy(lastAutoSyncAt = System.currentTimeMillis(), conflict = prefs.conflict))
            Result.success()
        }.getOrElse { error ->
            if (error is Exception) Result.retry() else Result.failure()
        }
    }
}
