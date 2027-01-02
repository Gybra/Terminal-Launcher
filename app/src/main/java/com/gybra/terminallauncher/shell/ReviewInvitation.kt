package com.gybra.terminallauncher.shell

/**
 * The shell-formatted copy for the one-time review prompt shown on Home: a short question and the
 * two actions the user can tap.
 */
public data class ReviewInvitation(
    public val message: String,
    public val rateLabel: String,
    public val dismissLabel: String,
)
