/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breezy Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import org.breezyweather.ui.theme.weatherView.WeatherView

/**
 * Mountain lake with a static sky and one rigid ground layer. The ground can rotate around the
 * midpoint of the waterline using the wallpaper renderer's existing smoothed gravity angle.
 * Paths and shaders are prepared once per scene; drawing without rotation is the neutral background.
 */
internal class LandscapeWallpaperBackground(
    @WeatherView.WeatherKindRule weatherKind: Int,
    daytime: Boolean,
) : Drawable() {

    private data class Palette(
        val skyTop: Int,
        val skyBottom: Int,
        val mountain: Int,
        val water: Int,
        val forest: Int,
        val grass: Int,
        val snow: Int,
    )

    private data class Layer(val path: Path, val color: Int)

    private val palette = paletteFor(weatherKind, daytime)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var drawableAlpha = 255
    private val sky = LinearGradient(
        0f, 0f, 0f, 640f,
        palette.skyTop, palette.skyBottom,
        Shader.TileMode.CLAMP
    )
    private val water = LinearGradient(
        0f, 640f, 0f, 800f,
        mix(palette.water, palette.skyBottom, 0.26f), palette.water,
        Shader.TileMode.CLAMP
    )

    private val layers = buildList {
        fun layer(color: Int, draw: Path.() -> Unit) {
            add(Layer(Path().apply(draw), color))
        }

        // Distant ridges and faceted mountain slopes.
        layer(mix(palette.mountain, palette.skyBottom, 0.55f)) {
            moveTo(EDGE_LEFT, 577f); lineTo(0f, 577f); lineTo(34f, 566f); lineTo(92f, 546f)
            lineTo(144f, 566f); lineTo(194f, 554f); lineTo(262f, 523f)
            lineTo(306f, 543f); lineTo(360f, 552f); lineTo(EDGE_RIGHT, 552f)
            lineTo(EDGE_RIGHT, 641f); lineTo(EDGE_LEFT, 641f); close()
        }
        layer(palette.mountain) {
            moveTo(EDGE_LEFT, 601f); lineTo(0f, 601f); lineTo(77f, 580f); lineTo(133f, 594f)
            lineTo(201f, 556f); lineTo(274f, 515f); lineTo(312f, 533f)
            lineTo(329f, 530f); lineTo(360f, 546f); lineTo(EDGE_RIGHT, 546f)
            lineTo(EDGE_RIGHT, 641f); lineTo(EDGE_LEFT, 641f); close()
        }
        layer(mix(palette.mountain, palette.forest, 0.24f)) {
            moveTo(274f, 515f); lineTo(256f, 555f); lineTo(285f, 566f)
            lineTo(217f, 603f); lineTo(360f, 641f); lineTo(EDGE_RIGHT, 641f)
            lineTo(EDGE_RIGHT, 546f); lineTo(360f, 546f)
            lineTo(329f, 530f); lineTo(312f, 533f); close()
        }
        layer(palette.snow) {
            moveTo(274f, 515f); lineTo(261f, 524f); lineTo(216f, 546f)
            lineTo(190f, 563f); lineTo(228f, 548f); lineTo(218f, 559f)
            lineTo(258f, 541f); lineTo(283f, 534f); lineTo(276f, 526f); close()
            moveTo(92f, 546f); lineTo(78f, 551f); lineTo(47f, 565f)
            lineTo(67f, 560f); lineTo(61f, 566f); lineTo(87f, 555f); close()
        }
        layer(mix(palette.mountain, palette.forest, 0.52f)) {
            moveTo(EDGE_LEFT, 606f); lineTo(0f, 606f); quadTo(63f, 573f, 133f, 609f)
            quadTo(172f, 620f, 206f, 600f); quadTo(291f, 566f, 360f, 567f)
            lineTo(EDGE_RIGHT, 567f); lineTo(EDGE_RIGHT, 642f)
            lineTo(EDGE_LEFT, 642f); close()
        }
        layer(mix(palette.grass, palette.mountain, 0.34f)) {
            moveTo(EDGE_LEFT, 636f); lineTo(0f, 636f); quadTo(91f, 610f, 153f, 625f)
            quadTo(255f, 596f, 360f, 583f); lineTo(EDGE_RIGHT, 583f)
            lineTo(EDGE_RIGHT, 642f); lineTo(EDGE_LEFT, 642f); close()
        }

        // Two wooded shores. All trees are batched into a single path.
        layer(palette.forest) {
            for (i in 0..22) {
                val x = i * 5.5f
                val y = 640f - (22 - i) * 1.25f
                tree(x, y, 12f + (i % 4) * 3f)
            }
            for (i in 0..19) {
                val x = 260f + i * 5.5f
                val y = 640f - i * 0.95f
                tree(x, y, 10f + (i % 3) * 3f)
            }
            moveTo(EDGE_LEFT, 606f); lineTo(0f, 606f); quadTo(90f, 624f, 128f, 641f)
            lineTo(EDGE_LEFT, 641f); close()
            moveTo(260f, 641f); quadTo(310f, 628f, 360f, 620f)
            lineTo(EDGE_RIGHT, 620f); lineTo(EDGE_RIGHT, 641f); close()
        }
    }

    private val foreground = buildList {
        fun layer(color: Int, draw: Path.() -> Unit) {
            add(Layer(Path().apply(draw), color))
        }
        // Subdued static reflections; no extra weather particles or independent animation.
        layer(mix(palette.water, palette.skyBottom, 0.31f)) {
            moveTo(0f, 650f); lineTo(118f, 650f); lineTo(93f, 652f)
            lineTo(0f, 653f); close()
            moveTo(160f, 676f); lineTo(350f, 676f); lineTo(322f, 679f)
            lineTo(197f, 678f); close()
            moveTo(40f, 712f); lineTo(252f, 712f); lineTo(223f, 715f)
            lineTo(72f, 714f); close()
        }
        layer(mix(palette.water, palette.mountain, 0.42f)) {
            moveTo(125f, 656f); lineTo(194f, 666f); lineTo(274f, 699f)
            lineTo(314f, 687f); lineTo(360f, 676f); lineTo(360f, 658f)
            lineTo(280f, 665f); lineTo(208f, 656f); close()
        }
        layer(palette.grass) {
            moveTo(EDGE_LEFT, 724f); lineTo(0f, 724f)
            cubicTo(88f, 737f, 180f, 779f, 360f, 794f)
            lineTo(EDGE_RIGHT, 794f); lineTo(EDGE_RIGHT, EDGE_BOTTOM)
            lineTo(EDGE_LEFT, EDGE_BOTTOM); close()
        }
        layer(mix(palette.grass, palette.forest, 0.48f)) {
            moveTo(EDGE_LEFT, 755f); lineTo(0f, 755f)
            cubicTo(126f, 768f, 225f, 797f, 360f, 798f)
            lineTo(EDGE_RIGHT, 798f); lineTo(EDGE_RIGHT, EDGE_BOTTOM)
            lineTo(EDGE_LEFT, EDGE_BOTTOM); close()
            addOval(-12f, 707f, 25f, 737f, Path.Direction.CW)
            addOval(12f, 717f, 52f, 746f, Path.Direction.CW)
            addOval(328f, 766f, 379f, 800f, Path.Direction.CW)
        }
        layer(mix(palette.mountain, palette.snow, 0.25f)) {
            moveTo(30f, 758f); quadTo(39f, 742f, 53f, 748f)
            quadTo(64f, 752f, 71f, 766f); close()
        }
    }

    override fun draw(canvas: Canvas) {
        // A neutral still image for the system color extraction and non-animated rendering.
        drawSky(canvas)
        drawGround(canvas, 0f)
    }

    fun drawSky(canvas: Canvas) {
        if (bounds.isEmpty) return
        val save = canvas.save()
        try {
            canvas.clipRect(bounds)
            canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
            canvas.scale(bounds.width() / WIDTH, bounds.height() / HEIGHT)
            paint.alpha = drawableAlpha
            paint.shader = sky
            canvas.drawRect(0f, 0f, WIDTH, HEIGHT, paint)
            paint.shader = null
        } finally {
            canvas.restoreToCount(save)
        }
    }

    fun drawGround(canvas: Canvas, rotation: Float) {
        if (bounds.isEmpty) return
        val save = canvas.save()
        try {
            canvas.clipRect(bounds)
            canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
            // Rotate in actual screen coordinates, before the aspect-ratio scaling.
            // The entire landscape shares this pivot and angle; there is no layer parallax.
            canvas.rotate(rotation, bounds.width() * 0.5f, bounds.height() * WATERLINE / HEIGHT)
            canvas.scale(bounds.width() / WIDTH, bounds.height() / HEIGHT)
            for (layer in layers) drawLayer(canvas, layer)
            paint.alpha = drawableAlpha
            paint.shader = water
            canvas.drawRect(EDGE_LEFT, WATERLINE, EDGE_RIGHT, EDGE_BOTTOM, paint)
            paint.shader = null
            for (layer in foreground) drawLayer(canvas, layer)
        } finally {
            canvas.restoreToCount(save)
        }
    }

    private fun drawLayer(canvas: Canvas, layer: Layer) {
        paint.color = layer.color
        paint.alpha = drawableAlpha
        canvas.drawPath(layer.path, paint)
    }

    override fun getIntrinsicWidth(): Int = 360

    override fun getIntrinsicHeight(): Int = 800

    override fun setAlpha(alpha: Int) {
        drawableAlpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = if (drawableAlpha == 255) PixelFormat.OPAQUE else PixelFormat.TRANSLUCENT

    companion object {
        private const val WIDTH = 360f
        private const val HEIGHT = 800f
        private const val WATERLINE = 641f
        // Off-screen extensions are part of the prebuilt paths, so the rotated terrain has no empty edges.
        private const val EDGE_LEFT = -1600f
        private const val EDGE_RIGHT = 1960f
        private const val EDGE_BOTTOM = 2400f

        private fun Path.tree(x: Float, y: Float, height: Float) {
            moveTo(x, y - height)
            lineTo(x - height * 0.24f, y - height * 0.45f)
            lineTo(x - height * 0.16f, y - height * 0.45f)
            lineTo(x - height * 0.36f, y)
            lineTo(x + height * 0.36f, y)
            lineTo(x + height * 0.16f, y - height * 0.45f)
            lineTo(x + height * 0.24f, y - height * 0.45f)
            close()
        }

        private fun mix(a: Int, b: Int, amount: Float): Int = ColorUtils.blendARGB(a, b, amount)

        private fun palette(
            skyTop: String, skyBottom: String, mountain: String, water: String,
            forest: String, grass: String, snow: String,
        ) = Palette(
            Color.parseColor(skyTop), Color.parseColor(skyBottom), Color.parseColor(mountain),
            Color.parseColor(water), Color.parseColor(forest), Color.parseColor(grass), Color.parseColor(snow)
        )

        private fun paletteFor(@WeatherView.WeatherKindRule kind: Int, day: Boolean): Palette {
            val clear = if (day) {
                palette("#3898E7", "#BCEBFA", "#559ED0", "#399BCB", "#226B72", "#649B58", "#EDF7F8")
            } else {
                palette("#081B45", "#326AA0", "#295B8C", "#164575", "#103747", "#26594F", "#88AFCB")
            }
            return when (kind) {
                WeatherView.WEATHER_KIND_CLOUD -> if (day) {
                    palette("#73B5DC", "#D2E5EE", "#729DB5", "#6299B6", "#3E6D70", "#77966C", "#E8F0F2")
                } else {
                    palette("#16274B", "#4C647F", "#405F82", "#294961", "#203E48", "#34564D", "#92A8BA")
                }
                WeatherView.WEATHER_KIND_CLOUDY, WeatherView.WEATHER_KIND_WIND -> if (day) {
                    palette("#8396A5", "#D0DCE0", "#819BA9", "#6C919D", "#4B6A6B", "#788C70", "#E4EAEB")
                } else {
                    palette("#242D41", "#536374", "#485C70", "#32495B", "#283D45", "#41534B", "#92A1B0")
                }
                WeatherView.WEATHER_KIND_RAINY -> if (day) {
                    palette("#627B91", "#AABCCB", "#738D9F", "#527B91", "#35575E", "#56775C", "#D3DEE6")
                } else {
                    palette("#121F37", "#394E68", "#395369", "#223B54", "#1A313D", "#29473F", "#879CAD")
                }
                WeatherView.WEATHER_KIND_SNOW, WeatherView.WEATHER_KIND_SLEET, WeatherView.WEATHER_KIND_HAIL -> if (day) {
                    palette("#A1B9CD", "#E8F2F8", "#96B0C4", "#779CAE", "#577886", "#D2E3EA", "#F4F9FC")
                } else {
                    palette("#172844", "#536B88", "#4D6886", "#304E6B", "#294454", "#819AAE", "#BACEDD")
                }
                WeatherView.WEATHER_KIND_FOG -> if (day) {
                    palette("#AEBCC3", "#DFE5E6", "#A8B9BD", "#9BAFB5", "#839B98", "#A1B1A2", "#E4EBEB")
                } else {
                    palette("#343F50", "#687985", "#617581", "#4B626E", "#4C6668", "#647973", "#A8B8BF")
                }
                WeatherView.WEATHER_KIND_HAZE -> if (day) {
                    palette("#D0B695", "#E7DCC7", "#B6AB96", "#9DAA9F", "#849384", "#9EA283", "#E9E5D9")
                } else {
                    palette("#413D45", "#756E6C", "#696E70", "#53686B", "#4D625A", "#656B56", "#B2B4AC")
                }
                WeatherView.WEATHER_KIND_THUNDER, WeatherView.WEATHER_KIND_THUNDERSTORM -> if (day) {
                    palette("#655C80", "#A5A1B5", "#777A93", "#606D87", "#3E505C", "#596C61", "#D6D6DF")
                } else {
                    palette("#19192D", "#413C59", "#414761", "#27364E", "#212F40", "#354842", "#9297AD")
                }
                else -> clear
            }
        }
    }
}
