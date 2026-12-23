package app.pjb.reactum.data

import app.pjb.reactum.data.db.SmartTagEntity
import app.pjb.reactum.data.db.TagEntity

/** Tag listing entry for the UI: smart tags (criteria-driven) first, manual tags behind. */
sealed interface UnifiedTag {
    enum class Kind { Smart, Manual }

    val name: String
    val kind: Kind

    data class Smart(
        val entity: SmartTagEntity,
    ) : UnifiedTag {
        override val name: String get() = entity.name
        override val kind: Kind get() = Kind.Smart
    }

    data class Manual(
        val entity: TagEntity,
    ) : UnifiedTag {
        override val name: String get() = entity.name
        override val kind: Kind get() = Kind.Manual
    }
}
