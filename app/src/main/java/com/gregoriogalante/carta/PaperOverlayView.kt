package com.gregoriogalante.carta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Full-screen, non-interactive layer that makes the screen read like paper, and optionally warmer
 * and dimmer.
 *
 * Windows are composed with plain alpha blending, so the layer has two tools: a light veil that
 * lifts blacks (e-ink ink is never pure black) and a black grain that only darkens. Darkening is
 * proportional to what is underneath, so the grain shows on white areas like paper fibers and
 * leaves dark areas clean instead of covering them with noise.
 */
class PaperOverlayView(context: Context) : View(context) {

    /** 0..1. */
    var intensity = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            liftPaint.alpha = (MAX_LIFT_ALPHA * field).roundToInt()
            grainPaint.alpha = (255 * field).roundToInt() // The tile already holds the full-strength grain.
            invalidate()
        }

    /** 0..1 from the daytime tint to the evening one; null for no tint. */
    var warmth: Float? = null
        set(value) {
            field = value
            updateWarmTint()
        }

    /** Multiplies the warm tint: 1 is the standard one, 2 the strongest. */
    var warmStrength = 1f
        set(value) {
            field = value.coerceIn(0f, 2f)
            updateWarmTint()
        }

    /** Extra dim shade: 0 is none, 1 the standard one, 2 the darkest. */
    var dim = 0f
        set(value) {
            field = value.coerceIn(0f, 2f)
            dimPaint.alpha = (DIM_ALPHA * field).roundToInt()
            invalidate()
        }

    private fun updateWarmTint() {
        val tint = warmth?.let { DAY_TINT_ALPHA + (NIGHT_TINT_ALPHA - DAY_TINT_ALPHA) * it } ?: 0f
        warmPaint.alpha = (tint * warmStrength).roundToInt()
        invalidate()
    }

    var paperType = PaperType.ROUGH
        set(value) {
            if (field == value) return
            field = value
            grainPaint.shader = grainShader(value)
            invalidate()
        }

    private val warmPaint = Paint().apply { color = WARM_TINT; alpha = 0 }
    private val dimPaint = Paint().apply { color = Color.BLACK; alpha = 0 }
    private val liftPaint = Paint().apply { color = PAPER_TINT; alpha = 0 }

    // One grain cell per dp, so the texture has the same physical size on every screen density.
    private val grainPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = grainShader(paperType) }

    // One grain cell per dp, so the texture has the same physical size on every screen density.
    private fun grainShader(type: PaperType) =
        BitmapShader(paperTile(type), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            val density = resources.displayMetrics.density
            setLocalMatrix(Matrix().apply { setScale(density, density) })
        }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPaint(liftPaint)
        canvas.drawPaint(grainPaint)
        canvas.drawPaint(warmPaint)
        canvas.drawPaint(dimPaint)
    }

    internal companion object {
        const val TILE = 256
        const val MAX_LIFT_ALPHA = 26 // ~10%: blacks become a deep gray, like e-ink.
        const val MAX_GRAIN_ALPHA = 41 // ~16% darkening at the darkest fiber.
        const val DAY_TINT_ALPHA = 18
        const val NIGHT_TINT_ALPHA = 56
        const val DIM_ALPHA = 80
        const val FLECKS = 260
        val WARM_TINT = Color.rgb(255, 130, 0)
        const val SEED = 7 // Same texture on every start, so it never "jumps".
        val PAPER_TINT = Color.rgb(255, 236, 200)

        /** Fibers over soft clouds, the uneven formation of real paper; each type mixes them its way. */
        fun paperTile(type: PaperType): Bitmap {
            val random = Random(SEED)
            val coarse = valueNoise(random, cell = 32)
            val fine = valueNoise(random, cell = 8)
            val darkness = FloatArray(TILE * TILE) { i ->
                // Cubed: most fibers are faint and a few are dark specks.
                val fiber = random.nextFloat().let { it * it * it }
                val cloud = 0.6f * coarse[i] + 0.4f * fine[i]
                when (type) {
                    PaperType.SMOOTH -> 0.15f * fiber + 0.3f * cloud
                    PaperType.ROUGH -> 0.55f * fiber + 0.45f * cloud
                    PaperType.LAID -> 0.3f * fiber + 0.25f * cloud + laidLines(i % TILE, i / TILE)
                    PaperType.RECYCLED -> 0.4f * fiber + 0.35f * cloud
                }
            }
            if (type == PaperType.RECYCLED) addFlecks(darkness, random)
            val pixels = IntArray(TILE * TILE) { i ->
                Color.argb((MAX_GRAIN_ALPHA * darkness[i].coerceIn(0f, 1f)).roundToInt(), 0, 0, 0)
            }
            return Bitmap.createBitmap(pixels, TILE, TILE, Bitmap.Config.ARGB_8888)
        }

        /** The mold wires of laid paper: close horizontal lines crossed by sparse vertical chain lines. */
        fun laidLines(x: Int, y: Int) = (if (y % 4 == 0) 0.4f else 0f) + (if (x % 32 == 0) 0.3f else 0f)

        /** Short dark strokes, the leftovers of recycled pulp. */
        fun addFlecks(darkness: FloatArray, random: Random) = repeat(FLECKS) {
            var x = random.nextInt(TILE)
            var y = random.nextInt(TILE)
            val dx = random.nextInt(-1, 2)
            val dy = random.nextInt(-1, 2)
            repeat(random.nextInt(1, 5)) {
                darkness[y * TILE + x] = 1f
                x = (x + dx).mod(TILE)
                y = (y + dy).mod(TILE)
            }
        }

        /** Smooth noise on a [cell]-sized lattice that wraps at the tile edges, so repeats leave no seams. */
        fun valueNoise(random: Random, cell: Int): FloatArray {
            val n = TILE / cell
            val lattice = FloatArray(n * n) { random.nextFloat() }
            fun at(x: Int, y: Int) = lattice[(y % n) * n + x % n]
            fun smooth(t: Float) = t * t * (3 - 2 * t)
            fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
            return FloatArray(TILE * TILE) { i ->
                val x = i % TILE
                val y = i / TILE
                val gx = x / cell
                val gy = y / cell
                val fx = smooth(x % cell / cell.toFloat())
                val fy = smooth(y % cell / cell.toFloat())
                lerp(lerp(at(gx, gy), at(gx + 1, gy), fx), lerp(at(gx, gy + 1), at(gx + 1, gy + 1), fx), fy)
            }
        }
    }
}
