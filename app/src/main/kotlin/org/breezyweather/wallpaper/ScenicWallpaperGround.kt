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
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import org.breezyweather.ui.theme.weatherView.WeatherView

/**
 * Static, vector-only countryside and street scenery in the same 360 x 800 coordinate system
 * as the mountain lake. All paths, colors and gradients are prepared when the scene changes.
 * The existing wallpaper renderer still owns the sky and every animated weather element.
 */
internal class ScenicWallpaperGround(
    style: String,
    @WeatherView.WeatherKindRule private val weatherKind: Int,
    private val daytime: Boolean,
    private val sky: Int,
    private val mountain: Int,
    private val forest: Int,
    private val grass: Int,
) {
    private enum class Tone { DISTANT, FIELD, CROP, LEAF, WOOD, WALL, ROOF, ROAD, WINDOW, METAL, LAMP }

    private data class Layer(val path: Path, val color: Int, val shader: Shader?)

    private val layers = mutableListOf<Layer>()

    private val snowy = weatherKind == WeatherView.WEATHER_KIND_SNOW ||
        weatherKind == WeatherView.WEATHER_KIND_SLEET || weatherKind == WeatherView.WEATHER_KIND_HAIL

    init {
        if (style == LiveWallpaperConfigManager.BACKGROUND_PASTORAL) {
            countryside()
        } else {
            street()
        }
    }

    private fun mix(a: Int, b: Int, fraction: Float): Int = ColorUtils.blendARGB(a, b, fraction)

    private fun tint(color: Int, tone: Tone): Int {
        if (daytime && weatherKind == WeatherView.WEATHER_KIND_CLEAR) return color
        val target = when (tone) {
            Tone.DISTANT -> mountain
            Tone.FIELD, Tone.CROP -> grass
            Tone.LEAF, Tone.WOOD -> forest
            Tone.WALL, Tone.ROOF -> mix(mountain, sky, 0.32f)
            Tone.ROAD -> mix(mountain, forest, 0.36f)
            Tone.WINDOW, Tone.METAL -> forest
            Tone.LAMP -> if (daytime) sky else Color.parseColor("#EBC47C")
        }
        val amount = when {
            !daytime -> 0.83f
            snowy && (tone == Tone.FIELD || tone == Tone.CROP) -> 0.90f
            else -> 0.52f
        }
        return if (!daytime && tone == Tone.LAMP) target else mix(color, target, amount)
    }

    private fun shape(
        hex: String,
        tone: Tone,
        transform: Matrix? = null,
        gradient: Boolean = false,
        draw: Path.() -> Unit,
    ) {
        val path = Path().apply(draw)
        if (transform != null) path.transform(transform)
        val color = tint(Color.parseColor(hex), tone)
        val shader = if (gradient) {
            val bounds = android.graphics.RectF()
            path.computeBounds(bounds, true)
            if (bounds.height() > 0f) {
                LinearGradient(
                    0f, bounds.top, 0f, bounds.bottom,
                    mix(color, sky, 0.12f), mix(color, forest, 0.12f), Shader.TileMode.CLAMP
                )
            } else {
                null
            }
        } else {
            null
        }
        layers.add(Layer(path, color, shader))
    }

    fun draw(canvas: Canvas, paint: Paint, alpha: Int) {
        for (layer in layers) {
            paint.color = layer.color
            paint.alpha = alpha
            paint.shader = layer.shader
            canvas.drawPath(layer.path, paint)
        }
        paint.shader = null
    }

    // Rounded tree silhouette, with separate trunk, shade and sunlit canopy.
    private fun tree(x: Float, y: Float, scale: Float) {
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(x, y)
        }
        shape("#70664A", Tone.WOOD, matrix) {
            moveTo(-5f, 0f)
            lineTo(-3f, -52f)
            lineTo(-20f, -81f)
            lineTo(-15f, -84f)
            lineTo(0f, -64f)
            lineTo(6f, -99f)
            lineTo(11f, -97f)
            lineTo(5f, -55f)
            lineTo(31f, -81f)
            lineTo(35f, -77f)
            lineTo(7f, -41f)
            lineTo(8f, 0f)
            close()
        }
        shape("#4D7848", Tone.LEAF, matrix, gradient = true) {
            moveTo(-60f, -91f)
            cubicTo(-65f, -105f, -48f, -124f, -33f, -122f)
            cubicTo(-41f, -145f, -7f, -163f, 12f, -150f)
            cubicTo(30f, -160f, 52f, -141f, 46f, -126f)
            cubicTo(66f, -130f, 78f, -108f, 66f, -94f)
            cubicTo(77f, -76f, 58f, -58f, 41f, -61f)
            cubicTo(29f, -47f, 5f, -52f, -3f, -64f)
            cubicTo(-18f, -49f, -46f, -53f, -50f, -68f)
            cubicTo(-66f, -66f, -73f, -83f, -60f, -91f)
            close()
        }
        shape("#7DA64C", Tone.LEAF, matrix, gradient = true) {
            moveTo(-65f, -111f)
            cubicTo(-65f, -129f, -48f, -143f, -34f, -142f)
            cubicTo(-28f, -163f, -1f, -172f, 16f, -157f)
            cubicTo(38f, -158f, 53f, -143f, 49f, -126f)
            cubicTo(35f, -132f, 23f, -118f, 19f, -106f)
            cubicTo(0f, -110f, -9f, -91f, -23f, -92f)
            cubicTo(-31f, -78f, -52f, -80f, -59f, -93f)
            cubicTo(-69f, -94f, -72f, -103f, -65f, -111f)
            close()
        }
        shape("#A0BE57", Tone.LEAF, matrix, gradient = true) {
            moveTo(-45f, -140f)
            cubicTo(-40f, -154f, -23f, -161f, -10f, -155f)
            cubicTo(-3f, -170f, 20f, -164f, 26f, -151f)
            cubicTo(42f, -153f, 53f, -138f, 49f, -126f)
            cubicTo(37f, -133f, 21f, -129f, 15f, -119f)
            cubicTo(1f, -129f, -10f, -120f, -17f, -111f)
            cubicTo(-35f, -114f, -42f, -126f, -45f, -140f)
            close()
        }
    }

    private fun lamp(x: Float, y: Float, scale: Float) {
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(x, y)
        }
        shape("#424E5C", Tone.METAL, matrix) {
            moveTo(-3f, 0f)
            lineTo(-3f, -179f)
            cubicTo(-3f, -215f, -46f, -218f, -49f, -190f)
            lineTo(-53f, -190f)
            cubicTo(-51f, -224f, 2f, -220f, 2f, -179f)
            lineTo(2f, 0f)
            close()
        }
        shape("#3F4D5B", Tone.METAL, matrix) {
            moveTo(-67f, -183f)
            quadTo(-63f, -202f, -50f, -202f)
            quadTo(-36f, -202f, -30f, -183f)
            close()
        }
        shape("#DED6BD", Tone.LAMP, matrix) {
            moveTo(-67f, -183f)
            quadTo(-49f, -179f, -30f, -183f)
            quadTo(-49f, -173f, -67f, -183f)
            close()
        }
    }

    private fun countryside() {
        shape("#8ABECF", Tone.DISTANT) {
            moveTo(0f, 532f)
            cubicTo(65f, 527f, 107f, 548f, 151f, 523f)
            cubicTo(209f, 491f, 239f, 507f, 264f, 515f)
            cubicTo(303f, 503f, 323f, 488f, 360f, 505f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#72AEB7", Tone.DISTANT) {
            moveTo(0f, 530f)
            cubicTo(73f, 500f, 113f, 519f, 178f, 545f)
            cubicTo(227f, 562f, 279f, 539f, 360f, 525f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#81B6A0", Tone.DISTANT) {
            moveTo(0f, 570f)
            cubicTo(85f, 538f, 154f, 584f, 218f, 564f)
            cubicTo(268f, 548f, 320f, 562f, 360f, 550f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#9BBE63", Tone.FIELD) {
            moveTo(0f, 591f)
            cubicTo(82f, 566f, 138f, 618f, 205f, 596f)
            cubicTo(263f, 577f, 321f, 579f, 360f, 580f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        tree(310f, 583f, 0.28f)
        tree(187f, 588f, 0.20f)
        tree(209f, 587f, 0.23f)

        shape("#B8D16C", Tone.FIELD) {
            moveTo(0f, 606f)
            cubicTo(99f, 611f, 173f, 594f, 247f, 586f)
            cubicTo(292f, 581f, 327f, 580f, 360f, 580f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#E9D9AD", Tone.WALL) {
            moveTo(218f, 568f)
            lineTo(243f, 548f)
            lineTo(243f, 583f)
            lineTo(218f, 585f)
            close()
        }

        shape("#CFBD91", Tone.WALL) {
            moveTo(243f, 548f)
            lineTo(273f, 548f)
            lineTo(273f, 582f)
            lineTo(243f, 583f)
            close()
        }

        shape("#B66E45", Tone.ROOF) {
            moveTo(215f, 568f)
            lineTo(240f, 544f)
            lineTo(271f, 544f)
            lineTo(286f, 565f)
            lineTo(246f, 565f)
            lineTo(240f, 550f)
            lineTo(220f, 569f)
            close()
        }

        shape("#D68D60", Tone.ROOF) {
            moveTo(240f, 544f)
            lineTo(271f, 544f)
            lineTo(286f, 565f)
            lineTo(246f, 565f)
            close()
        }

        shape("#9F785A", Tone.ROOF) {
            moveTo(256f, 539f)
            lineTo(262f, 539f)
            lineTo(262f, 546f)
            lineTo(256f, 546f)
            close()
        }

        shape("#AB9673", Tone.WALL) {
            moveTo(225f, 570f)
            lineTo(230f, 570f)
            lineTo(230f, 576f)
            lineTo(225f, 576f)
            close()
        }

        shape("#AB9673", Tone.WALL) {
            moveTo(235f, 570f)
            lineTo(239f, 570f)
            lineTo(239f, 576f)
            lineTo(235f, 576f)
            close()
        }

        shape("#AB9673", Tone.WALL) {
            moveTo(250f, 570f)
            lineTo(255f, 570f)
            lineTo(255f, 576f)
            lineTo(250f, 576f)
            close()
        }

        shape("#E5D5AE", Tone.WALL) {
            moveTo(267f, 577f)
            lineTo(278f, 565f)
            lineTo(289f, 576f)
            lineTo(289f, 581f)
            lineTo(267f, 583f)
            close()
        }

        shape("#BA7650", Tone.ROOF) {
            moveTo(265f, 577f)
            lineTo(278f, 563f)
            lineTo(291f, 575f)
            lineTo(288f, 577f)
            lineTo(278f, 567f)
            lineTo(268f, 578f)
            close()
        }

        shape("#A0C451", Tone.FIELD) {
            moveTo(0f, 625f)
            cubicTo(104f, 607f, 179f, 599f, 243f, 599f)
            cubicTo(300f, 597f, 327f, 599f, 360f, 601f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#E8D45E", Tone.CROP) {
            moveTo(360f, 604f)
            cubicTo(298f, 607f, 250f, 620f, 201f, 640f)
            cubicTo(250f, 650f, 304f, 661f, 360f, 675f)
            close()
        }

        shape("#D6B94A", Tone.CROP) {
            moveTo(360f, 628f)
            cubicTo(304f, 630f, 266f, 641f, 236f, 648f)
            cubicTo(278f, 658f, 319f, 667f, 360f, 675f)
            close()
        }

        shape("#E7CD98", Tone.ROAD) {
            moveTo(102f, 603f)
            cubicTo(149f, 609f, 211f, 616f, 211f, 627f)
            cubicTo(211f, 638f, 168f, 641f, 151f, 653f)
            cubicTo(134f, 664f, 152f, 671f, 180f, 684f)
            lineTo(114f, 692f)
            cubicTo(96f, 675f, 98f, 658f, 124f, 648f)
            cubicTo(149f, 638f, 194f, 633f, 191f, 627f)
            cubicTo(188f, 620f, 135f, 612f, 102f, 605f)
            close()
        }

        shape("#78A645", Tone.FIELD) {
            moveTo(0f, 652f)
            cubicTo(89f, 647f, 170f, 676f, 255f, 708f)
            cubicTo(295f, 720f, 326f, 719f, 360f, 711f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        tree(48f, 658f, 1.25f)

        shape("#6A9B49", Tone.LEAF) {
            moveTo(0f, 661f)
            cubicTo(7f, 644f, 22f, 644f, 31f, 652f)
            cubicTo(42f, 636f, 62f, 641f, 70f, 654f)
            cubicTo(83f, 643f, 99f, 649f, 104f, 669f)
            lineTo(0f, 683f)
            close()
        }

        shape("#78A448", Tone.FIELD) {
            moveTo(0f, 662f)
            cubicTo(99f, 666f, 177f, 705f, 255f, 724f)
            cubicTo(296f, 728f, 334f, 725f, 360f, 725f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#518340", Tone.FIELD) {
            moveTo(0f, 769f)
            cubicTo(100f, 741f, 224f, 716f, 360f, 704f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }
    }

    private fun street() {
        shape("#94BED3", Tone.DISTANT) {
            moveTo(0f, 520f)
            cubicTo(80f, 535f, 111f, 506f, 167f, 516f)
            cubicTo(202f, 519f, 244f, 470f, 278f, 480f)
            cubicTo(311f, 483f, 338f, 499f, 360f, 503f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#78A9C2", Tone.DISTANT) {
            moveTo(0f, 555f)
            cubicTo(94f, 524f, 143f, 567f, 203f, 551f)
            cubicTo(261f, 520f, 309f, 543f, 360f, 550f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#85ADC4", Tone.DISTANT) {
            moveTo(90f, 607f)
            lineTo(90f, 569f)
            lineTo(109f, 569f)
            lineTo(109f, 584f)
            lineTo(126f, 584f)
            lineTo(126f, 555f)
            lineTo(142f, 555f)
            lineTo(142f, 570f)
            lineTo(155f, 570f)
            lineTo(155f, 546f)
            lineTo(172f, 546f)
            lineTo(172f, 570f)
            lineTo(187f, 570f)
            lineTo(187f, 536f)
            lineTo(201f, 536f)
            lineTo(201f, 576f)
            lineTo(223f, 576f)
            lineTo(223f, 557f)
            lineTo(240f, 557f)
            lineTo(240f, 580f)
            lineTo(267f, 580f)
            lineTo(267f, 562f)
            lineTo(283f, 562f)
            lineTo(283f, 590f)
            lineTo(360f, 590f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            lineTo(0f, 607f)
            close()
        }

        shape("#A3B5B9", Tone.WALL) {
            moveTo(66f, 605f)
            lineTo(66f, 579f)
            lineTo(95f, 575f)
            lineTo(95f, 609f)
            lineTo(123f, 609f)
            lineTo(123f, 585f)
            lineTo(143f, 580f)
            lineTo(143f, 621f)
            lineTo(190f, 621f)
            lineTo(190f, 600f)
            lineTo(218f, 594f)
            lineTo(218f, 630f)
            lineTo(360f, 630f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            lineTo(0f, 605f)
            close()
        }

        shape("#D6D5CA", Tone.WALL) {
            moveTo(103f, 608f)
            lineTo(103f, 577f)
            lineTo(155f, 571f)
            lineTo(155f, 640f)
            lineTo(103f, 647f)
            close()
        }

        shape("#B8BFC1", Tone.WALL) {
            moveTo(155f, 571f)
            lineTo(169f, 577f)
            lineTo(169f, 638f)
            lineTo(155f, 640f)
            close()
        }

        shape("#92ACBC", Tone.WINDOW) {
            moveTo(112f, 588f)
            lineTo(123f, 588f)
            lineTo(123f, 602f)
            lineTo(112f, 602f)
            close()
        }

        shape("#92ACBC", Tone.WINDOW) {
            moveTo(136f, 585f)
            lineTo(147f, 585f)
            lineTo(147f, 600f)
            lineTo(136f, 600f)
            close()
        }

        shape("#DED7C7", Tone.WALL) {
            moveTo(190f, 605f)
            lineTo(190f, 581f)
            lineTo(234f, 585f)
            lineTo(234f, 638f)
            lineTo(190f, 638f)
            close()
        }

        shape("#B5B8B9", Tone.WALL) {
            moveTo(234f, 585f)
            lineTo(246f, 580f)
            lineTo(246f, 638f)
            lineTo(234f, 638f)
            close()
        }

        shape("#95AEB9", Tone.WINDOW) {
            moveTo(199f, 591f)
            lineTo(207f, 591f)
            lineTo(207f, 603f)
            lineTo(199f, 603f)
            close()
        }

        shape("#95AEB9", Tone.WINDOW) {
            moveTo(217f, 593f)
            lineTo(225f, 593f)
            lineTo(225f, 605f)
            lineTo(217f, 605f)
            close()
        }

        shape("#77988A", Tone.LEAF) {
            moveTo(0f, 641f)
            cubicTo(49f, 627f, 83f, 609f, 115f, 620f)
            cubicTo(126f, 603f, 146f, 609f, 150f, 621f)
            cubicTo(167f, 606f, 178f, 616f, 181f, 632f)
            cubicTo(198f, 617f, 214f, 622f, 220f, 639f)
            cubicTo(245f, 615f, 265f, 620f, 280f, 635f)
            cubicTo(301f, 618f, 331f, 610f, 360f, 627f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#D7CDC1", Tone.ROAD) {
            moveTo(0f, 661f)
            cubicTo(120f, 645f, 195f, 648f, 285f, 650f)
            lineTo(360f, 647f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#EEE3CF", Tone.ROAD) {
            moveTo(0f, 754f)
            cubicTo(61f, 743f, 88f, 715f, 112f, 686f)
            cubicTo(148f, 654f, 221f, 650f, 285f, 651f)
            cubicTo(313f, 651f, 340f, 658f, 360f, 668f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#A5A5AE", Tone.ROAD) {
            moveTo(0f, 769f)
            cubicTo(65f, 745f, 93f, 718f, 118f, 686f)
            cubicTo(154f, 655f, 225f, 653f, 288f, 653f)
            cubicTo(317f, 654f, 340f, 665f, 360f, 674f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#62748A", Tone.ROAD) {
            moveTo(0f, 793f)
            cubicTo(85f, 753f, 105f, 710f, 129f, 687f)
            cubicTo(164f, 657f, 234f, 655f, 288f, 655f)
            cubicTo(275f, 660f, 228f, 659f, 231f, 672f)
            cubicTo(235f, 687f, 299f, 708f, 360f, 729f)
            lineTo(360f, 800f)
            lineTo(0f, 800f)
            close()
        }

        shape("#D0C7BC", Tone.ROAD) {
            moveTo(360f, 678f)
            cubicTo(313f, 670f, 249f, 662f, 238f, 672f)
            cubicTo(235f, 682f, 293f, 700f, 360f, 718f)
            lineTo(360f, 729f)
            cubicTo(299f, 708f, 235f, 687f, 231f, 672f)
            cubicTo(228f, 659f, 275f, 660f, 288f, 655f)
            cubicTo(317f, 654f, 340f, 665f, 360f, 674f)
            close()
        }

        shape("#B9B6B1", Tone.WALL) {
            moveTo(56f, 564f)
            lineTo(115f, 592f)
            lineTo(115f, 661f)
            lineTo(56f, 680f)
            close()
        }

        shape("#F1E4CF", Tone.WALL) {
            moveTo(0f, 364f)
            lineTo(56f, 409f)
            lineTo(56f, 680f)
            lineTo(0f, 712f)
            close()
        }

        shape("#C9BAAF", Tone.WALL) {
            moveTo(0f, 349f)
            lineTo(75f, 403f)
            lineTo(75f, 419f)
            lineTo(56f, 420f)
            lineTo(0f, 383f)
            close()
        }

        shape("#E0D5CB", Tone.WALL) {
            moveTo(56f, 420f)
            lineTo(75f, 419f)
            lineTo(75f, 675f)
            lineTo(56f, 680f)
            close()
        }

        shape("#8BA4B5", Tone.WINDOW) {
            moveTo(13f, 431f)
            lineTo(46f, 450f)
            lineTo(46f, 509f)
            lineTo(13f, 495f)
            close()
        }

        shape("#B7C5C9", Tone.WINDOW) {
            moveTo(15f, 435f)
            lineTo(27f, 442f)
            lineTo(27f, 500f)
            lineTo(15f, 495f)
            close()
        }

        shape("#766C67", Tone.WALL) {
            moveTo(27f, 442f)
            lineTo(30f, 444f)
            lineTo(30f, 502f)
            lineTo(27f, 500f)
            close()
        }

        shape("#716F70", Tone.METAL) {
            moveTo(0f, 482f)
            lineTo(62f, 507f)
            lineTo(62f, 534f)
            lineTo(0f, 514f)
            lineTo(0f, 509f)
            lineTo(58f, 528f)
            lineTo(58f, 511f)
            lineTo(0f, 487f)
            close()
        }

        shape("#777478", Tone.METAL) {
            moveTo(0f, 486f)
            lineTo(1.7f, 487f)
            lineTo(1.7f, 513f)
            lineTo(0f, 512f)
            close()
        }

        shape("#777478", Tone.METAL) {
            moveTo(8f, 489.2f)
            lineTo(9.7f, 490.2f)
            lineTo(9.7f, 515.8f)
            lineTo(8f, 514.8f)
            close()
        }

        shape("#777478", Tone.METAL) {
            moveTo(16f, 492.4f)
            lineTo(17.7f, 493.4f)
            lineTo(17.7f, 518.6f)
            lineTo(16f, 517.6f)
            close()
        }

        shape("#777478", Tone.METAL) {
            moveTo(24f, 495.6f)
            lineTo(25.7f, 496.6f)
            lineTo(25.7f, 521.4f)
            lineTo(24f, 520.4f)
            close()
        }

        shape("#777478", Tone.METAL) {
            moveTo(32f, 498.8f)
            lineTo(33.7f, 499.8f)
            lineTo(33.7f, 524.2f)
            lineTo(32f, 523.2f)
            close()
        }

        shape("#777478", Tone.METAL) {
            moveTo(40f, 502f)
            lineTo(41.7f, 503f)
            lineTo(41.7f, 527f)
            lineTo(40f, 526f)
            close()
        }

        shape("#777478", Tone.METAL) {
            moveTo(48f, 505.2f)
            lineTo(49.7f, 506.2f)
            lineTo(49.7f, 529.8f)
            lineTo(48f, 528.8f)
            close()
        }

        shape("#E7D7C2", Tone.WALL) {
            moveTo(0f, 518f)
            lineTo(65f, 539f)
            lineTo(65f, 549f)
            lineTo(0f, 530f)
            close()
        }

        shape("#61788D", Tone.WINDOW) {
            moveTo(5f, 576f)
            lineTo(53f, 588f)
            lineTo(53f, 673f)
            lineTo(5f, 695f)
            close()
        }

        shape("#B9CDD0", Tone.WINDOW) {
            moveTo(8f, 588f)
            lineTo(21f, 590f)
            lineTo(21f, 675f)
            lineTo(8f, 688f)
            close()
        }

        shape("#BD805F", Tone.ROOF) {
            moveTo(0f, 547f)
            lineTo(58f, 565f)
            lineTo(81f, 594f)
            lineTo(0f, 578f)
            close()
        }

        shape("#EBC6A4", Tone.ROOF) {
            moveTo(0f, 547f)
            lineTo(12f, 550.6f)
            lineTo(16f, 584f)
            lineTo(0f, 582f)
            close()
        }

        shape("#D78A68", Tone.ROOF) {
            moveTo(12f, 550.6f)
            lineTo(24f, 554.2f)
            lineTo(32f, 586f)
            lineTo(16f, 584f)
            close()
        }

        shape("#EBC6A4", Tone.ROOF) {
            moveTo(24f, 554.2f)
            lineTo(36f, 557.8f)
            lineTo(48f, 588f)
            lineTo(32f, 586f)
            close()
        }

        shape("#D78A68", Tone.ROOF) {
            moveTo(36f, 557.8f)
            lineTo(48f, 561.4f)
            lineTo(64f, 590f)
            lineTo(48f, 588f)
            close()
        }

        shape("#EBC6A4", Tone.ROOF) {
            moveTo(48f, 561.4f)
            lineTo(60f, 565f)
            lineTo(80f, 592f)
            lineTo(64f, 590f)
            close()
        }

        shape("#C5A084", Tone.WALL) {
            moveTo(0f, 677f)
            lineTo(43f, 669f)
            lineTo(43f, 692f)
            lineTo(0f, 709f)
            close()
        }

        shape("#84A363", Tone.LEAF) {
            moveTo(0f, 677f)
            cubicTo(1f, 664f, 13f, 660f, 19f, 667f)
            cubicTo(23f, 650f, 37f, 654f, 42f, 669f)
            lineTo(43f, 673f)
            close()
        }

        shape("#CECAC0", Tone.WALL) {
            moveTo(325f, 475f)
            lineTo(360f, 453f)
            lineTo(360f, 694f)
            lineTo(325f, 681f)
            close()
        }

        shape("#B4A79B", Tone.WALL) {
            moveTo(320f, 473f)
            lineTo(360f, 446f)
            lineTo(360f, 459f)
            lineTo(320f, 481f)
            close()
        }

        shape("#718A9B", Tone.WINDOW) {
            moveTo(330f, 500f)
            lineTo(346f, 489f)
            lineTo(346f, 537f)
            lineTo(330f, 544f)
            close()
        }

        shape("#829BAD", Tone.WINDOW) {
            moveTo(351f, 486f)
            lineTo(360f, 480f)
            lineTo(360f, 531f)
            lineTo(351f, 535f)
            close()
        }

        shape("#8FA4AE", Tone.WINDOW) {
            moveTo(332f, 590f)
            lineTo(360f, 581f)
            lineTo(360f, 629f)
            lineTo(332f, 635f)
            close()
        }

        shape("#A8ACAE", Tone.WALL) {
            moveTo(294f, 632f)
            lineTo(360f, 640f)
            lineTo(360f, 699f)
            lineTo(294f, 678f)
            close()
        }

        shape("#668D65", Tone.LEAF) {
            moveTo(292f, 632f)
            cubicTo(293f, 618f, 305f, 619f, 311f, 628f)
            cubicTo(315f, 610f, 334f, 613f, 340f, 628f)
            cubicTo(350f, 619f, 357f, 621f, 360f, 630f)
            lineTo(360f, 644f)
            close()
        }

        shape("#53647C", Tone.ROAD) {
            moveTo(360f, 738f)
            cubicTo(331f, 727f, 292f, 729f, 279f, 735f)
            cubicTo(262f, 735f, 270f, 741f, 247f, 742f)
            cubicTo(231f, 747f, 258f, 750f, 215f, 756f)
            cubicTo(188f, 763f, 214f, 766f, 177f, 769f)
            cubicTo(151f, 775f, 166f, 781f, 133f, 787f)
            lineTo(360f, 800f)
            close()
        }

        shape("#89919D", Tone.ROAD) {
            moveTo(36f, 702f)
            cubicTo(59f, 693f, 84f, 689f, 91f, 692f)
            cubicTo(103f, 691f, 102f, 698f, 85f, 704f)
            lineTo(31f, 710f)
            close()
        }

        tree(95f, 691f, 0.96f)
        tree(298f, 681f, 0.80f)
        lamp(246f, 664f, 0.47f)
        lamp(337f, 700f, 1.34f)
        tree(-13f, 359f, 1.85f)
    }
}
