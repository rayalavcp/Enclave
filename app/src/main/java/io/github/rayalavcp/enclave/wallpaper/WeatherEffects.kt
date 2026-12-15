package io.github.rayalavcp.enclave.wallpaper

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import io.github.rayalavcp.enclave.data.Effect
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Gentle weather drawn over a scene. Call [step] once per frame with the time since the
 * last frame, then [draw]. Pure Canvas code, so it can also render a still preview.
 */
class WeatherEffects(private val effect: Effect, private val width: Int, private val height: Int, private val dark: Boolean) {
    private class P(var x: Float, var y: Float, var vx: Float, var vy: Float, var size: Float, var phase: Float)

    private val rnd = Random(7)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var time = 0f
    private val u = width / 400f // scale: 1 unit ≈ 1 dp on a 400 dp-wide phone

    private val particles: List<P> = List(
        when (effect) {
            Effect.NONE, Effect.WEATHER -> 0; Effect.RAIN -> 90; Effect.SNOW -> 70
            Effect.FOG -> 7; Effect.STARS -> 80; Effect.FIREFLIES -> 18
        }
    ) { spawn(initial = true) }

    private fun spawn(initial: Boolean): P {
        val x = rnd.nextFloat() * width
        return when (effect) {
            Effect.RAIN -> P(x, if (initial) rnd.nextFloat() * height else -20 * u, -60 * u, (700 + rnd.nextFloat() * 300) * u, (10 + rnd.nextFloat() * 10) * u, 0f)
            Effect.SNOW -> P(x, if (initial) rnd.nextFloat() * height else -10 * u, 0f, (25 + rnd.nextFloat() * 35) * u, (1.5f + rnd.nextFloat() * 2.5f) * u, rnd.nextFloat() * 6f)
            Effect.FOG -> P(x, height * (0.35f + rnd.nextFloat() * 0.6f), (6 + rnd.nextFloat() * 10) * u, 0f, (140 + rnd.nextFloat() * 120) * u, 0f)
            Effect.STARS -> P(x, rnd.nextFloat() * height * 0.55f, 0f, 0f, (0.7f + rnd.nextFloat() * 1.3f) * u, rnd.nextFloat() * 6f)
            Effect.FIREFLIES -> P(x, height * (0.5f + rnd.nextFloat() * 0.45f), 0f, 0f, (2 + rnd.nextFloat() * 2) * u, rnd.nextFloat() * 6f)
            Effect.NONE, Effect.WEATHER -> P(0f, 0f, 0f, 0f, 0f, 0f)
        }
    }

    /** True if this effect moves (worth animating). */
    val animated: Boolean get() = particles.isNotEmpty()

    fun step(dt: Float) {
        time += dt
        for (p in particles) {
            when (effect) {
                Effect.RAIN -> { p.x += p.vx * dt; p.y += p.vy * dt; if (p.y > height) reset(p) }
                Effect.SNOW -> {
                    p.y += p.vy * dt
                    p.x += sin(time * 0.8f + p.phase) * 12 * u * dt
                    if (p.y > height) reset(p)
                }
                Effect.FOG -> { p.x += p.vx * dt; if (p.x - p.size > width) p.x = -p.size }
                Effect.FIREFLIES -> {
                    p.x += cos(time * 0.5f + p.phase) * 14 * u * dt
                    p.y += sin(time * 0.7f + p.phase * 1.3f) * 10 * u * dt
                }
                else -> Unit
            }
        }
    }

    private fun reset(p: P) {
        val n = spawn(initial = false)
        p.x = n.x; p.y = n.y; p.vx = n.vx; p.vy = n.vy; p.size = n.size; p.phase = n.phase
    }

    fun draw(canvas: Canvas) {
        val light = if (dark) 0xFFFFFFFF.toInt() else 0xFF5A6B7A.toInt()
        for (p in particles) when (effect) {
            Effect.RAIN -> {
                paint.color = light; paint.alpha = if (dark) 70 else 90; paint.strokeWidth = 1.2f * u
                val len = p.size / p.vy
                canvas.drawLine(p.x, p.y, p.x - p.vx * len, p.y - p.size, paint)
            }
            Effect.SNOW -> {
                paint.color = if (dark) 0xFFFFFFFF.toInt() else 0xFFFFFFFF.toInt(); paint.alpha = if (dark) 200 else 230
                canvas.drawCircle(p.x, p.y, p.size, paint)
                if (!dark) { paint.color = 0xFF9AA8B5.toInt(); paint.alpha = 60; canvas.drawCircle(p.x, p.y, p.size + 0.6f * u, paint.apply { style = Paint.Style.STROKE; strokeWidth = 0.6f * u }); paint.style = Paint.Style.FILL }
            }
            Effect.FOG -> {
                val c = if (dark) 0x22FFFFFF else 0x55FFFFFF
                paint.shader = RadialGradient(p.x, p.y, p.size, c, 0x00FFFFFF, Shader.TileMode.CLAMP)
                canvas.drawCircle(p.x, p.y, p.size, paint)
                paint.shader = null
            }
            Effect.STARS -> {
                val twinkle = 0.55f + 0.45f * sin(time * 1.6f + p.phase)
                paint.color = light; paint.alpha = ((if (dark) 230 else 120) * twinkle).toInt()
                canvas.drawCircle(p.x, p.y, p.size, paint)
            }
            Effect.FIREFLIES -> {
                val glow = 0.4f + 0.6f * ((sin(time * 1.2f + p.phase) + 1) / 2)
                val core = if (dark) 0xFFF3E7A1.toInt() else 0xFFE0B44C.toInt()
                paint.shader = RadialGradient(p.x, p.y, p.size * 5, (core and 0x00FFFFFF) or ((110 * glow).toInt() shl 24),
                    core and 0x00FFFFFF, Shader.TileMode.CLAMP)
                canvas.drawCircle(p.x, p.y, p.size * 5, paint)
                paint.shader = null
                paint.color = core; paint.alpha = (255 * glow).toInt()
                canvas.drawCircle(p.x, p.y, p.size, paint)
            }
            Effect.NONE, Effect.WEATHER -> Unit
        }
    }

    companion object {
        /** A still frame, a few seconds into the animation (for previews and thumbnails). */
        fun still(canvas: Canvas, effect: Effect, w: Int, h: Int, dark: Boolean) {
            val fx = WeatherEffects(effect, w, h, dark)
            repeat(30) { fx.step(0.1f) }
            fx.draw(canvas)
        }
    }
}
