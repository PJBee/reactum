package app.pjb.reactum.lib.data.entity

import androidx.room.Embedded

data class TagWithCount(@Embedded val tag: Tag, val imageCount: Int)
