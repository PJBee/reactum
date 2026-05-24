package app.pjb.reactum.ui.mapping

import app.pjb.reactum.lib.compose.model.ImageUiModel
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.entity.Tag

fun Tag.toUiModel() = TagUiModel(id = id, name = name, isSmart = type == SmartTag.TYPE)

fun ImageWithTags.toUiModel() = ImageUiModel(
    id = image.id,
    fileName = image.fileName,
    displayName = image.displayName,
    sortOrder = image.sortOrder,
    tags = tags.map { it.toUiModel() },
)
