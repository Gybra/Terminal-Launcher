package com.gybra.terminallauncher.launcher

import android.app.Activity
import com.google.android.play.core.review.ReviewManager

/**
 * Requests Google Play's native in-app review sheet through [reviewManager]. Failures are ignored
 * silently so devices without Play Store keep working without interrupting Home.
 */
public class PlayReviewRequester(
    private val reviewManager: ReviewManager,
) {
    public fun requestReview(activity: Activity) {
        reviewManager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                reviewManager.launchReviewFlow(activity, task.result)
            }
        }
    }
}
