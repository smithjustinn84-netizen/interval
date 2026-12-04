package dev.justinsmith.interval.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A database left at an earlier version opens at the current one with its rows intact. The old schemas are
 * written out here as the builds of the time left them, so the test keeps working as later versions come.
 */
class AppMigrationTest {
    private val file = File.createTempFile("interval-migration", ".db").apply { delete() }

    @AfterTest
    fun cleanUp() {
        File(file.parentFile, file.name + "-wal").delete()
        File(file.parentFile, file.name + "-shm").delete()
        file.delete()
    }

    /** Version 2 as [tables] lay it out, with a saved preset and a finished workout. */
    private fun writeVersion2(tables: List<String>) {
        BundledSQLiteDriver().open(file.absolutePath).apply {
            tables.forEach { execSQL(it) }
            execSQL(
                "INSERT INTO preset (id, name, prep_seconds, work_seconds, rest_seconds, rounds) " +
                    "VALUES (1, 'Mine', 10, 30, 15, 8)",
            )
            execSQL(
                "INSERT INTO history (id, finished_at, prep_seconds, work_seconds, rest_seconds, rounds, " +
                    "elapsed_seconds, ended_early, work_active_seconds) VALUES (1, 1000, 10, 30, 15, 8, 370, 0, 240)",
            )
            execSQL("PRAGMA user_version = 2")
            close()
        }
    }

    private fun open(): AppDatabase = Room.databaseBuilder<AppDatabase>(name = file.absolutePath).buildAppDatabase()

    private fun opensWithRowsKept() = runBlocking {
        val database = open()
        try {
            val preset = database.presetDao().all().single()
            assertEquals(PresetEntity(1, "Mine", 10, 30, 15, 8, activity = null), preset)
            val workout = database.historyDao().all().single()
            assertEquals(1000L, workout.finishedAtEpochMillis)
            assertEquals(240, workout.workActiveSeconds)
            assertNull(workout.activity)
            assertEquals(0, workout.warmUpSeconds)
            assertEquals(0, workout.coolDownSeconds)
            assertNull(workout.startedAtEpochMillis)
            assertNull(workout.averageBpm)
            // A heart rate found later is kept on the row, and only the first.
            database.historyDao().keepHeartRateOf(workout.id, 140, 170, 2000)
            database.historyDao().keepHeartRateOf(workout.id, 100, 120, 3000)
            assertEquals(140 to 170, database.historyDao().all().single().let { it.averageBpm to it.peakBpm })
            // Version 16's snatch count starts empty on an old row and takes one.
            assertNull(workout.snatchesPerSet)
            database.historyDao().countSnatchesOf(workout.id, 8, 16.0, 4000)
            assertEquals(8 to 16.0, database.historyDao().all().single().let { it.snatchesPerSet to it.snatchBellKg })
            val added = PresetEntity(0, "Rowing", 5, 60, 30, 4, activity = "Rowing")
            val id = database.presetDao().insert(added)
            assertEquals(added.copy(id = id), database.presetDao().all().last())
            // Version 14's table of the user's flows is there, empty, and takes one.
            assertEquals(emptyList(), database.flowDao().all())
            val flow = FlowEntity(name = "Mine", use = "After", moves = "[{\"name\":\"Plank\",\"seconds\":30}]")
            val flowId = database.flowDao().insert(flow)
            assertEquals(listOf(flow.copy(id = flowId)), database.flowDao().all())
        } finally {
            database.close()
        }
    }

    @Test
    fun `version 2 without activity opens at the current version with its rows kept`() {
        writeVersion2(VERSION_2_BEFORE_ACTIVITY)
        opensWithRowsKept()
    }

    @Test
    fun `version 2 as its schema has it opens at the current version with its rows kept`() {
        writeVersion2(VERSION_2)
        opensWithRowsKept()
    }

    @Test
    fun `a class kept at version 20 opens with its rounds found afresh`() = runBlocking {
        writeVersion20()
        val database = open()
        try {
            val row = database.sportClassDao().find(startedAt = 5_000)
            assertEquals("bjj" to "{\"bpm\":[120]}", row?.sport to row?.samples)
            assertNull(row?.rounds)
            database.sportClassDao().keepRounds(startedAt = 5_000, rounds = "[]")
            assertEquals("[]", database.sportClassDao().find(startedAt = 5_000)?.rounds)
        } finally {
            database.close()
        }
    }

    /** Version 20 as `schemas/…/20.json` lays it out, every table and index, with a class kept. */
    private fun writeVersion20() {
        val schema = File(projectRoot(), "interval/interval-data/schemas/${AppDatabase::class.qualifiedName}/20.json")
        val database = Json.parseToJsonElement(schema.readText()).jsonObject.getValue("database").jsonObject
        BundledSQLiteDriver().open(file.absolutePath).apply {
            database.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
                val table = entity.getValue("tableName").jsonPrimitive.content
                val indices = entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject.getValue("createSql") }
                (listOf(entity.getValue("createSql")) + indices).forEach {
                    execSQL(it.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            database.getValue("setupQueries").jsonArray.forEach { execSQL(it.jsonPrimitive.content) }
            execSQL(
                "INSERT INTO sport_class (id, epoch_day, sport, name, started_at, samples) " +
                    "VALUES (1, 20744, 'bjj', '', 5000, '{\"bpm\":[120]}')",
            )
            execSQL("PRAGMA user_version = 20")
            close()
        }
    }

    private fun projectRoot(): File =
        generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "project.yaml").exists() }

    private companion object {
        /**
         * Version 2 as the first build of 18 October 2026 wrote it (`db61c16`): `work_active_seconds` and no
         * `activity`, which the next build added without a new version. Copied from such a database.
         */
        val VERSION_2_BEFORE_ACTIVITY = listOf(
            "CREATE TABLE `history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`finished_at` INTEGER NOT NULL, `prep_seconds` INTEGER NOT NULL, `work_seconds` INTEGER NOT NULL, " +
                "`rest_seconds` INTEGER NOT NULL, " +
                "`rounds` INTEGER NOT NULL, `elapsed_seconds` INTEGER NOT NULL, `ended_early` INTEGER NOT NULL, " +
                "`work_active_seconds` INTEGER DEFAULT NULL)",
            "CREATE INDEX `index_history_finished_at` ON `history` (`finished_at`)",
            "CREATE TABLE `preset` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`prep_seconds` INTEGER NOT NULL, `work_seconds` INTEGER NOT NULL, `rest_seconds` INTEGER NOT NULL, " +
                "`rounds` INTEGER NOT NULL)",
        )

        /** Version 2 as `schemas/…/2.json` has it. */
        val VERSION_2 = listOf(
            "CREATE TABLE `history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`finished_at` INTEGER NOT NULL, `prep_seconds` INTEGER NOT NULL, `work_seconds` INTEGER NOT NULL, " +
                "`rest_seconds` INTEGER NOT NULL, " +
                "`rounds` INTEGER NOT NULL, `elapsed_seconds` INTEGER NOT NULL, `ended_early` INTEGER NOT NULL, " +
                "`work_active_seconds` INTEGER, `activity` TEXT)",
            "CREATE INDEX `index_history_finished_at` ON `history` (`finished_at`)",
            "CREATE TABLE `preset` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`prep_seconds` INTEGER NOT NULL, `work_seconds` INTEGER NOT NULL, `rest_seconds` INTEGER NOT NULL, " +
                "`rounds` INTEGER NOT NULL, `activity` TEXT)",
        )
    }
}
