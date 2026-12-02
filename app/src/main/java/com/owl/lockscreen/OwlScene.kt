package com.owl.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Draws the animated owl scene. All coordinates are in source-image pixels (704x1520);
 * [draw] scales them to cover the screen.
 */
class OwlScene(context: Context) {

    companion object {
        const val W = 704f
        const val H = 1520f
        private val KST: ZoneId = ZoneId.of("Asia/Seoul")

        // Where things are in the picture (same in the day and night images)
        private val EYES = listOf(Eye(289f, 663f, 17f, 25f), Eye(417f, 649f, 17f, 25f))
        private const val BEAK_X = 357f
        private const val BEAK_Y = 699f
        private const val ITEM_TOP = -12f  // top edge of the held icon/letter, relative to BEAK_Y (beak tip is ~+7)
        private const val OWL_CX = 370f; private const val OWL_CY = 760f
        private const val OWL_RX = 195f; private const val OWL_RY = 235f
        private const val MOON_X = 462f; private const val MOON_Y = 410f
    }

    private data class Eye(val x: Float, val y: Float, val rx: Float, val ry: Float)

    private val night: Bitmap
    private val day: Bitmap
    private val lidNight: Int
    private val lidDay: Int

    init {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        night = BitmapFactory.decodeResource(context.resources, R.drawable.owl_night, opts)
        day = BitmapFactory.decodeResource(context.resources, R.drawable.owl_day, opts)
        lidNight = sample(night, EYES[0].x - 24, EYES[0].y + 22)
        lidDay = sample(day, EYES[0].x - 24, EYES[0].y + 22)
    }

    private fun sample(b: Bitmap, x: Float, y: Float): Int {
        val sx = b.width / W; val sy = b.height / H
        return b.getPixel((x * sx).toInt(), (y * sy).toInt())
    }

    // ---------- held item (notification) ----------
    /** Icon of the app with the newest notification, or null = envelope. */
    var heldIcon: Bitmap? = null
    var heldCount = 0
    private var popStartMs = -10_000L
    fun onNewNotification(nowMs: Long) { popStartMs = nowMs }

    // ---------- particles ----------
    private val rnd = Random(System.nanoTime())
    private fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
    private fun isFree(x: Float, y: Float): Boolean {
        val ox = (x - OWL_CX) / (OWL_RX + 20); val oy = (y - OWL_CY) / (OWL_RY + 20)
        return ox * ox + oy * oy > 1
    }

    private class Star(val x: Float, val y: Float, val s: Float, val ph: Float, val sp: Float)
    private class Fly(val x: Float, val y: Float, val ph: Float, val sp: Float, val r: Float)
    private class Leaf(var x: Float, var y: Float, val vy: Float, val sw: Float, var ph: Float, var rot: Float, val vr: Float, val s: Float)

    private val stars = buildList {
        while (size < 26) {
            val x = r(60f, 640f); val y = r(120f, 640f)
            if (isFree(x, y) && hypot(x - MOON_X, y - MOON_Y) > 90) add(Star(x, y, r(4f, 9f), r(0f, 6.28f), r(0.6f, 1.6f)))
        }
    }
    private val flies = List(22) { Fly(r(0f, W), r(500f, 1450f), r(0f, 6.28f), r(0.2f, 0.5f), r(3f, 6f)) }
    private fun newLeaf(anyY: Boolean) = Leaf(r(0f, W), if (anyY) r(-100f, H) else r(-160f, -30f), r(28f, 55f), r(20f, 50f), r(0f, 6.28f), r(0f, 6.28f), r(-1.2f, 1.2f), r(0.7f, 1.2f))
    private val leaves = MutableList(7) { newLeaf(true) }

    // ---------- paints / shapes ----------
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = android.graphics.PorterDuffColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN)
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; isFakeBoldText = true; textSize = 17f }
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, 0f, 1100f, Color.argb(255, 255, 250, 215), Color.argb(0, 255, 250, 215), Shader.TileMode.CLAMP)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
    private val glow: Bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(32f, 32f, 32f, Color.argb(230, 255, 240, 150), Color.argb(0, 255, 240, 150), Shader.TileMode.CLAMP)
        Canvas(it).drawCircle(32f, 32f, 32f, p)
    }
    private val starPath = Path().apply {
        for (i in 0 until 8) {
            val rad = if (i % 2 == 1) 0.28f else 1f; val an = i * PI.toFloat() / 4
            if (i == 0) moveTo(cos(an) * rad, sin(an) * rad) else lineTo(cos(an) * rad, sin(an) * rad)
        }
        close()
    }
    private val leafPath = Path().apply { moveTo(0f, -14f); quadTo(11f, 0f, 0f, 14f); quadTo(-11f, 0f, 0f, -14f); close() }
    private val tmpRect = RectF(); private val path = Path()

    // ---------- time of day (KST) ----------
    private fun smooth(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
    fun kstHour(): Float { val n = ZonedDateTime.now(KST); return n.hour + n.minute / 60f + n.second / 3600f }
    /** day 07–17, dusk 17–19:30, night, dawn 04:30–07 */
    private fun dayAmount(h: Float) = when {
        h in 7f..17f -> 1f
        h > 17f && h < 19.5f -> 1 - smooth(17f, 19.5f, h)
        h > 4.5f && h < 7f -> smooth(4.5f, 7f, h)
        else -> 0f
    }
    private fun warmth(h: Float): Float {
        fun bump(c: Float, w: Float) = max(0f, 1 - abs(h - c) / w)
        return max(bump(18.2f, 1.6f), bump(5.9f, 1.3f) * 0.8f)
    }

    // ---------- blink ----------
    private var nextBlink = 2000L; private var blinkStart = -1L
    private fun blinkAmount(ms: Long): Float {
        if (blinkStart < 0 && ms > nextBlink) blinkStart = ms
        if (blinkStart >= 0) {
            val t = (ms - blinkStart) / 180f
            if (t >= 1) { blinkStart = -1; nextBlink = ms + r(2800f, 6000f).toLong() - (if (rnd.nextFloat() < 0.25f) 2600 else 0); return 0f }
            return sin(t * PI.toFloat())
        }
        return 0f
    }

    private var lastMs = -1L

    fun draw(c: Canvas, ms: Long, hourOverride: Float? = null) {
        val dt = if (lastMs < 0) 0f else min(0.05f, (ms - lastMs) / 1000f); lastMs = ms
        val t = ms / 1000f
        val h = hourOverride ?: kstHour()
        val dayA = dayAmount(h); val warm = warmth(h); val nightA = 1 - dayA

        // cover-fit the 704x1520 picture onto the screen
        val scale = max(c.width / W, c.height / H)
        c.drawColor(Color.BLACK)
        c.save()
        c.translate((c.width - W * scale) / 2, (c.height - H * scale) / 2)
        c.scale(scale, scale)

        tmpRect.set(0f, 0f, W, H)
        bmpPaint.alpha = 255; c.drawBitmap(night, null, tmpRect, bmpPaint)
        if (dayA > 0) {
            bmpPaint.alpha = (dayA * 255).toInt(); c.drawBitmap(day, null, tmpRect, bmpPaint); bmpPaint.alpha = 255
            drawSunbeams(c, t, dayA * (1 - warm * 0.6f))
        }
        if (nightA > 0) stars.forEach { drawStar(c, it, t, nightA) }
        flies.forEach { drawFly(c, it, t, 0.15f + 0.85f * nightA) }
        for (i in leaves.indices) {
            val l = leaves[i]
            l.y += l.vy * dt; l.ph += dt * 1.3f; l.rot += l.vr * dt
            if (l.y > H + 40) leaves[i] = newLeaf(false)
            drawLeaf(c, leaves[i], dayA)
        }
        drawBlink(c, blinkAmount(ms), dayA)
        if (heldCount > 0) {
            drawHeld(c, t, ms)
        }
        if (warm > 0) { fill.color = Color.argb((0.18f * warm * 255).toInt(), 255, 154, 80); c.drawRect(0f, 0f, W, H, fill) }
        c.restore()
    }

    private fun lerpColor(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())

    private fun drawSunbeams(c: Canvas, t: Float, a: Float) {
        for (i in 0 until 4) {
            val k = 0.5f + 0.5f * sin(t * 0.5f + i * 1.7f)
            beamPaint.alpha = (a * (0.05f + 0.08f * k) * 255).toInt()
            c.save(); c.translate(120f, -60f); c.rotate(Math.toDegrees((0.35 + i * 0.13)).toFloat())
            path.reset(); path.moveTo(-14f, 0f); path.lineTo(14f, 0f); path.lineTo(70f + i * 12, 1100f); path.lineTo(-30f, 1100f); path.close()
            c.drawPath(path, beamPaint)
            c.restore()
        }
    }

    private fun drawStar(c: Canvas, s: Star, t: Float, a: Float) {
        val k = 0.5f + 0.5f * sin(t * s.sp + s.ph); val sz = s.s * (0.6f + 0.6f * k)
        fill.color = Color.rgb(255, 246, 200); fill.alpha = (a * (0.35f + 0.65f * k) * 255).toInt()
        c.save(); c.translate(s.x, s.y); c.scale(sz, sz); c.drawPath(starPath, fill); c.restore()
    }

    private fun drawFly(c: Canvas, f: Fly, t: Float, a: Float) {
        val x = f.x + sin(t * f.sp + f.ph) * 40; val y = f.y + cos(t * f.sp * 0.8f + f.ph) * 30
        val k = 0.5f + 0.5f * sin(t * 2.2f + f.ph * 3)
        val rad = f.r * 5
        bmpPaint.alpha = (a * k * 255).toInt()
        tmpRect.set(x - rad, y - rad, x + rad, y + rad); c.drawBitmap(glow, null, tmpRect, bmpPaint)
        bmpPaint.alpha = 255
    }

    private fun drawLeaf(c: Canvas, l: Leaf, dayA: Float) {
        c.save(); c.translate(l.x + sin(l.ph) * l.sw, l.y); c.rotate(Math.toDegrees(l.rot.toDouble()).toFloat()); c.scale(l.s, l.s)
        fill.color = lerpColor(Color.rgb(70, 120, 80), Color.rgb(110, 175, 90), dayA)
        c.drawPath(leafPath, fill)
        stroke.color = Color.argb(46, 0, 0, 0); stroke.strokeWidth = 1.2f; c.drawLine(0f, -12f, 0f, 12f, stroke)
        c.restore()
    }

    private fun drawBlink(c: Canvas, k: Float, dayA: Float) {
        if (k <= 0) return
        fill.color = lerpColor(lidNight, lidDay, dayA)
        for (e in EYES) {
            c.save()
            path.reset(); path.addOval(e.x - e.rx, e.y - e.ry, e.x + e.rx, e.y + e.ry, Path.Direction.CW); c.clipPath(path)
            c.drawRect(e.x - e.rx, e.y - e.ry, e.x + e.rx, e.y - e.ry + e.ry * 2 * k, fill)
            c.restore()
            if (k > 0.85f) {
                stroke.color = Color.rgb(58, 42, 34); stroke.strokeWidth = 4f
                path.reset(); path.moveTo(e.x - 13, e.y + 2); path.quadTo(e.x, e.y + 11, e.x + 13, e.y + 2)
                c.drawPath(path, stroke)
            }
        }
    }

    private fun drawHeld(c: Canvas, t: Float, ms: Long) {
        val pop = min(1f, (ms - popStartMs) / 450f)
        val sc = if (pop < 1) 0.3f + 0.7f * (1 + 0.35f * sin(pop * PI.toFloat())) * pop else 1f
        c.save(); c.translate(BEAK_X, BEAK_Y); c.rotate(Math.toDegrees(sin(t * 1.6) * 0.07).toFloat()); c.scale(sc, sc)
        val icon = heldIcon
        val badgeY: Float
        if (icon != null) {
            // Hang the whole icon just below the beak tip so none of it is covered.
            val s = 78f; val top = ITEM_TOP
            shadowPaint.alpha = 80
            tmpRect.set(-s / 2 + 2, top + 4, s / 2 + 2, top + s + 4); c.drawBitmap(icon, null, tmpRect, shadowPaint)   // shadow in the icon's own shape
            tmpRect.set(-s / 2, top, s / 2, top + s); c.drawBitmap(icon, null, tmpRect, bmpPaint)
            badgeY = top + 4
        } else {
            c.save(); c.translate(0f, ITEM_TOP + 6f); drawEnvelope(c); c.restore()
            badgeY = ITEM_TOP + 4
        }
        if (heldCount > 1) {
            fill.color = Color.rgb(255, 59, 48); c.drawCircle(40f, badgeY, 15f, fill)
            text.textSize = 17f
            c.drawText(if (heldCount > 9) "9+" else heldCount.toString(), 40f, badgeY + 6f, text)
        }
        c.restore()
    }

    private fun drawEnvelope(c: Canvas) {
        val w = 88f; val h = 60f
        fill.color = Color.argb(70, 0, 0, 0); c.drawRoundRect(-w / 2 + 2, -2f, w / 2 + 2, h - 2, 6f, 6f, fill)
        fill.color = Color.rgb(251, 243, 224); c.drawRoundRect(-w / 2, -6f, w / 2, h - 6, 6f, 6f, fill)
        stroke.color = Color.rgb(217, 199, 163); stroke.strokeWidth = 2f
        path.reset(); path.moveTo(-w / 2 + 3, -3f); path.lineTo(0f, h * 0.48f); path.lineTo(w / 2 - 3, -3f); c.drawPath(path, stroke)
        val hy = h * 0.46f; val rr = 7f
        fill.color = Color.rgb(229, 72, 77)
        path.reset(); path.moveTo(0f, hy + rr * 1.1f)
        path.cubicTo(-rr * 1.8f, hy - rr * 0.2f, -rr * 0.7f, hy - rr * 1.4f, 0f, hy - rr * 0.4f)
        path.cubicTo(rr * 0.7f, hy - rr * 1.4f, rr * 1.8f, hy - rr * 0.2f, 0f, hy + rr * 1.1f)
        c.drawPath(path, fill)
    }
}
