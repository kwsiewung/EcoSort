package com.ecosort.app

import android.graphics.*
import kotlin.math.*

/** Seeded paths keep the burst deterministic without creating objects during playback. */
internal class HugParticles {
    private class Spark(val start: Float, val life: Float, val x: Float, val y: Float,
                        val dx: Float, val dy: Float, val size: Float, val leaf: Boolean)
    private val sparks = Array(16) { i ->
        val angle = i * 2.39996f
        val radius = 48f + (i * 37 % 47)
        if (i < 6) Spark(.66f + i % 3 * .03f, .46f, 180f, 355f,
            if (i % 2 == 0) radius + 38 else -radius - 38, -62f - i % 4 * 11, 11f, i % 3 == 0)
        else Spark(2.17f + i % 5 * .056f, .68f, 180f + cos(angle) * 74, 248f + sin(angle) * 70,
            cos(angle) * radius, sin(angle) * radius - 29, if (i % 4 == 0) 21f else 15f, i % 5 == 0)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()
    fun draw(canvas: Canvas, images: List<Bitmap>, t: Float) {
        for (p in sparks) {
            val u = (t - p.start) / p.life
            if (u <= 0 || u >= 1) continue
            val path = u * (2 - u)
            val brightness = sin(Math.PI.toFloat() * u)
            val x = p.x + p.dx * path
            val y = p.y + p.dy * path + 39f * u * u
            val radius = p.size * .5f * sqrt(brightness)
            val image = images[if (p.leaf) HugFrame.Leaf.ordinal else HugFrame.Star.ordinal]
            paint.alpha = (255f * brightness).toInt()
            val half = radius * image.width / image.height
            rect.set(x-half,y-radius,x+half,y+radius)
            canvas.save()
            canvas.rotate(u * (if (p.leaf) 210f else 95f), x,y)
            canvas.drawBitmap(image,null,rect,paint)
            canvas.restore()
        }
    }
}
