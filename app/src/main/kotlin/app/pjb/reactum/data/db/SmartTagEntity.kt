package app.pjb.reactum.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Criteria-driven tag: membership computed from image properties, never manually assigned. */
@Entity(
    tableName = "smart_tags",
    indices = [Index(value = ["name"], unique = true)],
)
data class SmartTagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, // reserved: manual assignment of this name is rejected
    val predicate: String, // [SmartTagPredicate] discriminator
    val params: String, // predicate-specific JSON params; "{}" when the predicate takes none
    // Per-tag keyboard visibility (settled spec 2026-12-27): true = the tag is hidden from the
    // IME chip row and the in-app preview drawer. Library filter bar / Tag manager keep showing
    // it. Default false keeps existing rows (and the built-in GIF) visible on upgrade.
    val hiddenOnKeyboard: Boolean = false,
)

/** Criteria types a smart tag can evaluate; v1 ships ANIMATED only. */
enum class SmartTagPredicate {
    ANIMATED,
    ;

    companion object {
        fun fromName(name: String): SmartTagPredicate? = entries.firstOrNull { it.name == name }
    }
}
