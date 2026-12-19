package com.kieronquinn.app.ambientmusicmod.components.nowplayingsurface

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingSurfacePolicyTest {

    private val eligible = NowPlayingSurfaceCapabilities(
        notificationsEnabled = true,
        channelBlocked = false,
        hasPromotableCharacteristics = true,
        canPostPromotedNotifications = true,
        postNotificationsGranted = true
    )

    @Test
    fun standardOnlyNeverRequestsPromotion() {
        assertFalse(
            NowPlayingSurfacePolicy.STANDARD_ONLY.shouldRequestPromotion(eligible)
        )
    }

    @Test
    fun experimentalPromotedRequestsPromotionWhenPostable() {
        assertTrue(
            NowPlayingSurfacePolicy.EXPERIMENTAL_PROMOTED.shouldRequestPromotion(eligible)
        )

        assertFalse(
            NowPlayingSurfacePolicy.EXPERIMENTAL_PROMOTED.shouldRequestPromotion(
                eligible.copy(channelBlocked = true)
            )
        )
    }

    /**
     * The platform owns the final promotion decision (per-app preference +
     * hasPromotableCharacteristics), so a false client-side capability must not veto the
     * request: doing so silently removed Now Bar rendering on One UI 9 where the per-app
     * promotion preference is frequently reset by OS updates.
     */
    @Test
    fun experimentalPromotedStillRequestsPromotionWhenPlatformCapabilitiesAreFalse() {
        assertTrue(
            NowPlayingSurfacePolicy.EXPERIMENTAL_PROMOTED.shouldRequestPromotion(
                eligible.copy(canPostPromotedNotifications = false)
            )
        )
        assertTrue(
            NowPlayingSurfacePolicy.EXPERIMENTAL_PROMOTED.shouldRequestPromotion(
                eligible.copy(hasPromotableCharacteristics = false)
            )
        )
    }

    @Test
    fun experimentalPromotedRequiresNotificationPermission() {
        assertFalse(
            NowPlayingSurfacePolicy.EXPERIMENTAL_PROMOTED.shouldRequestPromotion(
                eligible.copy(postNotificationsGranted = false)
            )
        )
    }

    @Test
    fun experimentalPromotedRequiresEnabledNotifications() {
        assertFalse(
            NowPlayingSurfacePolicy.EXPERIMENTAL_PROMOTED.shouldRequestPromotion(
                eligible.copy(notificationsEnabled = false)
            )
        )
    }

    @Test
    fun eventTimeoutIsBoundedAndHasSixtySecondFallback() {
        assertEquals(
            60_000L,
            NowPlayingSurfaceEvent(title = "Song", artist = "Artist").boundedTimeoutMillis()
        )
        assertEquals(
            30_000L,
            NowPlayingSurfaceEvent(
                title = "Song",
                artist = "Artist",
                timeoutMillis = 1L
            ).boundedTimeoutMillis()
        )
        assertEquals(
            600_000L,
            NowPlayingSurfaceEvent(
                title = "Song",
                artist = "Artist",
                timeoutMillis = Long.MAX_VALUE
            ).boundedTimeoutMillis()
        )
    }

    @Test
    fun oneUiAutomationExtraIsDefaultOnSamsungWhenGlobalFlagIsOff() {
        assertTrue(
            OneUiNowBarSupport.shouldAttachAutomationExtra(
                isSamsung = true,
                globalFlagEnabled = false,
                requestPromotion = true
            )
        )
    }

    @Test
    fun oneUiAutomationExtraIsOmittedWhenGlobalFlagEnabledOrNotSamsungOrNotPromoted() {
        assertFalse(
            OneUiNowBarSupport.shouldAttachAutomationExtra(
                isSamsung = true,
                globalFlagEnabled = true,
                requestPromotion = true
            )
        )
        assertFalse(
            OneUiNowBarSupport.shouldAttachAutomationExtra(
                isSamsung = false,
                globalFlagEnabled = false,
                requestPromotion = true
            )
        )
        assertFalse(
            OneUiNowBarSupport.shouldAttachAutomationExtra(
                isSamsung = true,
                globalFlagEnabled = false,
                requestPromotion = false
            )
        )
    }

    @Test
    fun oneUiSamsungDetectionIsCaseInsensitive() {
        assertTrue(OneUiNowBarSupport.isSamsungDevice("samsung"))
        assertTrue(OneUiNowBarSupport.isSamsungDevice("Samsung"))
        assertFalse(OneUiNowBarSupport.isSamsungDevice("Google"))
    }
}
