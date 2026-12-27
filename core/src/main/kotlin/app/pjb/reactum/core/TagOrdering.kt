package app.pjb.reactum.core

/**
 * Single source of truth for tag-chip order (user-reported 2026-12-27: the library chip row
 * and the keyboard/preview chip rows disagreed). Rule: smart (criteria-driven) tags first,
 * alphabetical; then manual tags in the order given — the persisted manual order
 * (`tags.sortOrder`, settled tag-manager spec 2026-12-27: drag order persists AND drives
 * chip order; the DAO hands rows over pre-sorted, so this function must NOT re-sort them).
 * Both sides (library unified listing, IME chip row via provider rows → GridCache) MUST
 * route through here so the orders can never diverge again.
 *
 * Manual names shadowed by a smart name are dropped: smart names are reserved, so a manual
 * twin should not exist — the filter only guards against a stale row.
 */
object TagOrdering {
    fun unified(
        smart: Collection<String>,
        manual: Collection<String>,
    ): List<String> {
        val smartNames = smart.toSortedSet()
        // Order-preserving distinct: first occurrence wins, duplicates collapse.
        return smartNames.toList() + manual.distinct().filterNot { it in smartNames }
    }
}
