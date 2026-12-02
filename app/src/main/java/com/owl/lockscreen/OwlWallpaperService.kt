package com.owl.lockscreen

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/** Live wallpaper: the animated owl scene, updated with the latest notification. */
class OwlWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = OwlEngine()

    inner class OwlEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val scene = OwlScene(this@OwlWallpaperService)
        private var visible = false
        private var seenSeq = NotificationStore.arrivalSeq
        private val tick = Runnable { drawFrame() }
        private val onNotifications: () -> Unit = { applyNotifications() }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            NotificationStore.addListener(onNotifications)
            applyNotifications()
        }

        override fun onDestroy() {
            NotificationStore.removeListener(onNotifications)
            handler.removeCallbacks(tick)
            super.onDestroy()
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            handler.removeCallbacks(tick)
            if (v) drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(tick)
            super.onSurfaceDestroyed(holder)
        }

        private fun applyNotifications() {
            val entries = NotificationStore.entries
            scene.heldCount = entries.size
            scene.heldIcon = entries.lastOrNull()?.takeUnless { it.asLetter }?.let { NotificationStore.iconFor(this@OwlWallpaperService, it.packageName) }
            if (NotificationStore.arrivalSeq != seenSeq) {
                seenSeq = NotificationStore.arrivalSeq
                scene.onNewNotification(SystemClock.uptimeMillis())
            }
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            val canvas = try { holder.lockHardwareCanvas() } catch (e: Exception) { null }
            if (canvas != null) {
                try { scene.draw(canvas, SystemClock.uptimeMillis()) } finally { holder.unlockCanvasAndPost(canvas) }
            }
            handler.removeCallbacks(tick)
            if (visible) handler.postDelayed(tick, 33)   // ~30 fps while on screen, nothing while hidden
        }
    }
}
