package com.pessoal.forja.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class AutoBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        runCatching { AutoBackup.run(applicationContext) }
            .fold(
                onSuccess = { Result.success() },
                onFailure = { Result.retry() }
            )
}
