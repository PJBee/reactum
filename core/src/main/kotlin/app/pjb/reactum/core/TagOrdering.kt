package app.pjb.reactum.core

/**
 * Single source of truth for tag-chip order (user-reported 2026-12-27: the library chip row
 * and the keyboard/preview chip rows disagreed). Rule: smart (criteria-driven) tags first,
 * alphabetical, then manual tags, alphabetical — matching the library's unified listing
 * (`LibraryRepository.observeAllTagsUnified`) and, now, the IME chip row (provider rows →
 * [GridCache]). Both sides MUST route through here so the orders can never diverge again.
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
        return smartNames.toList() + manual.toSortedSet().filterNot { it in smartNames }
    }
}
