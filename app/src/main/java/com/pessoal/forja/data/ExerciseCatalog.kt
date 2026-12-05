package com.pessoal.forja.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

class ExerciseCatalog(private val context: Context) {

    private data class CatalogData(
        val version: Int,
        val exercises: List<ExerciseEntity>
    )

    private fun load(): CatalogData {
        val text = context.assets.open("exercises/exercises.json")
            .bufferedReader()
            .use { it.readText() }
        val root = JSONObject(text)
        val array = root.getJSONArray("exercises")
        val result = ArrayList<ExerciseEntity>(array.length())
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            result.add(
                ExerciseEntity(
                    slug = item.optString("slug"),
                    name = item.optString("name").trim(),
                    muscleGroup = item.optString("muscleGroup"),
                    bodyPart = item.optString("bodyPart"),
                    category = item.optString("category"),
                    equipment = item.optString("equipment"),
                    level = item.optString("level", "beginner"),
                    measureMode = item.optString("measureMode", "reps_weight"),
                    instructions = joinArray(item.optJSONArray("instructions")),
                    tips = joinArray(item.optJSONArray("tips")),
                    primaryMuscles = joinArray(item.optJSONArray("primaryMuscles")),
                    secondaryMuscles = joinArray(item.optJSONArray("secondaryMuscles")),
                    imageUrl = nullableString(item, "imageUrl"),
                    videoUrl = nullableString(item, "videoUrl"),
                    imageFile = nullableString(item, "imageFile"),
                    videoFile = nullableString(item, "videoFile"),
                    localImageName = nullableString(item, "localImageName"),
                    isCardio = item.optBoolean("isCardio", false),
                    isPlanEligible = item.optBoolean("isPlanEligible", false),
                    defaultSets = item.optInt("defaultSets", 3),
                    defaultReps = item.optString("defaultReps", "10-12"),
                    defaultRestSeconds = item.optInt("defaultRestSeconds", 60),
                    similarSlugs = joinArray(item.optJSONArray("similarSlugs")),
                    sourceDocumentId = nullableString(item, "sourceDocumentId")
                )
            )
        }
        return CatalogData(root.optInt("version", 1), result)
    }

    suspend fun ensureLoaded(exerciseDao: ExerciseDao, sessionDao: SessionDao) {
        val catalog = withContext(Dispatchers.IO) { load() }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cacheKey = "${catalog.version}:$RECONCILE_VERSION"
        if (exerciseDao.count() > 0 && prefs.getString(KEY_CATALOG, null) == cacheKey) {
            return
        }

        val existing = exerciseDao.getAll()
        if (existing.isEmpty()) {
            exerciseDao.insertAll(catalog.exercises)
            sessionDao.backfillExerciseIds()
            prefs.edit().putString(KEY_CATALOG, cacheKey).apply()
            return
        }

        val bySlug = existing.associateBy { it.slug }
        val byName = existing.groupBy { normalize(it.name) }
        val matchedIds = HashSet<Long>()
        val inserts = ArrayList<ExerciseEntity>()
        val updates = ArrayList<ExerciseEntity>()

        catalog.exercises.forEach { item ->
            val current = bySlug[item.slug] ?: byName[normalize(item.name)]?.firstOrNull()
            if (current == null) {
                inserts.add(item)
            } else {
                if (!matchedIds.add(current.id)) return@forEach
                val updated = item.copy(
                        id = current.id,
                        slug = if (current.slug.startsWith("legacy-")) item.slug else current.slug,
                        isPlanEligible = current.isPlanEligible || item.isPlanEligible,
                        imageUrl = current.imageUrl ?: item.imageUrl,
                        videoUrl = current.videoUrl ?: item.videoUrl,
                        imageFile = current.imageFile ?: item.imageFile,
                        videoFile = current.videoFile ?: item.videoFile,
                        localImageName = current.localImageName ?: item.localImageName,
                        isCardio = current.isCardio || item.isCardio,
                        defaultSets = if (current.isPlanEligible) current.defaultSets else item.defaultSets,
                        defaultReps = if (current.isPlanEligible) current.defaultReps else item.defaultReps,
                        defaultRestSeconds = if (current.defaultRestSeconds != 60) {
                            current.defaultRestSeconds
                        } else {
                            item.defaultRestSeconds
                        }
                    )
                if (updated != current) updates.add(updated)
            }
        }

        existing.filter { it.id !in matchedIds }.forEach { current ->
            val duplicateName = byName[normalize(current.name)]?.any { it.id != current.id } == true
            updates.add(
                current.copy(
                    slug = if (current.slug.isBlank()) "legacy-${current.id}" else current.slug,
                    isPlanEligible = if (duplicateName) false else current.isPlanEligible,
                    localImageName = current.localImageName ?: current.name
                )
            )
        }

        if (inserts.isNotEmpty()) exerciseDao.insertAll(inserts)
        if (updates.isNotEmpty()) exerciseDao.updateAll(updates)
        sessionDao.backfillExerciseIds()
        prefs.edit().putString(KEY_CATALOG, cacheKey).apply()
    }

    private fun joinArray(array: JSONArray?): String {
        if (array == null) return ""
        val values = ArrayList<String>(array.length())
        for (index in 0 until array.length()) {
            val value = array.optString(index).trim()
            if (value.isNotEmpty()) values.add(value)
        }
        return values.joinToString("\n")
    }

    private fun nullableString(item: JSONObject, key: String): String? {
        if (!item.has(key) || item.isNull(key)) return null
        val value = item.optString(key).trim()
        return value.takeIf { it.isNotEmpty() && it != "null" }
    }

    companion object {
        private const val PREFS = "exercise_catalog"
        private const val KEY_CATALOG = "catalog_version"
        // Aumente quando a reconciliacao mudar, mesmo sem mudar o JSON.
        private const val RECONCILE_VERSION = 1

        fun normalize(value: String): String {
            val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
            return decomposed
                .replace(Regex("\\p{M}+"), "")
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "")
        }
    }
}
