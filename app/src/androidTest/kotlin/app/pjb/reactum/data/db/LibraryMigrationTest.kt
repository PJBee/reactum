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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Base64
import java.util.UUID

/**
 * v1 → v2 upgrade test: builds a real v1 file database (DDL + identity hash from the exported
 * 1.json schema), opens it through Room with [MIGRATION_1_2], and asserts the migration plus
 * the [LibraryStartup] backfill over real image files.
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
                    .addMigrations(MIGRATION_1_2)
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
