package com.owl.lockscreen

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** Setup screen: live preview, a time slider to try day/night, and the two setup buttons. */
class MainActivity : Activity() {

    private lateinit var preview: PreviewView
    private lateinit var status: TextView
    private lateinit var timeLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density
        fun Int.dp() = (this * dp).toInt()

        preview = PreviewView(this)

        status = TextView(this).apply { setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 0, 0, 6.dp()) }
        timeLabel = TextView(this).apply { setTextColor(Color.argb(200, 255, 255, 255)); textSize = 12f }

        fun button(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label; isAllCaps = false; setTextColor(Color.WHITE); textSize = 14f
            background = GradientDrawable().apply { cornerRadius = 14f * dp; setColor(Color.argb(110, 255, 255, 255)) }
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(0, 46.dp(), 1f).apply { setMargins(4.dp(), 4.dp(), 4.dp(), 4.dp()) }
        }
        fun row(vararg v: View) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; v.forEach { addView(it) } }

        val slider = SeekBar(this).apply {
            max = 24 * 4 + 1   // last step = "live"
            progress = max
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                    preview.hourOverride = if (p == max) null else p / 4f
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14.dp(), 12.dp(), 14.dp(), 18.dp())
            background = GradientDrawable().apply { cornerRadius = 22f * dp; setColor(Color.argb(150, 10, 14, 30)) }
            addView(status)
            addView(row(button("① 알림 접근 허용") { openNotificationAccess() }, button("② 배경화면으로 설정") { setAsWallpaper() }))
            addView(TextView(context).apply { text = "미리보기"; setTextColor(Color.WHITE); textSize = 12f; setPadding(4.dp(), 10.dp(), 0, 0) })
            addView(row(
                button("편지 물기") { preview.demo(withIcon = false) },
                button("아이콘 물기") { preview.demo(withIcon = true) },
                button("비우기") { preview.demo(null) }))
            addView(timeLabel)
            addView(slider)
        }

        val root = FrameLayout(this).apply {
            addView(preview, FrameLayout.LayoutParams(-1, -1))
            addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(10.dp(), 0, 10.dp(), 10.dp()) })
        }
        setContentView(root)
        preview.onTimeText = { timeLabel.text = it }
    }

    override fun onResume() {
        super.onResume()
        val granted = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(ComponentName(this, OwlNotificationListener::class.java).flattenToString()) == true
        val wm = WallpaperManager.getInstance(this)
        val isSet = wm.wallpaperInfo?.packageName == packageName
        status.text = (if (granted) "✅ 알림 접근 허용됨" else "⬜ 알림 접근 필요 (앱 아이콘을 물려면)") + "\n" +
            (if (isSet) "✅ 배경화면으로 설정됨" else "⬜ 아직 배경화면이 아니에요")
    }

    private fun openNotificationAccess() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun setAsWallpaper() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this, OwlWallpaperService::class.java))
        try { startActivity(intent) } catch (e: Exception) {
            startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        }
    }

    /** Draws the same scene as the wallpaper, inside the app. */
    class PreviewView(context: Context) : View(context) {
        private val scene = OwlScene(context)
        var hourOverride: Float? = null
        var onTimeText: (String) -> Unit = {}

        fun demo(withIcon: Boolean?) {
            when (withIcon) {
                null -> { scene.heldCount = 0; scene.heldIcon = null }
                true -> { scene.heldCount++; scene.heldIcon = NotificationStore.iconFor(context, context.packageName) }
                false -> { scene.heldCount++; scene.heldIcon = null }
            }
            if (withIcon != null) scene.onNewNotification(SystemClock.uptimeMillis())
        }

        override fun onDraw(canvas: Canvas) {
            scene.draw(canvas, SystemClock.uptimeMillis(), hourOverride)
            val h = hourOverride ?: scene.kstHour()
            val m = (h * 60).toInt()
            onTimeText(String.format("%02d:%02d KST%s", (m / 60) % 24, m % 60, if (hourOverride == null) " (실시간)" else ""))
            postInvalidateOnAnimation()
        }
    }
}
