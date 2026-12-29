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

    /** Case-insensitive lookup: manual creation/rename rejects reserved smart names
     * regardless of case (settled tag-manager spec). */
    @Query("SELECT * FROM smart_tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): SmartTagEntity?

    @Query("SELECT * FROM smart_tags ORDER BY name ASC")
    fun observeAll(): Flow<List<SmartTagEntity>>

    /** All smart tags (backup export snapshot). */
    @Query("SELECT * FROM smart_tags ORDER BY name ASC")
    suspend fun getAll(): List<SmartTagEntity>

    /** Per-tag keyboard-visibility toggle (settled spec 2026-12-27). [observeAll] already
     * emits every row, so the tag manager, preview, and provider pick the change up live. */
    @Query("UPDATE smart_tags SET hiddenOnKeyboard = :hidden WHERE name = :name")
    suspend fun setHiddenOnKeyboard(
        name: String,
        hidden: Boolean,
    )

    /**
     * Per-smart-tag count of matching images, evaluated with the SAME predicate CASE the
     * provider's smartTagsCsv subselect uses ([ImageDao.pageWithSmartTags]). Criteria live in
     * one SQL expression, so a new predicate extends the CASE here too — no Kotlin-side
     * criteria duplication. Used to hide smart tags that currently match nothing.
     */
    @Query(
        "SELECT st.name AS name, " +
            "(SELECT COUNT(*) FROM images " +
            "WHERE CASE st.predicate WHEN 'ANIMATED' THEN images.isAnimated = 1 ELSE 0 END) AS matchCount " +
            "FROM smart_tags st",
    )
    fun observeMatchCounts(): Flow<List<SmartTagMatchCount>>
}

/** Query result: one smart tag's name + how many images currently match its predicate. */
data class SmartTagMatchCount(
    val name: String,
    val matchCount: Int,
)
