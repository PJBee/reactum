package app.pjb.reactum.lib.data.entity

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class ImageWithTags(
    @Embedded
    val image: Image,
    @Relation(
        entity = Tag::class,
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = ImageTagCrossRef::class,
            parentColumn = "imageId",
            entityColumn = "tagId",
        ),
    )
    val tags: List<Tag> = emptyList(),
)
