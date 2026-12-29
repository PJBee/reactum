package app.pjb.reactum.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 → v2 (smart tags): adds [ImageEntity.isAnimated] and the `smart_tags` table seeded with
 * the built-in GIF smart tag. Legacy rows get isAnimated = 0; the startup backfill decodes them
 * afterwards (SQL cannot inspect image content).
 */
val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE images ADD COLUMN isAnimated INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `smart_tags` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`predicate` TEXT NOT NULL, " +
                    "`params` TEXT NOT NULL)",
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_smart_tags_name` ON `smart_tags` (`name`)")
            db.execSQL("INSERT INTO smart_tags (name, predicate, params) VALUES ('GIF', 'ANIMATED', '{}')")
        }
    }

/**
 * v2 → v3 (settled tag-manager spec, planning/tag-design-2026-12-27.md): adds `tags.sortOrder`
 * so manual order is the user's (drag in the tag manager; chip rows follow). Legacy rows
 * backfill to their alphabetical rank (BINARY collation — the same order the old
 * `ORDER BY name` listing and Kotlin's case-sensitive sort produced), so an upgrade never
 * reshuffles a library that was never reordered.
 */
val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tags ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            // Rank each tag by its alphabetical position: 1-based rank = number of names
            // that sort at or before it (COUNT over the <= self-join).
            db.execSQL(
                "UPDATE tags SET sortOrder = " +
                    "(SELECT COUNT(*) FROM tags AS t2 WHERE t2.name <= tags.name)",
            )
        }
    }

/**
 * v3 → v4 (per-smart-tag keyboard visibility, settled spec 2026-12-27): adds
 * `smart_tags.hiddenOnKeyboard` (0 = visible). Existing smart tags — including the
 * built-in GIF — default to visible, so an upgrade never changes what the keyboard shows.
 */
val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE smart_tags ADD COLUMN hiddenOnKeyboard INTEGER NOT NULL DEFAULT 0")
        }
    }

/**
 * v4 → v5 (library backup / import dedupe): adds nullable `images.contentHash` (SHA-256 hex of
 * the image bytes) with a lookup index. NOT unique: pre-existing duplicate rows are left
 * untouched by design; the one-time startup backfill fills hashes for existing files.
 */
val MIGRATION_4_5 =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE images ADD COLUMN contentHash TEXT")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_images_contentHash` ON `images` (`contentHash`)")
        }
    }
