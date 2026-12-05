package com.pessoal.forja.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ExerciseEntity::class,
        PlanDayEntity::class,
        PlanExerciseEntity::class,
        AppStateEntity::class,
        WorkoutSessionEntity::class,
        SetRecordEntity::class,
        FavoriteExerciseEntity::class,
        UserProfileEntity::class,
        StretchEntity::class,
        StretchRoutineEntity::class,
        StretchSessionEntity::class,
        CardioSessionEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun planDao(): PlanDao
    abstract fun stateDao(): AppStateDao
    abstract fun sessionDao(): SessionDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun stretchDao(): StretchDao
    abstract fun cardioDao(): CardioDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN slug TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN bodyPart TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN category TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN level TEXT NOT NULL DEFAULT 'beginner'")
                db.execSQL("ALTER TABLE exercises ADD COLUMN measureMode TEXT NOT NULL DEFAULT 'reps_weight'")
                db.execSQL("ALTER TABLE exercises ADD COLUMN instructions TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN tips TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN primaryMuscles TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN secondaryMuscles TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN imageUrl TEXT")
                db.execSQL("ALTER TABLE exercises ADD COLUMN videoUrl TEXT")
                db.execSQL("ALTER TABLE exercises ADD COLUMN imageFile TEXT")
                db.execSQL("ALTER TABLE exercises ADD COLUMN videoFile TEXT")
                db.execSQL("ALTER TABLE exercises ADD COLUMN localImageName TEXT")
                db.execSQL("ALTER TABLE exercises ADD COLUMN isPlanEligible INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercises ADD COLUMN defaultRestSeconds INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE exercises ADD COLUMN similarSlugs TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN sourceDocumentId TEXT")
                db.execSQL("UPDATE exercises SET slug = 'legacy-' || id WHERE slug = ''")
                db.execSQL("UPDATE exercises SET localImageName = name WHERE localImageName IS NULL")
                db.execSQL("UPDATE exercises SET isPlanEligible = 1")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_exercises_slug ON exercises(slug)")

                db.execSQL("ALTER TABLE plan_days ADD COLUMN scheduledWeekday INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE plan_days ADD COLUMN isRest INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE plan_exercises ADD COLUMN restSeconds INTEGER NOT NULL DEFAULT 60")

                db.execSQL("ALTER TABLE app_state ADD COLUMN defaultRestSeconds INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE app_state ADD COLUMN unit TEXT NOT NULL DEFAULT 'kg'")
                db.execSQL("ALTER TABLE app_state ADD COLUMN onboardingDone INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_state ADD COLUMN daysPerWeek INTEGER NOT NULL DEFAULT 5")

                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN planDayId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN status TEXT NOT NULL DEFAULT 'completed'")
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN startedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN perceivedEffort INTEGER")

                db.execSQL("ALTER TABLE set_records ADD COLUMN exerciseId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE set_records ADD COLUMN weightKg REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE set_records ADD COLUMN reps INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE set_records ADD COLUMN rpe REAL")
                db.execSQL("ALTER TABLE set_records ADD COLUMN setType TEXT NOT NULL DEFAULT 'normal'")
                db.execSQL("ALTER TABLE set_records ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE set_records ADD COLUMN completedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_set_records_sessionId ON set_records(sessionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_set_records_exerciseId ON set_records(exerciseId)")

                db.execSQL("CREATE TABLE IF NOT EXISTS favorite_exercises (exerciseId INTEGER NOT NULL, PRIMARY KEY(exerciseId))")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS user_profile (" +
                        "id INTEGER NOT NULL, goal TEXT NOT NULL, level TEXT NOT NULL, " +
                        "daysPerWeek INTEGER NOT NULL, durationMinutes INTEGER NOT NULL, " +
                        "equipmentCsv TEXT NOT NULL, injuriesCsv TEXT NOT NULL, focusCsv TEXT NOT NULL, " +
                        "heightCm INTEGER NOT NULL, weightKg REAL NOT NULL, unit TEXT NOT NULL, " +
                        "PRIMARY KEY(id))"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS stretches (" +
                        "id INTEGER NOT NULL, slug TEXT NOT NULL, name TEXT NOT NULL, " +
                        "nameEn TEXT NOT NULL, area TEXT NOT NULL, areaKey TEXT NOT NULL, " +
                        "kind TEXT NOT NULL DEFAULT 'static', tips TEXT NOT NULL DEFAULT '', " +
                        "modifications TEXT NOT NULL DEFAULT '', PRIMARY KEY(id))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS stretch_routines (" +
                        "id TEXT NOT NULL, title TEXT NOT NULL, titleEn TEXT NOT NULL DEFAULT '', " +
                        "description TEXT NOT NULL DEFAULT '', area TEXT NOT NULL, areaKey TEXT NOT NULL, " +
                        "holdSeconds INTEGER NOT NULL DEFAULT 30, stretchIds TEXT NOT NULL DEFAULT '', " +
                        "isCustom INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(id))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS stretch_sessions (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, routineId TEXT NOT NULL, " +
                        "title TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'completed', " +
                        "startedAt INTEGER NOT NULL, completedAt INTEGER NOT NULL DEFAULT 0, " +
                        "totalStretches INTEGER NOT NULL DEFAULT 0, completedStretches INTEGER NOT NULL DEFAULT 0)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stretches ADD COLUMN instructions TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stretches ADD COLUMN bendId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stretches ADD COLUMN imageAsset TEXT")
                db.execSQL("ALTER TABLE stretches ADD COLUMN videoAsset TEXT")
                db.execSQL("ALTER TABLE stretch_routines ADD COLUMN stepsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS cardio_sessions (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "activity TEXT NOT NULL, performedAt INTEGER NOT NULL, " +
                        "durationSeconds INTEGER NOT NULL, distanceMeters INTEGER NOT NULL DEFAULT 0, " +
                        "inclinePercent REAL NOT NULL DEFAULT 0, calories INTEGER NOT NULL DEFAULT 0, " +
                        "notes TEXT NOT NULL DEFAULT '')"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_state ADD COLUMN remindersEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_state ADD COLUMN reminderHour INTEGER NOT NULL DEFAULT 18")
                db.execSQL("ALTER TABLE app_state ADD COLUMN reminderMinute INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_state ADD COLUMN reminderDaysCsv TEXT NOT NULL DEFAULT '1,2,3,4,5'")
            }
        }

        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plan_exercises ADD COLUMN warmupSets INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "forja.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
