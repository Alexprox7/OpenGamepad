package org.opengamepad.ui.look

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.annotation.FontRes
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import org.opengamepad.R

/**
 * One weight of a variable font. Compose sets the axes through a Paint, which Android 16 ignores
 * for apps that target it: from Android 10 the font is built with its axes instead.
 */
@OptIn(ExperimentalTextApi::class)
private class Cut(@FontRes val res: Int, override val weight: FontWeight, val width: Float?) :
    AndroidFont(FontLoadingStrategy.Blocking, Loader, FontVariation.Settings()) {
    override val style = FontStyle.Normal

    private object Loader : TypefaceLoader {
        override fun loadBlocking(context: Context, font: AndroidFont): Typeface? {
            font as Cut
            val w = font.weight.weight
            val axes = "'wght' $w" + (font.width?.let { ", 'wdth' $it" } ?: "")
            if (Build.VERSION.SDK_INT < 29) return Paint().apply { typeface = context.resources.getFont(font.res); fontVariationSettings = axes }.typeface
            val built = android.graphics.fonts.Font.Builder(context.resources, font.res).setWeight(w).setFontVariationSettings(axes).build()
            return Typeface.CustomFallbackBuilder(android.graphics.fonts.FontFamily.Builder(built).build())
                .setStyle(android.graphics.fonts.FontStyle(w, android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT)).setSystemFallback("sans-serif").build()
        }
        override suspend fun awaitLoad(context: Context, font: AndroidFont) = loadBlocking(context, font)
    }
}

/** A variable font at one width. Letters it lacks (Japanese, Chinese) come from the system. */
fun variable(@FontRes font: Int, width: Float? = null) =
    FontFamily(listOf(400, 500, 600, 650, 700, 750, 800, 850, 900).map { Cut(font, FontWeight(it), width) })

object Fonts {
    val archivo = variable(R.font.archivo, 100f)
    val robotoFlex = variable(R.font.robotoflex)
    val saira = FontFamily(
        Font(R.font.saira_medium, FontWeight.Medium), Font(R.font.saira_semibold, FontWeight.SemiBold), Font(R.font.saira_bold, FontWeight.Bold),
    )
    val mplus = FontFamily(Font(R.font.mplus_medium, FontWeight.Medium), Font(R.font.mplus_bold, FontWeight.Bold))
    val segments = FontFamily(Font(R.font.dseg14, FontWeight.Bold))
}
