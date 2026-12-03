package com.pessoal.forja.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class StretchCatalog(private val context: Context) {

    private data class CatalogData(
        val version: Int,
        val stretches: List<StretchEntity>,
        val routines: List<StretchRoutineEntity>
    )

    private fun load(): CatalogData {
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
                    modifications = item.optString("modifications"),
                    instructions = item.optString("instructions"),
                    bendId = item.optString("bendId"),
                    imageAsset = item.optString("imageAsset").takeIf { it.isNotBlank() },
                    videoAsset = item.optString("videoAsset").takeIf { it.isNotBlank() }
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
                    isCustom = false,
                    stepsJson = item.optJSONArray("steps")?.toString().orEmpty()
                )
            )
        }
        return CatalogData(root.optInt("version", 1), stretches, routines)
    }

    suspend fun ensureLoaded(dao: StretchDao) = withContext(Dispatchers.IO) {
        val catalog = load()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val installedVersion = prefs.getInt(KEY_VERSION, 0)
        if (dao.count() > 0 && installedVersion == catalog.version) return@withContext

        val stretchIds = catalog.stretches.map { it.id }
        val routineIds = catalog.routines.map { it.id }
        if (stretchIds.isNotEmpty()) {
            dao.deleteStretchesNotIn(stretchIds)
        }
        dao.insertStretches(catalog.stretches)
        dao.insertRoutines(catalog.routines)
        if (routineIds.isNotEmpty()) {
            dao.deleteBuiltInRoutinesNotIn(routineIds)
        }
        prefs.edit().putInt(KEY_VERSION, catalog.version).apply()
    }

    private companion object {
        const val PREFS = "stretch_catalog"
        const val KEY_VERSION = "version"
    }
}
