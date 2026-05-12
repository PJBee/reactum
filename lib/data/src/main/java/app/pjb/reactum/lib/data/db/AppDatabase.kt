package app.pjb.reactum.lib.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import app.pjb.reactum.lib.data.dao.ImageDao
import app.pjb.reactum.lib.data.dao.TagDao
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageTagCrossRef
import app.pjb.reactum.lib.data.entity.Tag

@Database(
    entities = [Image::class, Tag::class, ImageTagCrossRef::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun imageDao(): ImageDao
    abstract fun tagDao(): TagDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun build(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "reactum_database",
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
