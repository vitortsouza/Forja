package com.pessoal.forja.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class CloudBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!CloudBackup.load(applicationContext).enabled) return Result.success()
        return runCatching { CloudBackupSync.upload(applicationContext, force = false) }
            .fold(
                onSuccess = { Result.success() },
                onFailure = { error ->
                    Diagnostics.log(applicationContext, "cloud_backup", "falha no envio", error)
                    if (error is CloudBackupException && error.permanent) {
                        Result.failure()
                    } else {
                        Result.retry()
                    }
                }
            )
    }
}
