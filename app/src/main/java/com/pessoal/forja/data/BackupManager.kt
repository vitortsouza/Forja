package com.pessoal.forja.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class BackupManager(private val context: Context, private val db: AppDatabase) {

    private val exerciseDao = db.exerciseDao()
    private val favoriteDao = db.favoriteDao()
    private val planDao = db.planDao()
    private val stateDao = db.stateDao()
    private val sessionDao = db.sessionDao()
    private val profileDao = db.userProfileDao()
    private val cardioDao = db.cardioDao()

    suspend fun export(uri: Uri): Int = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("version", 3)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("exercises", exercisesJson(exerciseDao.getAll()))
        root.put("planDays", planDaysJson(planDao.getAllDays()))
        root.put("planExercises", planExercisesJson(planDao.getAllPlanExercises()))
        stateDao.get()?.let { root.put("appState", appStateJson(it)) }
        root.put("sessions", sessionsJson(sessionDao.getAll()))
        root.put("setRecords", setRecordsJson(db.querySetRecords()))
        root.put("favorites", JSONArray(favoriteDao.getAllIds()))
        profileDao.get()?.let { root.put("profile", profileJson(it)) }
        root.put("cardio", cardioJson(cardioDao.getAll()))

        context.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Não foi possível abrir o arquivo de destino.")

        val count = db.querySetRecords().size
        count
    }

    suspend fun import(uri: Uri): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("Não foi possível abrir o arquivo de backup.")
        val root = JSONObject(text)
        val version = root.optInt("version", 1)
        require(version >= 1) { "Versão de backup inválida." }

        val exercises = parseExercises(root.optJSONArray("exercises"))
        val planDays = parsePlanDays(root.optJSONArray("planDays"))
        val planExercises = parsePlanExercises(root.optJSONArray("planExercises"))
        val sessions = parseSessions(root.optJSONArray("sessions"))
        val setRecords = parseSetRecords(root.optJSONArray("setRecords"))
        val favorites = parseFavorites(root.optJSONArray("favorites"))
        val appState = root.optJSONObject("appState")?.let(::parseAppState)
        val profile = root.optJSONObject("profile")?.let(::parseProfile)
        val cardio = parseCardio(root.optJSONArray("cardio"))

        db.withTransaction {
            exerciseDao.deleteAll()
            favoriteDao.deleteAll()
            planDao.deleteAllExercises()
            planDao.deleteAllDays()
            stateDao.deleteAll()
            sessionDao.deleteAllSets()
            sessionDao.deleteAllSessions()
            profileDao.deleteAll()
            cardioDao.deleteAll()

            if (exercises.isNotEmpty()) exerciseDao.insertAll(exercises)
            planDays.forEach { planDao.insertDay(it) }
            if (planExercises.isNotEmpty()) planDao.insertExercises(planExercises)
            appState?.let { stateDao.upsert(it) }
            sessions.forEach { sessionDao.insertSession(it) }
            if (setRecords.isNotEmpty()) sessionDao.insertSetRecords(setRecords)
            if (favorites.isNotEmpty()) favoriteDao.addAll(favorites)
            profile?.let { profileDao.upsert(it) }
            cardio.forEach { cardioDao.insert(it) }
        }
        setRecords.size
    }

    private fun exercisesJson(items: List<ExerciseEntity>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("slug", item.slug)
                put("name", item.name)
                put("muscleGroup", item.muscleGroup)
                put("bodyPart", item.bodyPart)
                put("category", item.category)
                put("equipment", item.equipment)
                put("level", item.level)
                put("measureMode", item.measureMode)
                put("instructions", item.instructions)
                put("tips", item.tips)
                put("primaryMuscles", item.primaryMuscles)
                put("secondaryMuscles", item.secondaryMuscles)
                putOpt("imageUrl", item.imageUrl)
                putOpt("videoUrl", item.videoUrl)
                putOpt("imageFile", item.imageFile)
                putOpt("videoFile", item.videoFile)
                putOpt("localImageName", item.localImageName)
                put("isCardio", item.isCardio)
                put("isPlanEligible", item.isPlanEligible)
                put("defaultSets", item.defaultSets)
                put("defaultReps", item.defaultReps)
                put("defaultRestSeconds", item.defaultRestSeconds)
                put("similarSlugs", item.similarSlugs)
                putOpt("sourceDocumentId", item.sourceDocumentId)
            })
        }
        return array
    }

    private fun planDaysJson(items: List<PlanDayEntity>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("cycle", item.cycle)
                put("dayIndex", item.dayIndex)
                put("letter", item.letter)
                put("title", item.title)
                put("tip", item.tip)
                put("scheduledWeekday", item.scheduledWeekday)
                put("isRest", item.isRest)
            })
        }
        return array
    }

    private fun planExercisesJson(items: List<PlanExerciseEntity>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("planDayId", item.planDayId)
                put("exerciseId", item.exerciseId)
                put("position", item.position)
                put("sets", item.sets)
                put("reps", item.reps)
                put("restSeconds", item.restSeconds)
                put("warmupSets", item.warmupSets)
            })
        }
        return array
    }

    private fun appStateJson(item: AppStateEntity): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("currentWeek", item.currentWeek)
        put("cycle", item.cycle)
        put("defaultRestSeconds", item.defaultRestSeconds)
        put("unit", item.unit)
        put("onboardingDone", item.onboardingDone)
        put("daysPerWeek", item.daysPerWeek)
        put("remindersEnabled", item.remindersEnabled)
        put("reminderHour", item.reminderHour)
        put("reminderMinute", item.reminderMinute)
        put("reminderDaysCsv", item.reminderDaysCsv)
    }

    private fun sessionsJson(items: List<WorkoutSessionEntity>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("planDayId", item.planDayId)
                put("cycle", item.cycle)
                put("week", item.week)
                put("dayIndex", item.dayIndex)
                put("letter", item.letter)
                put("title", item.title)
                put("status", item.status)
                put("startedAt", item.startedAt)
                put("completedAt", item.completedAt)
                put("durationSeconds", item.durationSeconds)
                put("setsCompleted", item.setsCompleted)
                put("setsTotal", item.setsTotal)
                put("notes", item.notes)
                if (item.perceivedEffort != null) put("perceivedEffort", item.perceivedEffort)
            })
        }
        return array
    }

    private fun setRecordsJson(items: List<SetRecordEntity>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("sessionId", item.sessionId)
                put("exerciseId", item.exerciseId)
                put("exerciseName", item.exerciseName)
                put("setNumber", item.setNumber)
                put("weightKg", item.weightKg)
                put("reps", item.reps)
                if (item.rpe != null) put("rpe", item.rpe)
                put("setType", item.setType)
                put("notes", item.notes)
                put("completedAt", item.completedAt)
            })
        }
        return array
    }

    private fun profileJson(item: UserProfileEntity): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("goal", item.goal)
        put("level", item.level)
        put("daysPerWeek", item.daysPerWeek)
        put("durationMinutes", item.durationMinutes)
        put("equipmentCsv", item.equipmentCsv)
        put("injuriesCsv", item.injuriesCsv)
        put("focusCsv", item.focusCsv)
        put("heightCm", item.heightCm)
        put("weightKg", item.weightKg)
        put("unit", item.unit)
    }

    private fun cardioJson(items: List<CardioSessionEntity>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("activity", item.activity)
                put("performedAt", item.performedAt)
                put("durationSeconds", item.durationSeconds)
                put("distanceMeters", item.distanceMeters)
                put("inclinePercent", item.inclinePercent)
                put("calories", item.calories)
                put("notes", item.notes)
            })
        }
        return array
    }

    private fun parseCardio(array: JSONArray?): List<CardioSessionEntity> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            CardioSessionEntity(
                id = item.optLong("id"),
                activity = item.optString("activity", "Cardio"),
                performedAt = item.optLong("performedAt", System.currentTimeMillis()),
                durationSeconds = item.optInt("durationSeconds", 60),
                distanceMeters = item.optInt("distanceMeters"),
                inclinePercent = item.optDouble("inclinePercent"),
                calories = item.optInt("calories"),
                notes = item.optString("notes")
            )
        }
    }

    private fun parseExercises(array: JSONArray?): List<ExerciseEntity> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            ExerciseEntity(
                id = item.optLong("id"),
                slug = item.optString("slug"),
                name = item.optString("name"),
                muscleGroup = item.optString("muscleGroup"),
                bodyPart = item.optString("bodyPart"),
                category = item.optString("category"),
                equipment = item.optString("equipment"),
                level = item.optString("level", "beginner"),
                measureMode = item.optString("measureMode", "reps_weight"),
                instructions = item.optString("instructions"),
                tips = item.optString("tips"),
                primaryMuscles = item.optString("primaryMuscles"),
                secondaryMuscles = item.optString("secondaryMuscles"),
                imageUrl = item.optNullableString("imageUrl"),
                videoUrl = item.optNullableString("videoUrl"),
                imageFile = item.optNullableString("imageFile"),
                videoFile = item.optNullableString("videoFile"),
                localImageName = item.optNullableString("localImageName"),
                isCardio = item.optBoolean("isCardio"),
                isPlanEligible = item.optBoolean("isPlanEligible"),
                defaultSets = item.optInt("defaultSets", 3),
                defaultReps = item.optString("defaultReps", "10-12"),
                defaultRestSeconds = item.optInt("defaultRestSeconds", 60),
                similarSlugs = item.optString("similarSlugs"),
                sourceDocumentId = item.optNullableString("sourceDocumentId")
            )
        }
    }

    private fun parsePlanDays(array: JSONArray?): List<PlanDayEntity> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            PlanDayEntity(
                id = item.optLong("id"),
                cycle = item.optInt("cycle"),
                dayIndex = item.optInt("dayIndex"),
                letter = item.optString("letter"),
                title = item.optString("title"),
                tip = item.optString("tip"),
                scheduledWeekday = item.optInt("scheduledWeekday"),
                isRest = item.optBoolean("isRest")
            )
        }
    }

    private fun parsePlanExercises(array: JSONArray?): List<PlanExerciseEntity> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            PlanExerciseEntity(
                id = item.optLong("id"),
                planDayId = item.optLong("planDayId"),
                exerciseId = item.optLong("exerciseId"),
                position = item.optInt("position"),
                sets = item.optInt("sets"),
                reps = item.optString("reps"),
                restSeconds = item.optInt("restSeconds", 60),
                warmupSets = item.optInt("warmupSets", 0)
            )
        }
    }

    private fun parseAppState(item: JSONObject): AppStateEntity = AppStateEntity(
        id = item.optInt("id", 1),
        currentWeek = item.optInt("currentWeek", 1),
        cycle = item.optInt("cycle", 1),
        defaultRestSeconds = item.optInt("defaultRestSeconds", 60),
        unit = item.optString("unit", "kg"),
        onboardingDone = item.optBoolean("onboardingDone"),
        daysPerWeek = item.optInt("daysPerWeek", 5),
        remindersEnabled = item.optBoolean("remindersEnabled", false),
        reminderHour = item.optInt("reminderHour", 18),
        reminderMinute = item.optInt("reminderMinute", 0),
        reminderDaysCsv = item.optString("reminderDaysCsv", "1,2,3,4,5")
    )

    private fun parseSessions(array: JSONArray?): List<WorkoutSessionEntity> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            WorkoutSessionEntity(
                id = item.optLong("id"),
                planDayId = item.optLong("planDayId"),
                cycle = item.optInt("cycle"),
                week = item.optInt("week"),
                dayIndex = item.optInt("dayIndex"),
                letter = item.optString("letter"),
                title = item.optString("title"),
                status = item.optString("status", "completed"),
                startedAt = item.optLong("startedAt"),
                completedAt = item.optLong("completedAt"),
                durationSeconds = item.optInt("durationSeconds"),
                setsCompleted = item.optInt("setsCompleted"),
                setsTotal = item.optInt("setsTotal"),
                notes = item.optString("notes"),
                perceivedEffort = if (item.has("perceivedEffort") && !item.isNull("perceivedEffort")) {
                    item.optInt("perceivedEffort")
                } else {
                    null
                }
            )
        }
    }

    private fun parseSetRecords(array: JSONArray?): List<SetRecordEntity> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            SetRecordEntity(
                id = item.optLong("id"),
                sessionId = item.optLong("sessionId"),
                exerciseId = item.optLong("exerciseId"),
                exerciseName = item.optString("exerciseName"),
                setNumber = item.optInt("setNumber"),
                weightKg = item.optDouble("weightKg"),
                reps = item.optInt("reps"),
                rpe = if (item.has("rpe") && !item.isNull("rpe")) item.optDouble("rpe") else null,
                setType = item.optString("setType", "normal"),
                notes = item.optString("notes"),
                completedAt = item.optLong("completedAt")
            )
        }
    }

    private fun parseFavorites(array: JSONArray?): List<FavoriteExerciseEntity> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { index ->
            FavoriteExerciseEntity(array.getLong(index))
        }
    }

    private fun parseProfile(item: JSONObject): UserProfileEntity = UserProfileEntity(
        id = item.optInt("id", 1),
        goal = item.optString("goal", "hipertrofia"),
        level = item.optString("level", "beginner"),
        daysPerWeek = item.optInt("daysPerWeek", 5),
        durationMinutes = item.optInt("durationMinutes", 60),
        equipmentCsv = item.optString("equipmentCsv"),
        injuriesCsv = item.optString("injuriesCsv"),
        focusCsv = item.optString("focusCsv"),
        heightCm = item.optInt("heightCm"),
        weightKg = item.optDouble("weightKg"),
        unit = item.optString("unit", "kg")
    )

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key).trim()
        return value.takeIf { it.isNotEmpty() && it != "null" }
    }
}

private suspend fun AppDatabase.querySetRecords(): List<SetRecordEntity> {
    val sessions = sessionDao().getAll()
    val result = ArrayList<SetRecordEntity>()
    sessions.forEach { result.addAll(sessionDao().getSetsForSession(it.id)) }
    return result
}
