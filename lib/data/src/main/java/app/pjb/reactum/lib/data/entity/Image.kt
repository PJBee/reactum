// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "image")
data class Image(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fileName: String,
    val displayName: String,
    val importedAt: Long,
    val sortOrder: Int,
    val width: Int,
    val height: Int,
    val mimeType: String,
)
