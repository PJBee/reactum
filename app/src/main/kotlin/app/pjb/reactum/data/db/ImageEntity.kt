package app.pjb.reactum.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "images")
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
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)],
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, // flat tags; no hierarchy/colors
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
