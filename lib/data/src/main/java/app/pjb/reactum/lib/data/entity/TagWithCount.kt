// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.data.entity

import androidx.room.Embedded

data class TagWithCount(@Embedded val tag: Tag, val imageCount: Int)
