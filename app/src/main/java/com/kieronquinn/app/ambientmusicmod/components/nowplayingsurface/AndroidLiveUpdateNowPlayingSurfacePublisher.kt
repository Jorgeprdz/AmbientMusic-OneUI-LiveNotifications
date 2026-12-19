package com.kieronquinn.app.ambientmusicmod.components.nowplayingsurface

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kieronquinn.app.ambientmusicmod.PACKAGE_NAME_PAM
import com.kieronquinn.app.ambientmusicmod.R

interface NowPlayingSurfacePublisher {
    fun publish(event: NowPlayingSurfaceEvent)
    fun clear()
}

class AndroidLiveUpdateNowPlayingSurfacePublisher(
    context: Context,
    private val policy: NowPlayingSurfacePolicy = NowPlayingSurfacePolicy.STANDARD_ONLY
): NowPlayingSurfacePublisher {

    companion object {
        const val CHANNEL_ID = "now_playing_surface_v1"
        const val NOTIFICATION_ID = 0x4E50
        private const val CHANNEL_ID_PROMOTION_HELP = "now_playing_surface_promotion_help_v1"
        private const val NOTIFICATION_ID_PROMOTION_HELP = 0x4E51
        private const val SURFACE_APP_NAME = "Ambient Music for One UI"
    }

    private val context = context.applicationContext
    private val notificationManager =
        this.context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val notificationManagerCompat = NotificationManagerCompat.from(this.context)

    /**
     * True while the one-time "promotion disabled" recovery notification is posted. The flag
     * resets automatically once the platform reports the app can be promoted again.
     */
    private var promotionHelperActive = false

    fun ensureChannel() {
        if (notificationManager.getNotificationChannel(CHANNEL_ID) != null) return
        notificationManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Now Playing live update",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Recognised music from $SURFACE_APP_NAME"
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    private fun ensurePromotionHelpChannel() {
        if (notificationManager.getNotificationChannel(CHANNEL_ID_PROMOTION_HELP) != null) return
        notificationManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID_PROMOTION_HELP,
                "Now Bar setup",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Guidance when the Now Bar cannot show Now Playing updates"
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    /**
     * The paired Pixel Ambient Music APK exports Now Playing History using this action.
     * It has no verified public per-track deep link, so do not invent track extras.
     * Keep the notification destination in Pixel Ambient Music, not AMM settings.
     */
    fun buildHistoryIntent(): Intent {
        return Intent("com.google.intelligence.sense.NOW_PLAYING_HISTORY").apply {
            `package` = PACKAGE_NAME_PAM
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
    }

    fun buildCandidateNotification(
        event: NowPlayingSurfaceEvent,
        requestPromotion: Boolean
    ): Notification {
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            buildHistoryIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_fab_recognise)
            .setContentTitle(event.title)
            .setContentText(event.artist)
            .setSubText(SURFACE_APP_NAME)
            .setContentIntent(contentIntent)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setShortCriticalText("")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(event.title)
                    .bigText(event.artist)
            )
            .setTimeoutAfter(event.boundedTimeoutMillis())
            .setRequestPromotedOngoing(requestPromotion)
        if (OneUiNowBarSupport.shouldAttachAutomationExtra(
                isSamsung = OneUiNowBarSupport.isSamsungDevice(),
                globalFlagEnabled = OneUiNowBarSupport.isGlobalLiveNotificationsEnabled(context),
                requestPromotion = requestPromotion
            )
        ) {
            builder.addExtras(
                Bundle().apply {
                    putBoolean(OneUiNowBarSupport.EXTRA_AUTOMATION, true)
                }
            )
        }
        return builder.build()
    }

    override fun publish(event: NowPlayingSurfaceEvent) {
        ensureChannel()
        val promotionCandidate = buildCandidateNotification(event, requestPromotion = true)
        val capabilities = readCapabilities(promotionCandidate)
        if (!capabilities.postNotificationsGranted ||
            !capabilities.notificationsEnabled ||
            capabilities.channelBlocked
        ) return
        val requestPromotion = policy.shouldRequestPromotion(capabilities)
        notificationManagerCompat.notify(
            NOTIFICATION_ID,
            buildCandidateNotification(event, requestPromotion)
        )
        maybeShowPromotionRecovery(capabilities)
    }

    override fun clear() {
        notificationManagerCompat.cancel(NOTIFICATION_ID)
        dismissPromotionRecovery()
    }

    /**
     * If the platform reports this app cannot be promoted (a per-app preference on Android 16+,
     * frequently reset by One UI major updates), the Live Update will silently never reach the
     * Now Bar. Post a one-time recovery notification that opens the public promotion settings
     * screen so the user can re-enable it.
     */
    private fun maybeShowPromotionRecovery(capabilities: NowPlayingSurfaceCapabilities) {
        if (Build.VERSION.SDK_INT < 36) return
        if (capabilities.canPostPromotedNotifications) {
            dismissPromotionRecovery()
            return
        }
        if (promotionHelperActive) return
        val settingsIntent = promotionSettingsIntent() ?: return
        promotionHelperActive = true
        ensurePromotionHelpChannel()
        notificationManagerCompat.notify(
            NOTIFICATION_ID_PROMOTION_HELP,
            NotificationCompat.Builder(context, CHANNEL_ID_PROMOTION_HELP)
                .setSmallIcon(R.drawable.ic_fab_recognise)
                .setContentTitle(context.getString(R.string.now_bar_promotion_disabled_title))
                .setContentText(context.getString(R.string.now_bar_promotion_disabled_content))
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        context.getString(R.string.now_bar_promotion_disabled_content)
                    )
                )
                .setContentIntent(
                    PendingIntent.getActivity(
                        context,
                        NOTIFICATION_ID_PROMOTION_HELP,
                        settingsIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setSilent(true)
                .setAutoCancel(true)
                .build()
        )
    }

    private fun dismissPromotionRecovery() {
        if (!promotionHelperActive) return
        promotionHelperActive = false
        notificationManagerCompat.cancel(NOTIFICATION_ID_PROMOTION_HELP)
    }

    private fun promotionSettingsIntent(): Intent? {
        val promotion = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
            `package` = context.packageName
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        if (Build.VERSION.SDK_INT >= 36 && promotion.resolveActivity(context.packageManager) != null) {
            return promotion.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            `package` = context.packageName
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        return if (fallback.resolveActivity(context.packageManager) != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else null
    }

    private fun readCapabilities(candidate: Notification): NowPlayingSurfaceCapabilities {
        val channel = notificationManager.getNotificationChannel(CHANNEL_ID)
        return NowPlayingSurfaceCapabilities(
            notificationsEnabled = notificationManagerCompat.areNotificationsEnabled(),
            channelBlocked = channel?.importance == NotificationManager.IMPORTANCE_NONE,
            hasPromotableCharacteristics = NotificationCompat.hasPromotableCharacteristics(candidate),
            canPostPromotedNotifications = Build.VERSION.SDK_INT >= 36 &&
                notificationManagerCompat.canPostPromotedNotifications(),
            postNotificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
}
