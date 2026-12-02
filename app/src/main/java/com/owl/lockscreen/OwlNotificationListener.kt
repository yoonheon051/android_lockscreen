package com.owl.lockscreen

import android.app.Notification
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Watches the phone's notifications and tells [NotificationStore] which apps have some. */
class OwlNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() = sync(newArrival = false)
    override fun onNotificationPosted(sbn: StatusBarNotification) = sync(newArrival = isRelevant(sbn))
    override fun onNotificationRemoved(sbn: StatusBarNotification) = sync(newArrival = false)
    override fun onListenerDisconnected() = NotificationStore.update(emptyList(), false)

    private fun isRelevant(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        if (sbn.packageName == packageName) return false
        if (sbn.isOngoing || !sbn.isClearable) return false                       // music, downloads, etc.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false         // group headers
        if (n.category == Notification.CATEGORY_SERVICE || n.category == Notification.CATEGORY_PROGRESS) return false
        return true
    }

    /**
     * Only SMS/MMS apps and e-mail apps (not chat apps like KakaoTalk or Telegram).
     * An app counts if it is the default SMS app, can send "smsto:" or "mailto:", or marks the notification as e-mail.
     */
    private fun isMessageOrMail(sbn: StatusBarNotification): Boolean {
        if (sbn.notification.category == Notification.CATEGORY_EMAIL) return true
        return sbn.packageName in smsAndMailApps()
    }

    private var appsCache: Set<String>? = null
    private var appsCacheTime = 0L

    private fun smsAndMailApps(): Set<String> {
        val now = SystemClock.elapsedRealtime()
        appsCache?.let { if (now - appsCacheTime < 10 * 60_000) return it }
        val pm = packageManager
        fun handlers(uri: String) = pm.queryIntentActivities(Intent(Intent.ACTION_SENDTO, Uri.parse(uri)), 0)
            .map { it.activityInfo.packageName }
        val set = buildSet {
            Telephony.Sms.getDefaultSmsPackage(this@OwlNotificationListener)?.let { add(it) }
            addAll(handlers("smsto:"))
            addAll(handlers("mailto:"))
        }
        appsCache = set; appsCacheTime = now
        return set
    }

    private fun sync(newArrival: Boolean) {
        val active = try { activeNotifications } catch (e: Exception) { null } ?: return
        val list = active.filter(::isRelevant).map { NotificationStore.Entry(it.packageName, it.postTime, isMessageOrMail(it)) }
        NotificationStore.update(list, newArrival)
    }
}
