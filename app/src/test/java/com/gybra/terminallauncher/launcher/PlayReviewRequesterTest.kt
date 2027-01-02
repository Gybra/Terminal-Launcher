package com.gybra.terminallauncher.launcher

import android.app.Activity
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayReviewRequesterTest {
    @Test
    fun `launches the Play review flow when requesting ReviewInfo succeeds`() {
        val reviewManager: ReviewManager = mock()
        val activity: Activity = mock()
        val reviewInfo: ReviewInfo = mock()
        whenever(reviewManager.requestReviewFlow()).thenReturn(Tasks.forResult(reviewInfo))
        whenever(reviewManager.launchReviewFlow(activity, reviewInfo)).thenReturn(Tasks.forResult(null))

        PlayReviewRequester(reviewManager).requestReview(activity)
        ShadowLooper.idleMainLooper()

        verify(reviewManager).launchReviewFlow(activity, reviewInfo)
    }

    @Test
    fun `does not launch the review flow when requesting ReviewInfo fails`() {
        val reviewManager: ReviewManager = mock()
        val activity: Activity = mock()
        whenever(reviewManager.requestReviewFlow())
            .thenReturn(Tasks.forException(IllegalStateException("Play Store unavailable")))

        PlayReviewRequester(reviewManager).requestReview(activity)
        ShadowLooper.idleMainLooper()

        verify(reviewManager, never()).launchReviewFlow(any(), any())
    }
}
