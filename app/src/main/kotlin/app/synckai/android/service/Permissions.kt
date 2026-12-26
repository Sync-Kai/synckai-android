package app.synckai.android.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.view.accessibility.AccessibilityManager

/** Autorisations accordées dans les réglages d'Android. */
data class Permissions(val playback: Boolean, val screen: Boolean, val notifications: Boolean = true) {
    /** Les deux qui servent à reconnaître un épisode. */
    val all: Boolean get() = playback && screen

    companion object {
        fun read(context: Context): Permissions = Permissions(
            playback = context.getSystemService(NotificationManager::class.java)
                .isNotificationListenerAccessGranted(ComponentName(context, PlaybackListenerService::class.java)),
            screen = context.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.packageName == context.packageName },
            notifications = context.getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
        )
    }
}
