package com.alexbyxd.sonicflow.ui.widget

/**
 * Colour selection for the two surfaces that live outside the app (S4): the
 * media notification and the three home-screen widgets.
 *
 * They are plain Java and RemoteViews consumers, so they cannot read a Compose
 * colour scheme; they ask [com.alexbyxd.sonicflow.ui.color.ArtworkPaletteStore]
 * for the accent of the current cover and turn it into the handful of paint
 * colours those surfaces need here, in one place, so the notification and the
 * three widgets always agree on what the accent looks like.
 *
 * Everything is plain ARGB arithmetic on purpose: no Android types, so the
 * selection rules are unit tested on the JVM.
 */
object AccentColors {

    /**
     * What the widgets painted before the cover drove them, kept as the
     * no-cover fallback so an empty [com.alexbyxd.sonicflow.ui.color.ArtworkPaletteStore]
     * never renders a colourless widget.
     */
    const val FallbackWidgetIcon: Int = 0xFFFFFFFF.toInt()

    /**
     * Relative luminance the widget's icons, progress and highlight need to stay
     * visible on the widget's dark card. A cover that is almost black would
     * otherwise paint invisible controls.
     */
    const val MinimumWidgetIconLuminance: Double = 0.30

    /** Opacity of the glow behind the play button; RemoteViews cannot animate it. */
    const val HighlightAlpha: Int = 0x38

    private const val Opaque: Int = 0xFF
    private const val OpaqueWhite: Int = 0xFFFFFFFF.toInt()
    private const val LiftingStep: Double = 0.05

    /** Play/pause, previous, next, favourite and lyrics icons of the widgets. */
    @JvmStatic
    fun controlIcon(accent: Int?): Int = accent?.let { visibleOnWidgetCard(it) } ?: FallbackWidgetIcon

    /** Fill of the widget progress bar, the one accent surface every size paints. */
    @JvmStatic
    fun progressFill(accent: Int?): Int = accent?.let { visibleOnWidgetCard(it) } ?: FallbackWidgetIcon

    /**
     * Soft glow drawn behind the play button, at [HighlightAlpha] opacity so the
     * dark card still reads as the surface and the accent reads as the light on
     * it. `null` with no cover, which is what tells the widgets to hide the
     * highlight instead of painting it in a guessed colour.
     */
    @JvmStatic
    fun highlightColor(accent: Int?): Int? =
        accent?.let { visibleOnWidgetCard(it) and 0x00FFFFFF or (HighlightAlpha shl 24) }

    /**
     * Accent of the media notification, and of the large icon it paints when the
     * cover itself could not be decoded. `null` with no cover, which leaves the
     * notification on the platform default colour instead of forcing a colour on
     * it.
     */
    @JvmStatic
    fun notificationColor(accent: Int?): Int? = accent?.let { it or (Opaque shl 24) }

    /**
     * The accent, lifted towards white only as far as needed to stay visible on
     * the widget card. A cover colour that is already visible comes out
     * unchanged, so the widget keeps the exact colour of the artwork.
     */
    @JvmStatic
    fun visibleOnWidgetCard(accent: Int): Int {
        val opaque = accent or (Opaque shl 24)
        if (relativeLuminance(opaque) >= MinimumWidgetIconLuminance) return opaque

        var fraction = LiftingStep
        while (fraction < 1.0) {
            val candidate = towardsWhite(opaque, fraction)
            if (relativeLuminance(candidate) >= MinimumWidgetIconLuminance) return candidate
            fraction += LiftingStep
        }
        return OpaqueWhite
    }

    /** WCAG relative luminance of an ARGB colour, ignoring its alpha. */
    @JvmStatic
    fun relativeLuminance(argb: Int): Double {
        val red = linearChannel(argb shr 16 and 0xFF)
        val green = linearChannel(argb shr 8 and 0xFF)
        val blue = linearChannel(argb and 0xFF)
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue
    }

    private fun linearChannel(channel: Int): Double {
        val srgb = channel / 255.0
        return if (srgb <= 0.03928) srgb / 12.92 else Math.pow((srgb + 0.055) / 1.055, 2.4)
    }

    private fun towardsWhite(argb: Int, fraction: Double): Int {
        fun mix(channel: Int): Int =
            (channel + (0xFF - channel) * fraction).toInt().coerceIn(0, 0xFF)
        return (Opaque shl 24) or
            (mix(argb shr 16 and 0xFF) shl 16) or
            (mix(argb shr 8 and 0xFF) shl 8) or
            mix(argb and 0xFF)
    }
}
