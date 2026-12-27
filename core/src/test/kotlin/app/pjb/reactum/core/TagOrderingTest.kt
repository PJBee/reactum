package app.pjb.reactum.core

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

/** Chip-order rule (2026-12-27 fix): smart tags first alphabetical, then manual alphabetical. */
class TagOrderingTest :
    StringSpec({
        "smart tags come first alphabetically then manual" {
            TagOrdering.unified(
                smart = listOf("ZED", "GIF"),
                manual = listOf("zeta", "alpha"),
            ) shouldBe listOf("GIF", "ZED", "alpha", "zeta")
        }

        "case-sensitive alphabetical within each group" {
            // Uppercase-before-lowercase (SQLite BINARY collation and Kotlin natural order
            // agree), and smart names precede manual names regardless of case.
            TagOrdering.unified(smart = listOf("GIF"), manual = listOf("apple", "Beta")) shouldBe
                listOf("GIF", "Beta", "apple")
        }

        "duplicates collapse and manual shadowed by a smart name is dropped" {
            TagOrdering.unified(
                smart = listOf("GIF", "GIF"),
                manual = listOf("a", "GIF", "a"),
            ) shouldBe listOf("GIF", "a")
        }

        "empty inputs yield empty order" {
            TagOrdering.unified(emptyList(), emptyList()) shouldBe emptyList<String>()
        }
    })
