// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.source.api

import android.net.Uri

data class SourceImage(
    val sourceId: String,
    val remoteId: String,
    val previewUri: Uri,
    val mimeType: String,
    val attribution: String? = null,
)
