package app.pjb.reactum.core

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

/**
 * Chip-order rule (2026-12-27 fix + settled tag-manager spec): smart tags first
 * alphabetical, then manual in the GIVEN order (persisted `tags.sortOrder` — the DAO
 * pre-sorts; this function must not re-sort).
 */
class TagOrderingTest :
    StringSpec({
        "smart tags come first alphabetically then manual in given order" {
            TagOrdering.unified(
                smart = listOf("ZED", "GIF"),
                manual = listOf("zeta", "alpha"),
            ) shouldBe listOf("GIF", "ZED", "zeta", "alpha")
        }

        "manual order is preserved verbatim, case and all" {
            // No alphabetical re-sort: the caller hands over the persisted order.
            TagOrdering.unified(smart = listOf("GIF"), manual = listOf("apple", "Beta")) shouldBe
                listOf("GIF", "apple", "Beta")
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
