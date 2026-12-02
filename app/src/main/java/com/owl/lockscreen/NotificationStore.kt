package com.owl.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArraySet

/** Shared, in-process list of apps that currently have notifications (newest last). */
object NotificationStore {
    /** [asLetter]: message/mail notifications are always shown as a letter instead of the app icon. */
    data class Entry(val packageName: String, val postTime: Long, val asLetter: Boolean = false)

    @Volatile var entries: List<Entry> = emptyList()
        private set
    /** Bumped whenever a brand-new notification arrives (used for the pop animation). */
    @Volatile var arrivalSeq: Long = 0
        private set

    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }

    fun update(newEntries: List<Entry>, isNewArrival: Boolean) {
        entries = newEntries.sortedBy { it.postTime }
        if (isNewArrival) arrivalSeq++
        main.post { listeners.forEach { it() } }
    }

    // ---- app icons, cached ----
    private val iconCache = HashMap<String, Bitmap?>()

    /** Icon of [pkg] as a bitmap, or null if it can't be loaded (then the owl holds a letter). */
    fun iconFor(context: Context, pkg: String): Bitmap? = synchronized(iconCache) {
        iconCache.getOrPut(pkg) {
            try {
                val d = context.packageManager.getApplicationIcon(pkg)
                val size = 192
                val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, size, size)
                d.draw(Canvas(b))
                b
            } catch (e: Exception) {
                null
            }
        }
    }
}
