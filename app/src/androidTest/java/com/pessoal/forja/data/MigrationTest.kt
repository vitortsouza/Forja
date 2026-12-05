package com.pessoal.forja.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate6To7AddsWarmupColumn() {
        helper.createDatabase(DB_NAME, 6).close()
        val db = helper.runMigrationsAndValidate(
            DB_NAME,
            7,
            true,
            AppDatabase.MIGRATION_6_7
        )
        db.query("SELECT warmupSets FROM plan_exercises LIMIT 0").use { cursor ->
            assertEquals(1, cursor.columnCount)
        }
    }

    private companion object {
        const val DB_NAME = "forja-migration-test.db"
    }
}
