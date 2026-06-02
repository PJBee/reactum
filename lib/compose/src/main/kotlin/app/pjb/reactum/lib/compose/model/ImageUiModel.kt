// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.model

import android.net.Uri

data class ImageUiModel(
    val id: Long,
    val fileName: String,
    val displayName: String,
    val sortOrder: Int,
    val width: Int = 0,
    val height: Int = 0,
    val tags: List<TagUiModel>,
    val previewUri: Uri? = null,
)
