// Partita fork: background tint taken from the cover of the track that is playing.
package com.eddyizm.tempus.fork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.palette.graphics.Palette
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.eddyizm.tempus.glide.CustomGlideRequest
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object CoverTint {
    private val tint = MutableLiveData<Int?>(null)
    private var coverId: String? = null

    /** Raw colour picked from the current cover, or null for the neutral background. */
    @JvmStatic
    val color: LiveData<Int?> get() = tint

    /** Called by the player whenever the cover of the current item changes. */
    @JvmStatic
    fun update(context: Context, coverArtId: String?) {
        if (coverArtId == coverId) return
        coverId = coverArtId
        if (coverArtId.isNullOrEmpty()) {
            tint.postValue(null)
            return
        }
        CustomGlideRequest.Builder
            .from(context.applicationContext, coverArtId, CustomGlideRequest.ResourceType.Song)
            .build()
            .into(object : CustomTarget<Drawable>(SAMPLE_PX, SAMPLE_PX) {
                override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                    if (coverArtId != coverId) return
                    Palette.from(toBitmap(resource)).generate { palette ->
                        if (coverArtId != coverId) return@generate
                        val swatch = palette?.vibrantSwatch ?: palette?.dominantSwatch
                        tint.postValue(swatch?.rgb?.takeUnless { TintMath.isDull(it) })
                    }
                }

                override fun onLoadFailed(errorDrawable: Drawable?) {
                    if (coverArtId == coverId) tint.postValue(null)
                }

                override fun onLoadCleared(placeholder: Drawable?) = Unit
            })
    }

    private fun toBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val bitmap = Bitmap.createBitmap(SAMPLE_PX, SAMPLE_PX, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, SAMPLE_PX, SAMPLE_PX)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private const val SAMPLE_PX = 96
}

/** Colour arithmetic on packed ARGB ints, without Android classes so it can be unit tested. */
object TintMath {
    /** Grey, nearly black or nearly white covers give the neutral background instead. */
    @JvmStatic
    fun isDull(rgb: Int): Boolean {
        val (_, s, l) = toHsl(rgb)
        return s < 0.18f || l < 0.08f || l > 0.94f
    }

    /**
     * Top colour of the background gradient: the cover's hue, saturation capped so it never
     * glows, lightness fixed so grey text (75 % opaque) keeps 4.5:1 (dark theme 0.16, light theme 0.88).
     */
    @JvmStatic
    fun gradientTop(rgb: Int, darkTheme: Boolean): Int {
        val (h, s, _) = toHsl(rgb)
        return if (darkTheme) fromHsl(h, s.coerceIn(0.35f, 0.70f), 0.16f)
        else fromHsl(h, s.coerceIn(0.30f, 0.65f), 0.88f)
    }

    /** [fg] drawn at [alpha] over [bg], as an opaque colour. */
    @JvmStatic
    fun blend(fg: Int, bg: Int, alpha: Float): Int {
        fun channel(shift: Int) = ((fg shr shift and 0xFF) * alpha + (bg shr shift and 0xFF) * (1 - alpha)).toInt()
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    /** WCAG contrast ratio between two opaque colours. */
    @JvmStatic
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun luminance(rgb: Int): Double {
        fun linear(shift: Int): Double {
            val c = (rgb shr shift and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
    }

    @JvmStatic
    fun toHsl(rgb: Int): Triple<Float, Float, Float> {
        val r = (rgb shr 16 and 0xFF) / 255f
        val g = (rgb shr 8 and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) / 2f
        if (maxC == minC) return Triple(0f, 0f, l)
        val d = maxC - minC
        val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val h = when (maxC) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f))
            g -> ((b - r) / d + 2f)
            else -> ((r - g) / d + 4f)
        } * 60f
        return Triple(h, s, l)
    }

    @JvmStatic
    fun fromHsl(h: Float, s: Float, l: Float): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun channel(v: Float) = ((v + m) * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }
}
