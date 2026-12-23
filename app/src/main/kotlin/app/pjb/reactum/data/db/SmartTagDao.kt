package app.pjb.reactum.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SmartTagDao {
    /** IGNORE on duplicate name (UNIQUE): seeding is idempotent. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: SmartTagEntity): Long

    @Query("SELECT * FROM smart_tags WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): SmartTagEntity?

    @Query("SELECT * FROM smart_tags ORDER BY name ASC")
    fun observeAll(): Flow<List<SmartTagEntity>>
}
