package com.kieronquinn.app.ambientmusicmod.components.nowplayingsurface

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Helpers for One UI's Now Bar allowlist handling.
 *
 * By default on Samsung devices where the global Developer Options flag
 * ([SETTING_ENABLE_NOTIFICATION_NOWBAR_TEST]) is off, the publisher attaches
 * [EXTRA_AUTOMATION] alongside the public `setRequestPromotedOngoing(true)` request so
 * Ambient Music appears in the Now Bar without enabling Live Notifications for every app.
 *
 * If the user instead enables the global flag via Shizuku or Developer Options, the
 * undocumented extra is omitted automatically and the standard `FLAG_PROMOTED_ONGOING`
 * path is used alone.
 */
object OneUiNowBarSupport {

    const val SETTING_ENABLE_NOTIFICATION_NOWBAR_TEST = "enable_notification_nowbar_test"
    const val EXTRA_AUTOMATION = "android.ongoingActivityNoti.automation"

    fun isSamsungDevice(manufacturer: String = Build.MANUFACTURER): Boolean {
        return manufacturer.equals("samsung", ignoreCase = true)
    }

    fun isGlobalLiveNotificationsEnabled(context: Context): Boolean {
        return try {
            Settings.Secure.getInt(
                context.contentResolver,
                SETTING_ENABLE_NOTIFICATION_NOWBAR_TEST,
                0
            ) == 1
        } catch (_: Throwable) {
            false
        }
    }

    fun shouldAttachAutomationExtra(
        isSamsung: Boolean,
        globalFlagEnabled: Boolean,
        requestPromotion: Boolean
    ): Boolean {
        return requestPromotion && isSamsung && !globalFlagEnabled
    }

    fun developerOptionsIntent(context: Context): Intent? {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        return if (intent.resolveActivity(context.packageManager) != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else null
    }
}
