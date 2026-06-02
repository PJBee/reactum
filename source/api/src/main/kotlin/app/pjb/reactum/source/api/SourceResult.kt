// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.source.api

data class SourceResult(
    val items: List<SourceImage>,
    val nextPage: Int? = null,
)
