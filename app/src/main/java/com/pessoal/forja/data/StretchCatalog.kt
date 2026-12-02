package com.pessoal.forja.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class StretchCatalog(private val context: Context) {

    private fun load(): Pair<List<StretchEntity>, List<StretchRoutineEntity>> {
        val text = context.assets.open("stretches/stretches.json")
            .bufferedReader()
            .use { it.readText() }
        val root = JSONObject(text)

        val stretches = ArrayList<StretchEntity>()
        val sArray = root.getJSONArray("stretches")
        for (i in 0 until sArray.length()) {
            val item = sArray.getJSONObject(i)
            stretches.add(
                StretchEntity(
                    id = item.getInt("id"),
                    slug = item.getString("slug"),
                    name = item.getString("name"),
                    nameEn = item.optString("nameEn"),
                    area = item.getString("area"),
                    areaKey = item.getString("areaKey"),
                    kind = item.optString("kind", "static"),
                    tips = item.optString("tips"),
                    modifications = item.optString("modifications")
                )
            )
        }

        val routines = ArrayList<StretchRoutineEntity>()
        val rArray = root.getJSONArray("routines")
        for (i in 0 until rArray.length()) {
            val item = rArray.getJSONObject(i)
            val ids = item.getJSONArray("stretchIds")
            val idList = ArrayList<String>()
            for (j in 0 until ids.length()) idList.add(ids.getInt(j).toString())
            routines.add(
                StretchRoutineEntity(
                    id = item.getString("id"),
                    title = item.getString("title"),
                    titleEn = item.optString("titleEn"),
                    description = item.optString("description"),
                    area = item.getString("area"),
                    areaKey = item.getString("areaKey"),
                    holdSeconds = item.optInt("holdSeconds", 30),
                    stretchIds = idList.joinToString(","),
                    isCustom = false
                )
            )
        }
        return stretches to routines
    }

    suspend fun ensureLoaded(dao: StretchDao) = withContext(Dispatchers.IO) {
        if (dao.count() > 0) return@withContext
        val (stretches, routines) = load()
        dao.insertStretches(stretches)
        dao.insertRoutines(routines)
    }
}
