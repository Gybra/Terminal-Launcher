package com.gybra.terminallauncher.ui.home

/**
 * Every row Home keeps, named once, so the screen and a test never spell the same key twice.
 * A row listing something the device carries names it through [rowKey].
 */
public enum class HomeItem(public val key: String) {
    WELCOME("welcome"),
    DEFAULT_LAUNCHER_INVITATION("default-launcher-invitation"),
    REVIEW_INVITATION("review-invitation"),
    REVIEW_RATE("review-rate"),
    REVIEW_DISMISS("review-dismiss"),
    PINNED_HEADER("pinned-header"),
    PINNED_FOOTER("pinned-footer"),
    SHORTCUT("shortcut"),
    SEARCH("search"),
    SEARCH_HEADER("search-header"),
    SEARCH_FOOTER("search-footer"),
    HISTORY("history"),
    ;

    /** Names the row listing what [id] identifies, such as one shortcut or one search result. */
    public fun rowKey(id: String): String = "$key-$id"
}
