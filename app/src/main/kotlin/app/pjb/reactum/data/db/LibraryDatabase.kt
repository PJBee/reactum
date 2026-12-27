package app.pjb.reactum.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ImageEntity::class, TagEntity::class, ImageTagCrossRef::class, SmartTagEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun imageDao(): ImageDao

    abstract fun tagDao(): TagDao

    abstract fun smartTagDao(): SmartTagDao
}
