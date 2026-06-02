// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.source.api

import kotlinx.coroutines.flow.Flow

interface ImageBrowser {
    fun getImages(): Flow<List<SourceImage>>
}
