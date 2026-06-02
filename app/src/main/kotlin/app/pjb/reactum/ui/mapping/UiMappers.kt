// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.mapping

import android.net.Uri
import app.pjb.reactum.lib.compose.model.ImageUiModel
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.entity.TagWithCount
import app.pjb.reactum.lib.data.store.ImageFileStore

fun Tag.toUiModel() = TagUiModel(id = id, name = name, isSmart = type == SmartTag.TYPE)

fun TagWithCount.toUiModel(): TagUiModel = tag.toUiModel().copy(imageCount = imageCount)

fun ImageWithTags.toUiModel(fileStore: ImageFileStore): ImageUiModel = ImageUiModel(
    id = image.id,
    fileName = image.fileName,
    displayName = image.displayName,
    sortOrder = image.sortOrder,
    width = image.width,
    height = image.height,
    tags = tags.map { it.toUiModel() },
    previewUri = fileStore.providerUriFor(image.fileName),
)
