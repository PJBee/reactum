// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.data.entity

data class SmartTagDefinition(
    val tag: Tag,
    val matches: (String?) -> Boolean,
)

object SmartTag {
    const val TYPE = "smart"
    const val ID_ALL = -1L
    const val ID_GIFS = -2L

    val ALL = SmartTagDefinition(
        tag = Tag(id = ID_ALL, name = "All", type = TYPE),
        matches = { true },
    )
    val GIFS = SmartTagDefinition(
        tag = Tag(id = ID_GIFS, name = "GIFs", type = TYPE),
        matches = { mimeType ->
            mimeType?.contains("gif", ignoreCase = true) == true ||
                mimeType?.contains("video", ignoreCase = true) == true
        },
    )

    val definitions: List<SmartTagDefinition> = listOf(ALL, GIFS)

    fun suggestionIdsFor(mimeType: String?): Set<Long> =
        definitions.filter { it.matches(mimeType) }.map { it.tag.id }.toSet()

    fun allTags(): List<Tag> = definitions.map { it.tag }
}
