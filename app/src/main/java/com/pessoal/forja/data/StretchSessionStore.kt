package com.pessoal.forja.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedStretchSession(
    val sessionId: Long,
    val routineTitle: String,
    val stretchIds: List<Int>,
    val durations: List<Int>,
    val holdSeconds: Int,
    val index: Int,
    val completedCount: Int,
    val remainingSeconds: Int,
    val onBreak: Boolean,
    val startedAt: Long,
    val savedAt: Long
)

/**
 * Persiste o andamento da rotina de alongamento para sobreviver ao
 * encerramento do processo pelo Android. Não usa Room de propósito:
 * é um rascunho de uma única sessão, descartável.
 */
object StretchSessionStore {

    private const val PREFS = "stretch_session"
    private const val KEY_ACTIVE = "active"

    fun save(
        context: Context,
        sessionId: Long,
        routineTitle: String,
        stretchIds: List<Int>,
        durations: List<Int>,
        holdSeconds: Int,
        index: Int,
        completedCount: Int,
        remainingSeconds: Int,
        onBreak: Boolean,
        startedAt: Long
    ) {
        val root = JSONObject()
            .put("sessionId", sessionId)
            .put("routineTitle", routineTitle)
            .put("holdSeconds", holdSeconds)
            .put("index", index)
            .put("completedCount", completedCount)
            .put("remainingSeconds", remainingSeconds)
            .put("onBreak", onBreak)
            .put("startedAt", startedAt)
            .put("savedAt", System.currentTimeMillis())
            .put("stretchIds", JSONArray(stretchIds))
            .put("durations", JSONArray(durations))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE, root.toString())
            .apply()
    }

    fun load(context: Context): SavedStretchSession? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val idsArray = root.optJSONArray("stretchIds") ?: JSONArray()
            val durationsArray = root.optJSONArray("durations") ?: JSONArray()
            val ids = (0 until idsArray.length()).map { idsArray.getInt(it) }
            val durations = (0 until durationsArray.length()).map { durationsArray.getInt(it) }
            val sessionId = root.optLong("sessionId")
            if (sessionId <= 0 || ids.isEmpty()) return@runCatching null
            SavedStretchSession(
                sessionId = sessionId,
                routineTitle = root.optString("routineTitle"),
                stretchIds = ids,
                durations = durations,
                holdSeconds = root.optInt("holdSeconds", 30),
                index = root.optInt("index", 0).coerceIn(0, ids.lastIndex),
                completedCount = root.optInt("completedCount", 0),
                remainingSeconds = root.optInt("remainingSeconds", 30).coerceAtLeast(1),
                onBreak = root.optBoolean("onBreak", false),
                startedAt = root.optLong("startedAt", System.currentTimeMillis()),
                savedAt = root.optLong("savedAt", 0L)
            )
        }.getOrNull()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ACTIVE)
            .apply()
    }
}
