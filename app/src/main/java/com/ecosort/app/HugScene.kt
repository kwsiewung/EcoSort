package com.ecosort.app

import android.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as HeroRect
import kotlin.math.*
import com.ecosort.app.HugFrame.*

internal enum class HugFrame(val resource: Int) {
    Sprout(R.drawable.intro_sprout), Closed(R.drawable.intro_bin_closed),
    Open(R.drawable.intro_bin_open), Full(R.drawable.intro_bin_filled),
    Bottle(R.drawable.intro_bottle),
    Can(R.drawable.intro_can), Paper(R.drawable.intro_cardboard),
    Happy(R.drawable.intro_earth_happy),
    Squeeze(R.drawable.intro_hug_06),
    Hug(R.drawable.intro_hug_08),
    Heart(R.drawable.intro_heart), Star(R.drawable.intro_stars), Leaf(R.drawable.intro_leaf),
    Hero(R.drawable.welcome_earth_hug)
}

internal fun smooth(t: Float, start: Float, end: Float): Float {
    val x = ((t - start) / (end - start)).coerceIn(0f, 1f)
    return x * x * (3 - 2 * x)
}

private fun arc(x: Float) = 4 * x * (1 - x)
private fun mix(a: Float, b: Float, x: Float) = a + (b - a) * x
private fun beat(t: Float, at: Float, length: Float) =
    arc(smooth(t, at, at + length))

/** Stage coordinates are independent of density. All actors use bottom-centre anchors. */
internal class HugScene(private val images: List<Bitmap>) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private val mask = Path()
    private val shadow = Paint().apply {
        shader = RadialGradient(0f, 0f, 1f, 0x60553C18, 0x00553C18, Shader.TileMode.CLAMP)
    }
    private val glow = Paint().apply {
        shader = RadialGradient(180f, 290f, 290f, 0xFFFFFCF0.toInt(), 0xFFFFE5AC.toInt(), Shader.TileMode.CLAMP)
    }
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-rounded", Typeface.BOLD)
        textSize = 47f
        textAlign = Paint.Align.CENTER
        color = 0xFF105438.toInt()
    }
    private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textSize = 14f
        textAlign = Paint.Align.CENTER
        color = 0xFF315D44.toInt()
    }
    private val dust = HugParticles()
    private var seedHeight = 0f
    private var seedFoot = 0f
    private var time = 0f

    private fun Canvas.sprite(key: HugFrame, x: Float, foot: Float, height: Float,
                              turn: Float = 0f, opacity: Float = 1f, widthScale: Float = 1f) {
        if (opacity <= 0f || height <= 0f) return
        val bitmap = images[key.ordinal]
        val half = height * bitmap.width / bitmap.height * widthScale * .5f
        dst.set(x - half, foot - height, x + half, foot)
        paint.alpha = (opacity.coerceIn(0f, 1f) * 255).roundToInt()
        if (turn != 0f) { save(); rotate(turn, x, foot - height * .5f) }
        drawBitmap(bitmap, null, dst, paint)
        if (turn != 0f) restore()
    }

    private fun Canvas.ground(x: Float, width: Float, strength: Float) {
        save()
        translate(x, 359f)
        scale(width, 10f)
        shadow.alpha = (255 * strength.coerceIn(0f, 1f)).toInt()
        drawCircle(0f, 0f, 1f, shadow)
        restore()
    }

    private fun Canvas.toss(key: HugFrame, start: Float, duration: Float, from: Float,
                            lift: Float, spin: Float, end: Float) {
        val u = (time - start) / duration
        if (u !in 0f..1f) return
        val x = mix(from, end, u)
        val foot = mix(258f, 265f, u) - lift * arc(u)
        val height = 51f * (.52f + .55f * arc(u)) * (1 - smooth(u, .85f, 1f))
        sprite(key, x, foot, height, spin * (1 - u) + sin(u * 6.28f) * 12f, smooth(u, 0f, .1f))
    }

    private fun Canvas.actors() {
        val t = time
        // The sprout settles as the bin arrives. Subsequent actions overlap.
        val enter = smooth(t, .16f, .68f)
        val jump = arc(enter)
        val plant = smooth(t, 0f, .32f)
        val peek = smooth(t, 1.34f, 1.94f)
        val lean = smooth(t, 1.89f, 2.26f)
        val join = smooth(t, 2.13f, 2.24f)
        val x = 180f + 53f * peek - 11f * lean
        ground(x, 32f + 55f * enter + 45f * lean, plant * (1f - .55f * jump))
        sprite(Sprout, 180f - 83f * enter, mix(seedFoot, 360f, plant),
            mix(seedHeight, 44f, plant) + 6f * beat(t, .22f, .21f) - 16f * enter,
            -9f * beat(t, .1f, .34f), 1f - peek)

        if (join < 1f) {
            if (peek > 0f) {
                val globeX = 190f - 73f * peek + 27f * lean
                val globeFoot = 342f - 42f * peek + 18f * lean
                ground(globeX, 78f, .45f * peek * (1f - join))
                sprite(Happy, globeX, globeFoot, 74f + 81f * peek + 24f * lean,
                    -9f * peek + 13f * lean, smooth(t, 1.34f, 1.51f) * (1f - join))
            }
            val squash = .14f * beat(t, .62f, .2f) - .055f * beat(t, .8f, .17f) +
                .045f * beat(t, 1.07f, .15f) + .065f * beat(t, 1.32f, .19f)
            val base = 360f - 65f * jump - 10f * beat(t, 1.88f, .36f)
            val h = (146f + 26f * smooth(t, .68f, .84f) - 12f * peek + 12f * lean) * (1 - squash)
            val angle = -16f * jump + 5f * beat(t, .62f, .22f) + 6f * lean
            val binX = x + 226f * (1 - enter)
            val open = smooth(t, .71f, .81f)
            val filled = smooth(t, 1.36f, 1.46f)
            val wide = (1 + squash) / (1 - squash)
            sprite(Closed, binX, base, h, angle, 1 - open * open, wide)
            sprite(Open, binX, base, h, angle, open * (1 - filled * filled), wide)
            sprite(Full, binX, base, h, angle, filled * (1 - join * join), wide)
            toss(Bottle, .73f, .46f, 9f, 112f, -50f, 149f)
            toss(Can, .84f, .47f, 276f, 134f, 80f, 178f)
            toss(Paper, .96f, .49f, 360f, 105f, 50f, 209f)
        }

        if (join > 0f) {
            val settle = smooth(t, 2.46f, 2.61f)
            val push = beat(t, 2.18f, .22f) - .4f * beat(t, 2.39f, .22f)
            val height = 223f - push * 10f + sin((t - 2.6f) * 5f) * 1.6f
            sprite(Squeeze, 180f, 360f, height, -2f * push, join * (1 - settle * settle), 1 + push * .085f)
            sprite(Hug, 180f, 360f, height, opacity = settle)
            for (i in 0..1) {
                val u = ((t - 2.17f - .09f * i) / .63f).coerceIn(0f, 1f)
                sprite(Heart, 241f + i * 24f + 13f * u, 182f - u * 74f + i * 12f,
                    (27f - 7f * i) * smooth(u,0f,.23f), -12f + 25f*u, 1 - smooth(u,.64f,1f))
            }
        }
    }

    fun render(canvas: Canvas, width: Float, height: Float, seconds: Float, bounds: HeroRect, offset: Offset) = with(canvas) {
        time = seconds
        val t = time
        val move = smooth(t, INTRO_EXIT, INTRO_DURATION)
        val hasHero = bounds.width > 0f && bounds.height > 0f
        val fade = smooth(t, INTRO_EXIT, if (hasHero) 3.52f else INTRO_DURATION)
        val fit = min(width / 360f, height / 570f)
        val zoom = 1f + .035f * smooth(t, 1.94f, 2.65f)
        val cx = if (hasHero) mix(width / 2, bounds.center.x - offset.x, move) else width / 2
        val cy = if (hasHero) mix(height * .447f, bounds.center.y - offset.y, move) else height * .447f
        val scale = if (hasHero) mix(fit * zoom, bounds.width / 280f, move) else fit * zoom
        save()
        translate(cx, cy)
        scale(scale, scale)
        translate(-180f, -249f)
        seedHeight = 57f * density / 160f / scale
        seedFoot = 249f + (height / 2 - cy) / scale + seedHeight / 2
        glow.alpha = ((1 - fade) * 255).toInt()
        if (fade < 1f) drawRect(180f - cx / scale, 249f - cy / scale, 180f + (width - cx) / scale, 249f + (height - cy) / scale, glow)
        val reveal = smooth(t, 2.42f, 2.71f)
        val blend = if (hasHero) smooth(t, 3.18f, 3.48f) else fade
        if (blend < 1f) {
            if (blend > 0f) saveLayerAlpha(0f, 65f, 360f, 473f, ((1 - blend) * 255).toInt())
            actors()
            dust.draw(this, images, t)
            if (blend > 0f) restore()
        }
        if (hasHero && blend > 0f) {
            save()
            mask.rewind()
            mask.addCircle(180f,249f,140f,Path.Direction.CW)
            clipPath(mask)
            sprite(Hero, 180f, 389f, 280f, opacity = blend)
            restore()
        }
        if (reveal > 0f && t < 3.25f) {
            val opacity = 1 - smooth(t, INTRO_EXIT, 3.25f)
            title.alpha = (255 * reveal * opacity).toInt()
            caption.alpha = (255 * smooth(t, 2.51f, 2.8f) * opacity).toInt()
            drawText("EcoSort", 180f, 426f - 12f * reveal - 3f * beat(t, 2.58f, .21f), title)
            drawText("Sort smarter. Recycle better. Live greener.", 180f, 442f, caption)
        }
        restore()
    }
}
