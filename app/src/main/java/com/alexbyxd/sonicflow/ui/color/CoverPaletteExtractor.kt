package com.alexbyxd.sonicflow.ui.color

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.artwork.SongArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Outcome of reading the cover of a song. */
sealed interface CoverExtraction {

    /** The cover decoded and produced colours. */
    data class Palette(val colors: CoverColors) : CoverExtraction

    /** The song has no artwork at all, so the interface falls back to the app base theme (S2). */
    data object NoCover : CoverExtraction

    /** The cover exists but could not be decoded: keep the previous palette instead of flashing. */
    data object Failed : CoverExtraction
}

/**
 * The colours a cover offers: the two legacy blends the player screens already
 * use plus the palette the global theme reads.
 */
data class CoverColors(
    /** Accent the mini player and the player gradients paint with. */
    val accent: Int,
    /** Deep background seed of the player gradients. */
    val background: Int,
    /** Raw cover swatches the theme maps to Material 3 roles. */
    val palette: ArtworkPalette
)

/**
 * Reads the cover of [song] once and derives every colour the app needs from
 * that single decode: the artwork chain is [SongArtwork]'s (embedded picture →
 * MediaStore → online catalogue → nothing), never a second implementation.
 *
 * Blocking: call it from a worker thread. Nothing here throws — a cover that
 * cannot be decoded is reported as [CoverExtraction.Failed] so the caller keeps
 * the palette it already had.
 */
object CoverPaletteExtractor {

    private const val TAG = "CoverPaletteExtractor"

    /** Legacy blend colours kept for the player gradients when a song has no cover. */
    private const val LEGACY_ACCENT_FALLBACK = 0xFF8338EC.toInt()
    private const val LEGACY_BACKGROUND_FALLBACK = 0xFF0A0B0E.toInt()
    private const val DOMINANT_FALLBACK = 0xFF0F0F0F.toInt()

    /** Reads and analyses the cover of [song]. Never throws. */
    suspend fun extract(context: Context, song: SongItem?): CoverExtraction = withContext(Dispatchers.IO) {
        if (song == null) return@withContext CoverExtraction.NoCover
        val applicationContext = context.applicationContext

        val bitmap = runCatching { SongArtwork.resolveBitmap(applicationContext, song) }.getOrNull()
            ?: return@withContext if (runCatching { SongArtwork.resolve(applicationContext, song) }.getOrNull() == null) {
                CoverExtraction.NoCover
            } else {
                Log.w(TAG, "Cover of ${song.title} could not be decoded, keeping the previous palette")
                CoverExtraction.Failed
            }

        runCatching { coloursOf(softwareBitmap(bitmap)) }
            .map { CoverExtraction.Palette(it) }
            .getOrElse { error ->
                Log.w(TAG, "Cover palette of ${song.title} failed: ${error.message}")
                CoverExtraction.Failed
            }
    }

    /**
     * Reads the cover of [song] and publishes it as the app-wide palette: the
     * one entry point every caller outside the ViewModel graph (media service,
     * widget refresh) shares, so "a failed decode keeps the previous palette"
     * is decided in exactly one place.
     */
    suspend fun extractAndPublish(context: Context, song: SongItem?): CoverExtraction {
        return when (val result = extract(context, song)) {
            is CoverExtraction.Palette -> {
                ArtworkPaletteStore.publish(result.colors.palette)
                result
            }

            CoverExtraction.NoCover -> {
                ArtworkPaletteStore.publish(ArtworkPalette.Empty)
                result
            }

            CoverExtraction.Failed -> result
        }
    }

    /** Palette is not allowed to read a hardware bitmap, which is what some loaders return. */
    private fun softwareBitmap(source: Bitmap): Bitmap {
        val hardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE
        if (!hardware) return source
        return source.copy(Bitmap.Config.ARGB_8888, false) ?: source
    }

    /**
     * Swatch selection moved here unchanged from the player ViewModel, so the
     * mini player and the player gradients keep the exact colours they had while
     * the same swatches now also feed the global theme palette.
     */
    private fun coloursOf(bitmap: Bitmap): CoverColors {
        val palette = Palette.from(bitmap)
            .maximumColorCount(24) // More swatches for richer seed selection
            .generate()

        // 1. Extract palette swatches and pick the most chromatic + relevant accent
        val allSwatches = palette.swatches
        val totalPopulation = allSwatches.sumOf { it.population }.coerceAtLeast(1)
        val candidateSwatches = listOfNotNull(
            palette.vibrantSwatch,
            palette.darkVibrantSwatch,
            palette.lightVibrantSwatch,
            palette.mutedSwatch,
            palette.darkMutedSwatch,
            palette.lightMutedSwatch,
            palette.dominantSwatch
        )
        val bestAccentSwatch = candidateSwatches.maxByOrNull { swatch ->
            val sat = swatch.hsl[1]
            val pop = swatch.population.toFloat() / totalPopulation.toFloat()
            sat * (0.25f + pop)
        }
        val accentColor = bestAccentSwatch?.rgb
            ?: palette.getVibrantColor(palette.getDominantColor(LEGACY_ACCENT_FALLBACK))

        // 2. Extract the dominant color as background seed
        val baseBgColor = palette.getDominantColor(DOMINANT_FALLBACK)

        // 3. Convert both to HSL for precise visual enhancements
        val accentHsl = FloatArray(3)
        val bgHsl = FloatArray(3)
        ColorUtils.colorToHSL(accentColor, accentHsl)
        ColorUtils.colorToHSL(baseBgColor, bgHsl)

        // Detect monochrome only when palette is truly near-grayscale.
        val maxChannelDelta = maxOf(
            abs(android.graphics.Color.red(baseBgColor) - android.graphics.Color.green(baseBgColor)),
            abs(android.graphics.Color.green(baseBgColor) - android.graphics.Color.blue(baseBgColor)),
            abs(android.graphics.Color.blue(baseBgColor) - android.graphics.Color.red(baseBgColor))
        ) / 255f
        val colorfulPopulation = allSwatches
            .filter { it.hsl[1] >= 0.16f }
            .sumOf { it.population }
        val colorfulRatio = colorfulPopulation.toFloat() / totalPopulation.toFloat()
        val isMonochromatic = (
            colorfulRatio < 0.08f &&
                bgHsl[1] < 0.14f &&
                accentHsl[1] < 0.18f &&
                maxChannelDelta < 0.09f
            ) || (bgHsl[1] < 0.06f && accentHsl[1] < 0.08f)

        val finalAccent = if (isMonochromatic) {
            // For grayscale/monochromatic art, apply a matching pure white accent color (saturation = 0)
            accentHsl[0] = 0f
            accentHsl[1] = 0f
            accentHsl[2] = 1f
            ColorUtils.HSLToColor(accentHsl)
        } else {
            // For colorful art, boost the saturation and lightness of the extracted accent color so it pops
            if (accentHsl[2] < 0.60f) {
                accentHsl[2] = 0.65f // Elevate brightness for crisp contrast
            }
            if (accentHsl[1] < 0.30f) {
                accentHsl[1] = 0.60f // Inject beautiful saturation to keep it vibrant
            }
            ColorUtils.HSLToColor(accentHsl)
        }

        val finalBg = if (isMonochromatic) {
            // For grayscale/monochromatic art, apply a pure neutral gray/charcoal background seed (saturation = 0)
            bgHsl[0] = 0f
            bgHsl[1] = 0f
            bgHsl[2] = 0.30f
            ColorUtils.HSLToColor(bgHsl)
        } else {
            // For colorful art, avoid muddy hue from near-gray dominant colors:
            // if dominant saturation is low, borrow hue from accent and keep saturation tasteful.
            if (bgHsl[1] < 0.16f) {
                bgHsl[0] = accentHsl[0]
                bgHsl[1] = (accentHsl[1] * 0.36f).coerceIn(0.18f, 0.40f)
            } else {
                bgHsl[1] = bgHsl[1].coerceIn(0.18f, 0.60f)
            }
            bgHsl[2] = bgHsl[2].coerceIn(0.22f, 0.48f)
            ColorUtils.HSLToColor(bgHsl)
        }

        val themePalette = ArtworkPalette(
            dominant = palette.dominantSwatch?.rgb ?: baseBgColor,
            vibrant = palette.vibrantSwatch?.rgb
                ?: palette.lightVibrantSwatch?.rgb
                ?: palette.darkVibrantSwatch?.rgb
        )

        return CoverColors(accent = finalAccent, background = finalBg, palette = themePalette)
    }

    /** Colours the player gradients used before any cover was read. */
    fun legacyFallbackColors(): CoverColors =
        CoverColors(
            accent = LEGACY_ACCENT_FALLBACK,
            background = LEGACY_BACKGROUND_FALLBACK,
            palette = ArtworkPalette.Empty
        )
}
