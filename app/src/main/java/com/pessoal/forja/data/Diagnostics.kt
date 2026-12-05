package com.pessoal.forja.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Log local simples para diagnosticar falhas em um app offline.
 * Mantém apenas as últimas [MAX_LINES] linhas em filesDir.
 */
object Diagnostics {

    private const val MAX_LINES = 200
    private const val FILE_NAME = "diagnostics.log"
    private val lock = Any()

    fun log(context: Context, tag: String, message: String, error: Throwable? = null) {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val detail = error?.let { ": ${it.javaClass.simpleName} - ${it.message.orEmpty()}" }.orEmpty()
        val line = "$stamp [$tag] $message$detail"
        synchronized(lock) {
            runCatching {
                val file = File(context.filesDir, FILE_NAME)
                file.appendText(line + "\n")
                trim(file)
            }
        }
    }

    fun read(context: Context): String = runCatching {
        File(context.filesDir, FILE_NAME).takeIf { it.exists() }?.readText().orEmpty()
    }.getOrDefault("")

    fun clear(context: Context) {
        synchronized(lock) { runCatching { File(context.filesDir, FILE_NAME).delete() } }
    }

    private fun trim(file: File) {
        if (file.length() == 0L) return
        val lines = file.readLines()
        if (lines.size <= MAX_LINES) return
        file.writeText(lines.takeLast(MAX_LINES).joinToString("\n") + "\n")
    }
}
