package app.pjb.reactum.data.db

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.LibraryStartup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID

/**
 * Upgrade tests: build real older-schema file databases (DDL + identity hash from the exported
 * 1.json / 2.json schemas), open them through Room with the migrations, and assert the
 * transformations plus the [LibraryStartup] backfill over real image files.
 */
@RunWith(AndroidJUnit4::class)
class LibraryMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun v1MigratesToV2AndBackfillDecodesLegacyRows() =
        runBlocking {
            val dbName = "migration-test-${UUID.randomUUID()}"
            createV1Database(
                dbName,
                legacyRows =
                    listOf(
                        Triple("legacy.gif", "images/legacy.gif", "image/gif"),
                        Triple("legacy.png", "images/legacy.png", "image/png"),
                    ),
            )
            val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
            File(imagesDir, "legacy.gif")
                .writeBytes(Base64.getDecoder().decode(UiTestFixtures.TEST_GIF_ANIMATED_BASE64))
            File(imagesDir, "legacy.png")
                .writeBytes(Base64.getDecoder().decode(UiTestFixtures.TEST_PNG_BASE64))

            val db =
                Room
                    .databaseBuilder(context, LibraryDatabase::class.java, dbName)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()

            // Migration: built-in GIF smart tag seeded; legacy rows default to isAnimated = 0.
            assertEquals("GIF", db.smartTagDao().getByName("GIF")?.name)
            val before =
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .associateBy { it.image.name }
            assertFalse(before.getValue("legacy.gif").image.isAnimated)

            // Backfill: one decode pass over legacy rows.
            LibraryStartup(context, db.smartTagDao(), db.imageDao(), "prefs-$dbName").run()

            val after =
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .associateBy { it.image.name }
            assertTrue(after.getValue("legacy.gif").image.isAnimated)
            assertFalse(after.getValue("legacy.png").image.isAnimated)

            // After the pass, later startups do no work: unknown rows stay untouched.
            val lateId =
                db
                    .imageDao()
                    .insert(
                        ImageEntity(
                            name = "late.gif",
                            relPath = "images/legacy.gif",
                            mimeType = "image/gif",
                            widthPx = 2,
                            heightPx = 2,
                            sizeBytes = 1L,
                            position = 3,
                            createdAt = 0L,
                            updatedAt = 0L,
                        ),
                    )
            LibraryStartup(context, db.smartTagDao(), db.imageDao(), "prefs-$dbName").run()
            assertFalse(db.imageDao().getById(lateId)!!.isAnimated)
            db.close()
        }

    /**
     * Settled tag-manager spec (v2 → v3): `tags.sortOrder` backfills to the ALPHABETICAL rank
     * the old `ORDER BY name` listing produced, so an upgrade never reshuffles a library that
     * was never reordered — and the new column is queryable through the DAO.
     */
    @Test
    fun v2MigratesToV3BackfillingAlphabeticalSortOrder() =
        runBlocking {
            val dbName = "migration23-test-${UUID.randomUUID()}"
            createV2Database(
                dbName,
                legacyTags = listOf("zeta", "alpha", "Beta"),
            )
            val db =
                Room
                    .databaseBuilder(context, LibraryDatabase::class.java, dbName)
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()

            val tags = db.tagDao().observeAll().first()
            // BINARY-collation ranks: uppercase sorts before lowercase (SQLite default).
            assertEquals(listOf("Beta", "alpha", "zeta"), tags.map { it.name })
            assertEquals(listOf(1, 2, 3), tags.map { it.sortOrder })
            db.close()
        }

    /**
     * Per-smart-tag keyboard visibility (v3 → v4, settled spec 2026-12-27): a v3 file with
     * the built-in GIF smart tag upgrades with `hiddenOnKeyboard = 0` — an upgrade never
     * changes what the keyboard shows.
     */
    @Test
    fun v3MigratesToV4KeepingSmartTagsVisible() =
        runBlocking {
            val dbName = "migration34-test-${UUID.randomUUID()}"
            createV3Database(dbName, smartTagNames = listOf("GIF"))
            val db =
                Room
                    .databaseBuilder(context, LibraryDatabase::class.java, dbName)
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                    .build()

            val gif = db.smartTagDao().getByName("GIF")
            assertNotNull(gif)
            assertFalse("existing smart tags must stay visible on upgrade", gif!!.hiddenOnKeyboard)
            // The new column is queryable and toggleable through the DAO.
            db.smartTagDao().setHiddenOnKeyboard("GIF", true)
            assertTrue(db.smartTagDao().getByName("GIF")!!.hiddenOnKeyboard)
            db.close()
        }

    /**
     * Library backup / import dedupe (v4 → v5): `images.contentHash` arrives nullable — the
     * startup backfill fills it afterwards; migration never guesses hashes.
     */
    @Test
    fun v4MigratesToV5AddsNullContentHashColumn() =
        runBlocking {
            val dbName = "migration45-test-${UUID.randomUUID()}"
            createV4Database(
                dbName,
                legacyRows = listOf(Triple("legacy.png", "images/legacy.png", "image/png")),
            )
            val db =
                Room
                    .databaseBuilder(context, LibraryDatabase::class.java, dbName)
                    .addMigrations(MIGRATION_4_5)
                    .build()

            val rows = db.imageDao().observeAll().first()
            assertEquals(1, rows.size)
            assertNull("v4 rows must start with a null contentHash", rows[0].image.contentHash)
            db.close()
        }

    /**
     * One-time content-hash backfill (same flag pattern as the animation backfill): readable
     * files get their SHA-256 hex; missing/unreadable rows stay null (excluded from dedupe);
     * the flag makes later startups a no-op, so rows created after the pass stay null.
     */
    @Test
    fun contentHashBackfillHashesReadableFilesOnce() =
        runBlocking {
            val dbName = "hashbackfill-test-${UUID.randomUUID()}"
            val db =
                Room
                    .inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            val pngBytes = Base64.getDecoder().decode(UiTestFixtures.TEST_PNG_BASE64)
            // Expected digest computed the same way production does it: SHA-256 hex of the bytes.
            val expectedHash =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(pngBytes)
                    .joinToString("") { "%02x".format(it) }
            val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
            File(imagesDir, "hashed.png").writeBytes(pngBytes)

            val readableId =
                db
                    .imageDao()
                    .insert(
                        ImageEntity(
                            name = "readable",
                            relPath = "images/hashed.png",
                            mimeType = "image/png",
                            widthPx = 1,
                            heightPx = 1,
                            sizeBytes = pngBytes.size.toLong(),
                            position = 1,
                            createdAt = 0L,
                            updatedAt = 0L,
                        ),
                    )
            val missingId =
                db
                    .imageDao()
                    .insert(
                        ImageEntity(
                            name = "missing",
                            relPath = "images/no-such-file.png",
                            mimeType = "image/png",
                            widthPx = 1,
                            heightPx = 1,
                            sizeBytes = 1L,
                            position = 2,
                            createdAt = 0L,
                            updatedAt = 0L,
                        ),
                    )

            LibraryStartup(context, db.smartTagDao(), db.imageDao(), "prefs-$dbName").run()

            assertEquals(expectedHash, db.imageDao().getById(readableId)?.contentHash)
            assertNull("unreadable/missing files stay null", db.imageDao().getById(missingId)?.contentHash)

            // After the pass, later startups do no work: a row inserted after the flag stays null.
            val lateId =
                db
                    .imageDao()
                    .insert(
                        ImageEntity(
                            name = "late",
                            relPath = "images/hashed.png",
                            mimeType = "image/png",
                            widthPx = 1,
                            heightPx = 1,
                            sizeBytes = pngBytes.size.toLong(),
                            position = 3,
                            createdAt = 0L,
                            updatedAt = 0L,
                        ),
                    )
            LibraryStartup(context, db.smartTagDao(), db.imageDao(), "prefs-$dbName").run()
            assertNull(db.imageDao().getById(lateId)?.contentHash)
            db.close()
        }

    @Test
    fun freshInstallSeedsBuiltInSmartTagOnStartup() =
        runBlocking {
            val db =
                Room
                    .inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            assertEquals(
                0,
                db
                    .smartTagDao()
                    .observeAll()
                    .first()
                    .size,
            )

            LibraryStartup(context, db.smartTagDao(), db.imageDao(), "prefs-fresh-${UUID.randomUUID()}").run()

            val gif = db.smartTagDao().getByName("GIF")
            assertNotNull(gif)
            assertEquals("ANIMATED", gif!!.predicate)
            assertEquals("{}", gif.params)
            db.close()
        }

    /** Creates a v4-schema file database: DDL + identity hash mirror the exported 4.json. */
    private fun createV4Database(
        name: String,
        legacyRows: List<Triple<String, String, String>>,
    ) {
        context.deleteDatabase(name)
        SQLiteDatabase
            .openDatabase(
                context.getDatabasePath(name).absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY,
            ).use { db ->
                V4_SCHEMA.forEach(db::execSQL)
                legacyRows.forEach { (imageName, relPath, mimeType) ->
                    db.execSQL(
                        "INSERT INTO images (name, relPath, mimeType, widthPx, heightPx, " +
                            "sizeBytes, position, createdAt, updatedAt, isAnimated) " +
                            "VALUES ('$imageName', '$relPath', '$mimeType', 2, 2, 1, 1, 0, 0, 0)",
                    )
                }
                db.version = 4
            }
    }

    /** Creates a v3-schema file database: DDL + identity hash mirror the exported 3.json. */
    private fun createV3Database(
        name: String,
        smartTagNames: List<String>,
    ) {
        context.deleteDatabase(name)
        SQLiteDatabase
            .openDatabase(
                context.getDatabasePath(name).absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY,
            ).use { db ->
                V3_SCHEMA.forEach(db::execSQL)
                smartTagNames.forEach { tagName ->
                    db.execSQL("INSERT INTO smart_tags (name, predicate, params) VALUES ('$tagName', 'ANIMATED', '{}')")
                }
                db.version = 3
            }
    }

    /** Creates a v2-schema file database: DDL + identity hash mirror the exported 2.json. */
    private fun createV2Database(
        name: String,
        legacyTags: List<String>,
    ) {
        context.deleteDatabase(name)
        SQLiteDatabase
            .openDatabase(
                context.getDatabasePath(name).absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY,
            ).use { db ->
                V2_SCHEMA.forEach(db::execSQL)
                legacyTags.forEach { tagName ->
                    db.execSQL("INSERT INTO tags (name) VALUES ('$tagName')")
                }
                db.version = 2
            }
    }

    /** Creates a v1-schema file database: DDL + identity hash mirror the exported 1.json. */
    private fun createV1Database(
        name: String,
        legacyRows: List<Triple<String, String, String>>,
    ) {
        context.deleteDatabase(name)
        SQLiteDatabase
            .openDatabase(
                context.getDatabasePath(name).absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY,
            ).use { db ->
                V1_SCHEMA.forEach(db::execSQL)
                legacyRows.forEach { (imageName, relPath, mimeType) ->
                    db.execSQL(
                        "INSERT INTO images (name, relPath, mimeType, widthPx, heightPx, " +
                            "sizeBytes, position, createdAt, updatedAt) " +
                            "VALUES ('$imageName', '$relPath', '$mimeType', 2, 2, 1, 1, 0, 0)",
                    )
                }
                db.version = 1
            }
    }

    private companion object {
        const val V1_IDENTITY_HASH = "cc039144d3ea6ef78094d96ef5b31de2"

        /** 2.json identity hash: the v2 database the migration test upgrades from. */
        const val V2_IDENTITY_HASH = "d31f98818a5e0ab387c424c23d47dc96"

        /** 3.json identity hash: the v3 database the migration test upgrades from. */
        const val V3_IDENTITY_HASH = "cdabc684dd9a19b8bc16c0007058e683"

        /** 4.json identity hash: the v4 database the migration test upgrades from. */
        const val V4_IDENTITY_HASH = "93a05f34d3aeb1dd7601de9345cd901f"

        val V4_SCHEMA =
            listOf(
                "CREATE TABLE IF NOT EXISTS `images` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `relPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `widthPx` INTEGER, " +
                    "`heightPx` INTEGER, `sizeBytes` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isAnimated` INTEGER NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS `tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)",
                "CREATE TABLE IF NOT EXISTS `image_tags` (`imageId` INTEGER NOT NULL, `tagId` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`imageId`, `tagId`), " +
                    "FOREIGN KEY(`imageId`) REFERENCES `images`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                    "FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX IF NOT EXISTS `index_image_tags_imageId` ON `image_tags` (`imageId`)",
                "CREATE INDEX IF NOT EXISTS `index_image_tags_tagId` ON `image_tags` (`tagId`)",
                "CREATE TABLE IF NOT EXISTS `smart_tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `predicate` TEXT NOT NULL, `params` TEXT NOT NULL, " +
                    "`hiddenOnKeyboard` INTEGER NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_smart_tags_name` ON `smart_tags` (`name`)",
                "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)",
                "INSERT INTO room_master_table (id, identity_hash) VALUES (42, '$V4_IDENTITY_HASH')",
            )

        val V3_SCHEMA =
            listOf(
                "CREATE TABLE IF NOT EXISTS `images` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `relPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `widthPx` INTEGER, " +
                    "`heightPx` INTEGER, `sizeBytes` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isAnimated` INTEGER NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS `tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)",
                "CREATE TABLE IF NOT EXISTS `image_tags` (`imageId` INTEGER NOT NULL, `tagId` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`imageId`, `tagId`), " +
                    "FOREIGN KEY(`imageId`) REFERENCES `images`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                    "FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX IF NOT EXISTS `index_image_tags_imageId` ON `image_tags` (`imageId`)",
                "CREATE INDEX IF NOT EXISTS `index_image_tags_tagId` ON `image_tags` (`tagId`)",
                "CREATE TABLE IF NOT EXISTS `smart_tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `predicate` TEXT NOT NULL, `params` TEXT NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_smart_tags_name` ON `smart_tags` (`name`)",
                "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)",
                "INSERT INTO room_master_table (id, identity_hash) VALUES (42, '$V3_IDENTITY_HASH')",
            )

        val V2_SCHEMA =
            listOf(
                "CREATE TABLE IF NOT EXISTS `images` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `relPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `widthPx` INTEGER, " +
                    "`heightPx` INTEGER, `sizeBytes` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isAnimated` INTEGER NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS `tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)",
                "CREATE TABLE IF NOT EXISTS `image_tags` (`imageId` INTEGER NOT NULL, `tagId` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`imageId`, `tagId`), " +
                    "FOREIGN KEY(`imageId`) REFERENCES `images`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                    "FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX IF NOT EXISTS `index_image_tags_imageId` ON `image_tags` (`imageId`)",
                "CREATE INDEX IF NOT EXISTS `index_image_tags_tagId` ON `image_tags` (`tagId`)",
                "CREATE TABLE IF NOT EXISTS `smart_tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `predicate` TEXT NOT NULL, `params` TEXT NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_smart_tags_name` ON `smart_tags` (`name`)",
                "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)",
                "INSERT INTO room_master_table (id, identity_hash) VALUES (42, '$V2_IDENTITY_HASH')",
            )

        val V1_SCHEMA =
            listOf(
                "CREATE TABLE IF NOT EXISTS `images` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `relPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `widthPx` INTEGER, " +
                    "`heightPx` INTEGER, `sizeBytes` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                "CREATE TABLE IF NOT EXISTS `tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)",
                "CREATE TABLE IF NOT EXISTS `image_tags` (`imageId` INTEGER NOT NULL, `tagId` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`imageId`, `tagId`), " +
                    "FOREIGN KEY(`imageId`) REFERENCES `images`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                    "FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX IF NOT EXISTS `index_image_tags_imageId` ON `image_tags` (`imageId`)",
                "CREATE INDEX IF NOT EXISTS `index_image_tags_tagId` ON `image_tags` (`tagId`)",
                "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)",
                "INSERT INTO room_master_table (id, identity_hash) VALUES (42, '$V1_IDENTITY_HASH')",
            )
    }
}
