package com.kieronquinn.app.ambientmusicmod.components.nowplayingsurface

data class NowPlayingSurfaceCapabilities(
    val notificationsEnabled: Boolean,
    val channelBlocked: Boolean,
    val hasPromotableCharacteristics: Boolean,
    val canPostPromotedNotifications: Boolean,
    val postNotificationsGranted: Boolean = true
)

enum class NowPlayingSurfacePolicy {
    STANDARD_ONLY,
    EXPERIMENTAL_PROMOTED;

    /**
     * Decides whether the posted notification should request promoted ongoing behavior.
     *
     * The request is only gated on the ability to post a notification at all. The platform
     * (NotificationManagerService) enforces its own criteria — per-app promotion preference,
     * [android.app.Notification.hasPromotableCharacteristics] and channel importance — and
     * assigns [android.app.Notification.FLAG_PROMOTED_ONGOING] itself, so a client-side veto
     * adds no safety: it only causes silent downgrades. One UI 9 devices where the per-app
     * promotion preference is off still receive the (harmless) promotion request instead of
     * never being promoted, and the publisher can surface recovery guidance.
     */
    fun shouldRequestPromotion(capabilities: NowPlayingSurfaceCapabilities): Boolean {
        return this == EXPERIMENTAL_PROMOTED &&
            capabilities.postNotificationsGranted &&
            capabilities.notificationsEnabled &&
            !capabilities.channelBlocked
    }
}
