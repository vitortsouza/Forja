package com.pessoal.forja.media

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.pessoal.forja.data.AppDatabase
import com.pessoal.forja.data.ExerciseEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CancellationException

data class MediaDownloadProgress(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val failed: Int = 0,
    val message: String? = null
)

object MediaDownloadState {
    private val _progress = MutableStateFlow(MediaDownloadProgress())
    val progress: StateFlow<MediaDownloadProgress> = _progress.asStateFlow()

    fun set(value: MediaDownloadProgress) {
        _progress.value = value
    }
}

class MediaDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val dao = AppDatabase.get(applicationContext).exerciseDao()
        val exercises = dao.getAll()
        val dir = ExerciseMedia.mediaDir(applicationContext)
        dir.listFiles { file -> file.name.endsWith(".part") }?.forEach { it.delete() }
        val tasks = buildTasks(exercises, dir)

        var done = 0
        var failed = 0
        MediaDownloadState.set(
            MediaDownloadProgress(running = true, done = 0, total = tasks.size)
        )

        for ((url, file) in tasks) {
            if (isStopped) break
            if (file.exists() && file.length() > 0) {
                done++
            } else {
                try {
                    download(url, file)
                    done++
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Throwable) {
                    failed++
                }
            }
            setProgress(workDataOf("done" to done, "total" to tasks.size, "failed" to failed))
            MediaDownloadState.set(
                MediaDownloadProgress(
                    running = true,
                    done = done,
                    total = tasks.size,
                    failed = failed
                )
            )
        }

        if (isStopped) {
            MediaDownloadState.set(
                MediaDownloadProgress(
                    running = false,
                    done = done,
                    total = tasks.size,
                    failed = failed,
                    message = "Download cancelado."
                )
            )
            return@withContext Result.success()
        }

        MediaDownloadState.set(
            MediaDownloadProgress(
                running = false,
                done = done,
                total = tasks.size,
                failed = failed,
                message = if (failed == 0) {
                    "Biblioteca offline pronta."
                } else {
                    "Download concluído com $failed falha(s). Tente novamente."
                }
            )
        )
        Result.success()
    }


    private fun buildTasks(exercises: List<ExerciseEntity>, dir: File): List<Pair<String, File>> {
        val tasks = LinkedHashMap<String, File>()
        exercises.forEach { exercise ->
            val imageUrl = exercise.imageUrl
            val imageFile = exercise.imageFile
            if (!imageUrl.isNullOrBlank() && !imageFile.isNullOrBlank()) {
                tasks[imageUrl] = File(dir, imageFile)
            }
            val videoUrl = exercise.videoUrl
            val videoFile = exercise.videoFile
            if (!videoUrl.isNullOrBlank() && !videoFile.isNullOrBlank()) {
                tasks[videoUrl] = File(dir, videoFile)
            }
        }
        return tasks.map { (url, file) -> url to file }
    }

    private fun download(url: String, target: File) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Forja/1.7")
        }
        var temp: File? = null
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code")
            temp = File(target.parentFile, target.name + ".part")
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (isStopped) throw CancellationException("Download cancelado.")
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
            }
        } finally {
            connection.disconnect()
            temp?.let { if (it.exists()) it.delete() }
        }
    }

    companion object {
        private const val WORK_NAME = "media_download"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<MediaDownloadWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
