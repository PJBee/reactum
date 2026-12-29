package app.pjb.reactum.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "images", indices = [Index("contentHash")])
data class ImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, // editable display name; NOT unique (names may repeat)
    val relPath: String, // relative path inside private storage (filesDir/images/…)
    val mimeType: String,
    val widthPx: Int?,
    val heightPx: Int?,
    val sizeBytes: Long,
    val position: Int, // drag order; globally unique, gap-free after reorder
    val createdAt: Long,
    val updatedAt: Long,
    // Animated GIF/WebP/AVIF; set at import, backfilled for legacy rows (v2).
    @ColumnInfo(defaultValue = "0") val isAnimated: Boolean = false,
    // SHA-256 hex of the stored bytes: dedupe key for imports, integrity field for backups.
    // Nullable until the one-time startup backfill hashes pre-schema-5 files; null rows are
    // excluded from dedupe. Indexed but NOT unique: pre-existing duplicates stay untouched.
    val contentHash: String? = null,
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)],
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, // flat tags; no hierarchy/colors
    // Settled tag-manager spec (planning/tag-design-2026-12-27.md): manual order is the
    // user's — drag in the tag manager renumbers this, and chip rows (library + IME) follow.
    // Legacy rows backfill to alphabetical rank (MIGRATION_2_3); new tags append at max+1.
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "image_tags",
    primaryKeys = ["imageId", "tagId"],
    indices = [Index("imageId"), Index("tagId")],
    foreignKeys = [
        ForeignKey(
            entity = ImageEntity::class,
            parentColumns = ["id"],
            childColumns = ["imageId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ImageTagCrossRef(
    val imageId: Long,
    val tagId: Long,
)

data class ImageEntityWithTags(
    @Embedded val image: ImageEntity,
    val tagsCsv: String?,
) {
    val tags: List<String>
        get() = tagsCsv?.split(TAG_SEPARATOR)?.filter(String::isNotBlank) ?: emptyList()

    companion object {
        const val TAG_SEPARATOR = "\u001F"
    }
}

/** Provider-shaped row: manual tags plus criteria-evaluated smart-tag names (design decision 8). */
data class ImageEntityWithSmartTags(
    @Embedded val image: ImageEntity,
    val tagsCsv: String?,
    val smartTagsCsv: String?,
) {
    val tags: List<String>
        get() = tagsCsv?.split(ImageEntityWithTags.TAG_SEPARATOR)?.filter(String::isNotBlank) ?: emptyList()

    val smartTags: List<String>
        get() = smartTagsCsv?.split(ImageEntityWithTags.TAG_SEPARATOR)?.filter(String::isNotBlank) ?: emptyList()
}
