package me.magnum.melonds.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Fondo del tema Galaxia: dos capas de nebulosa que navegan despacio, y estrellas. */
class GalaxyBackground(context: Context) {

    private class Star(val x: Float, val y: Float, val seed: Float, val layer: Int)

    private val density = context.resources.displayMetrics.density
    private val random = Random(7)
    private val stars = List(190) { Star(random.nextFloat(), random.nextFloat(), random.nextFloat(), it % 3) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val matrix = Matrix()
    private val oval = RectF()

    // Las nebulosas se calculan una sola vez; se repiten sin que se vean las orillas
    private val nebula = BitmapShader(nebulaBitmap(11, Color.rgb(54, 94, 248), Color.rgb(112, 178, 255), 0.505f, 0.24f), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    private val violet = BitmapShader(nebulaBitmap(29, Color.rgb(68, 40, 180), Color.rgb(128, 74, 232), 0.43f, 0.30f), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    private var sky: LinearGradient? = null
    private var skyHeight = 0

    private fun dp(value: Float) = value * density

    fun draw(canvas: Canvas, width: Int, height: Int, screens: List<Rect>) {
        if (width <= 0 || height <= 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val t = (SystemClock.uptimeMillis() % 3_600_000L) / 1000f

        canvas.save()
        // Las pantallas quedan libres para que se vea el juego
        screens.forEach { screen ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                path.rewind()
                path.addRoundRect(RectF(screen), dp(10f), dp(10f), Path.Direction.CW)
                canvas.clipOutPath(path)
            } else {
                @Suppress("DEPRECATION")
                canvas.clipRect(screen, Region.Op.DIFFERENCE)
            }
        }

        drawSky(canvas, w, h, t)
        drawStars(canvas, w, h, t)
        drawShootingStar(canvas, w, h, t)
        screens.forEach { drawFrame(canvas, it) }
        canvas.restore()
    }

    private fun drawSky(canvas: Canvas, w: Float, h: Float, t: Float) {
        if (sky == null || skyHeight != h.toInt()) {
            sky = LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.rgb(7, 11, 45), Color.rgb(13, 18, 66), Color.rgb(9, 13, 54)), null, Shader.TileMode.CLAMP)
            skyHeight = h.toInt()
        }
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = sky
        canvas.drawRect(0f, 0f, w, h, paint)

        val size = max(w, h)
        drawNebula(canvas, w, h, violet, size * 1.25f / NEBULA, -t * dp(4f), t * dp(2f), 225)
        drawNebula(canvas, w, h, nebula, size * 0.85f / NEBULA, t * dp(7f), -t * dp(3.5f), 245)
        paint.shader = null
        paint.alpha = 255
    }

    private fun drawNebula(canvas: Canvas, w: Float, h: Float, shader: BitmapShader, scale: Float, x: Float, y: Float, alpha: Int) {
        // Nubes estiradas en diagonal, como brazos de una galaxia
        val wide = scale * 1.5f
        val thin = scale * 0.7f
        matrix.setScale(wide, thin)
        matrix.postTranslate(x % (NEBULA * wide), y % (NEBULA * thin))
        matrix.postRotate(-35f)
        shader.setLocalMatrix(matrix)
        paint.shader = null
        paint.shader = shader
        paint.alpha = alpha
        paint.isFilterBitmap = true
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun drawStars(canvas: Canvas, w: Float, h: Float, t: Float) {
        paint.style = Paint.Style.FILL
        stars.forEachIndexed { index, star ->
            // Las capas cercanas avanzan mas rapido, y eso da profundidad
            val speed = dp(3f + star.layer * 5f)
            val x = wrap(star.x * w - t * speed, w)
            val y = wrap(star.y * h + t * speed * 0.45f, h)
            val twinkle = 0.5f + 0.5f * sin(t * (0.8f + star.seed * 2f) + star.seed * 30f)
            if (index % 17 == 0) {
                paint.color = Color.argb((140 + 115 * twinkle).toInt(), 214, 218, 255)
                sparkle(canvas, x, y, dp(4f + 5f * star.seed) * (0.75f + 0.25f * twinkle))
            } else {
                paint.color = Color.argb((60 + 180 * twinkle).toInt(), 200, 214, 255)
                canvas.drawCircle(x, y, dp(0.5f + star.layer * 0.45f + star.seed * 0.6f), paint)
            }
        }
    }

    private fun drawShootingStar(canvas: Canvas, w: Float, h: Float, t: Float) {
        val period = 6.5f
        val progress = (t % period) / 1.1f
        if (progress > 1f) return
        val seeded = Random((t / period).toInt())
        val x = w * (0.4f + 0.6f * seeded.nextFloat()) - w * 0.5f * progress
        val y = h * 0.6f * seeded.nextFloat() + h * 0.16f * progress
        val fade = sin(progress * PI.toFloat())
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (part in 0 until 8) {
            paint.strokeWidth = dp(2.6f - part * 0.28f)
            paint.color = Color.argb(((220 - part * 26) * fade).toInt(), 205, 225, 255)
            canvas.drawLine(x + dp(9f) * part, y - dp(4f) * part, x + dp(9f) * (part + 1), y - dp(4f) * (part + 1), paint)
        }
        paint.strokeCap = Paint.Cap.BUTT
        paint.style = Paint.Style.FILL
    }

    /** Marco brillante alrededor de cada pantalla. */
    private fun drawFrame(canvas: Canvas, screen: Rect) {
        oval.set(screen.left - dp(2f), screen.top - dp(2f), screen.right + dp(2f), screen.bottom + dp(2f))
        paint.style = Paint.Style.STROKE
        listOf(13f to 30, 8f to 55, 4.5f to 110).forEach { (width, alpha) ->
            paint.strokeWidth = dp(width)
            paint.color = Color.argb(alpha, 112, 132, 240)
            canvas.drawRoundRect(oval, dp(12f), dp(12f), paint)
        }
        paint.strokeWidth = dp(2.4f)
        paint.color = Color.rgb(150, 160, 244)
        canvas.drawRoundRect(oval, dp(12f), dp(12f), paint)
        paint.style = Paint.Style.FILL
    }

    private fun sparkle(canvas: Canvas, x: Float, y: Float, big: Float) {
        val small = big * 0.18f
        path.rewind()
        path.moveTo(x, y - big)
        path.quadTo(x + small, y - small, x + big, y)
        path.quadTo(x + small, y + small, x, y + big)
        path.quadTo(x - small, y + small, x - big, y)
        path.quadTo(x - small, y - small, x, y - big)
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun wrap(value: Float, limit: Float) = ((value % limit) + limit) % limit

    private fun nebulaBitmap(seed: Int, color: Int, core: Int, floor: Float, range: Float): Bitmap {
        val values = Random(seed)
        val lattice = FloatArray(128 * 128) { values.nextFloat() }

        // Ruido suave que se repite cada "period" celdas
        fun noise(x: Float, y: Float, period: Int): Float {
            val x0 = x.toInt()
            val y0 = y.toInt()
            val fx = x - x0
            val fy = y - y0
            val sx = fx * fx * (3f - 2f * fx)
            val sy = fy * fy * (3f - 2f * fy)
            fun at(i: Int, j: Int) = lattice[(j % period) * 128 + (i % period)]
            val a = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * sx
            val b = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * sx
            return a + (b - a) * sy
        }

        val pixels = IntArray(NEBULA * NEBULA)
        for (py in 0 until NEBULA) {
            for (px in 0 until NEBULA) {
                var sum = 0f
                var weight = 0.5f
                var period = 4
                repeat(6) {
                    sum += noise(px * period / NEBULA.toFloat(), py * period / NEBULA.toFloat(), period) * weight
                    weight *= 0.55f
                    period *= 2
                }
                val cloud = ((sum - floor) / range).coerceIn(0f, 1f)
                val bright = ((cloud - 0.55f) / 0.45f).coerceIn(0f, 1f)
                fun mix(from: Int, to: Int) = (from + (to - from) * bright).toInt()
                pixels[py * NEBULA + px] = Color.argb(
                    (min(1f, cloud * cloud * (3f - 2f * cloud)) * 235).toInt(),
                    mix(Color.red(color), Color.red(core)),
                    mix(Color.green(color), Color.green(core)),
                    mix(Color.blue(color), Color.blue(core)),
                )
            }
        }
        return Bitmap.createBitmap(pixels, NEBULA, NEBULA, Bitmap.Config.ARGB_8888)
    }

    private companion object {
        const val NEBULA = 256
    }
}
