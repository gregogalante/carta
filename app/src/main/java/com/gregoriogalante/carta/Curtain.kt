package com.gregoriogalante.carta

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import kotlin.math.hypot

/**
 * Hides a switch behind a flat sheet: a circle grows from the tapped control until it covers the
 * screen, the switch runs, the sheet holds while the phone redraws (theme, wallpaper, apps), then it
 * fades out. Lives in the overlay service's window type, so it also covers the system bars.
 *
 * Timed by hand rather than with Android animators: "Still motion" sets the animator scale to zero,
 * which would make half of the transition jump.
 */
class Curtain(private val context: Context, private val addWindow: (View) -> Unit) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val grow = DecelerateInterpolator()
    private val fade = AccelerateDecelerateInterpolator()
    private var sheet: Sheet? = null

    /** [origin] is where the circle starts, in screen coordinates; null starts it mid-screen. */
    fun cover(dark: Boolean, origin: Point?, change: () -> Unit) {
        if (sheet != null) return change() // Already covered: a second tap just applies.
        val view = Sheet(context, context.getColor(if (dark) R.color.ink else R.color.wallpaper_light), origin)
        addWindow(view)
        sheet = view
        animate(view, GROW_MS, { view.progress = grow.getInterpolation(it) }) {
            change()
            view.postDelayed({
                animate(view, FADE_OUT_MS, { view.opacity = 1 - fade.getInterpolation(it) }, ::remove)
            }, HOLD_MS)
        }
    }

    fun remove() {
        sheet?.let(windowManager::removeView)
        sheet = null
    }

    /** Calls [frame] with 0..1 on every display frame for [durationMs], then [done]. */
    private fun animate(view: View, durationMs: Long, frame: (Float) -> Unit, done: () -> Unit) {
        val start = SystemClock.uptimeMillis()
        val step = object : Runnable {
            override fun run() {
                val fraction = ((SystemClock.uptimeMillis() - start).toFloat() / durationMs).coerceAtMost(1f)
                frame(fraction)
                if (fraction < 1f) view.postOnAnimation(this) else done()
            }
        }
        view.postOnAnimation(step)
    }

    /**
     * A disc of [color] around [origin]; at progress 1 it reaches the farthest corner. It fades through
     * its paint: View.alpha goes through an offscreen layer, whose first frame showed as a flicker.
     */
    private class Sheet(context: Context, color: Int, private val origin: Point?) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

        var progress = 0f
            set(value) {
                field = value
                invalidate()
            }

        var opacity = 1f
            set(value) {
                field = value
                paint.alpha = (255 * value).toInt()
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            val x = origin?.x?.toFloat() ?: (width / 2f)
            val y = origin?.y?.toFloat() ?: (height / 2f)
            val reach = maxOf(hypot(x, y), hypot(width - x, y), hypot(x, height - y), hypot(width - x, height - y))
            canvas.drawCircle(x, y, reach * progress, paint)
        }
    }

    private companion object {
        const val GROW_MS = 350L
        // Covers the forced theme, the wallpaper swap and most of the launcher redraw.
        const val HOLD_MS = 800L
        const val FADE_OUT_MS = 400L
    }
}
