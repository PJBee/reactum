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
