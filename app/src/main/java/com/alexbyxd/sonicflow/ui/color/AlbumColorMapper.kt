package com.alexbyxd.sonicflow.ui.color

/**
 * The Material 3 roles the app paints the interface with (S1), expressed as
 * ARGB ints so the mapper stays free of Android and Compose types and runs in
 * plain JVM unit tests.
 *
 * Every `on*` role is guaranteed to keep a readable contrast against the
 * surface it belongs to (S5); [AlbumColorMapper] enforces that by construction.
 */
data class AlbumColorRoles(
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondary: Int,
    val onSecondary: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiary: Int,
    val onTertiary: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val background: Int,
    val onBackground: Int,
    val surface: Int,
    val onSurface: Int,
    val surfaceContainerLowest: Int,
    val surfaceContainerLow: Int,
    val surfaceContainer: Int,
    val surfaceContainerHigh: Int,
    val surfaceContainerHighest: Int,
    val surfaceVariant: Int,
    val onSurfaceVariant: Int,
    val outline: Int,
    val outlineVariant: Int
) {
    /** Role name to ARGB, for diagnostics, tests and non-Compose consumers. */
    fun asMap(): Map<String, Int> = linkedMapOf(
        "primary" to primary,
        "onPrimary" to onPrimary,
        "primaryContainer" to primaryContainer,
        "onPrimaryContainer" to onPrimaryContainer,
        "secondary" to secondary,
        "onSecondary" to onSecondary,
        "secondaryContainer" to secondaryContainer,
        "onSecondaryContainer" to onSecondaryContainer,
        "tertiary" to tertiary,
        "onTertiary" to onTertiary,
        "tertiaryContainer" to tertiaryContainer,
        "onTertiaryContainer" to onTertiaryContainer,
        "background" to background,
        "onBackground" to onBackground,
        "surface" to surface,
        "onSurface" to onSurface,
        "surfaceContainerLowest" to surfaceContainerLowest,
        "surfaceContainerLow" to surfaceContainerLow,
        "surfaceContainer" to surfaceContainer,
        "surfaceContainerHigh" to surfaceContainerHigh,
        "surfaceContainerHighest" to surfaceContainerHighest,
        "surfaceVariant" to surfaceVariant,
        "onSurfaceVariant" to onSurfaceVariant,
        "outline" to outline,
        "outlineVariant" to outlineVariant
    )

    /**
     * Interpolates every role towards [other] by [fraction]. This is the
     * transition T3 runs, driven by a single animation weight so no role can
     * lag behind another and the interface moves as one.
     */
    fun blend(other: AlbumColorRoles, fraction: Float): AlbumColorRoles {
        if (fraction <= 0f) return this
        if (fraction >= 1f) return other
        fun mix(role: (AlbumColorRoles) -> Int): Int = lerpArgb(role(this), role(other), fraction)
        return AlbumColorRoles(
            primary = mix { it.primary },
            onPrimary = mix { it.onPrimary },
            primaryContainer = mix { it.primaryContainer },
            onPrimaryContainer = mix { it.onPrimaryContainer },
            secondary = mix { it.secondary },
            onSecondary = mix { it.onSecondary },
            secondaryContainer = mix { it.secondaryContainer },
            onSecondaryContainer = mix { it.onSecondaryContainer },
            tertiary = mix { it.tertiary },
            onTertiary = mix { it.onTertiary },
            tertiaryContainer = mix { it.tertiaryContainer },
            onTertiaryContainer = mix { it.onTertiaryContainer },
            background = mix { it.background },
            onBackground = mix { it.onBackground },
            surface = mix { it.surface },
            onSurface = mix { it.onSurface },
            surfaceContainerLowest = mix { it.surfaceContainerLowest },
            surfaceContainerLow = mix { it.surfaceContainerLow },
            surfaceContainer = mix { it.surfaceContainer },
            surfaceContainerHigh = mix { it.surfaceContainerHigh },
            surfaceContainerHighest = mix { it.surfaceContainerHighest },
            surfaceVariant = mix { it.surfaceVariant },
            onSurfaceVariant = mix { it.onSurfaceVariant },
            outline = mix { it.outline },
            outlineVariant = mix { it.outlineVariant }
        )
    }
}

/**
 * Maps the colours of an album cover to a full set of Material 3 roles (S2) in
 * which text stays readable whatever the cover looks like (S5).
 *
 * How the guarantee is kept:
 *
 * 1. Surfaces are built from the cover *hue and chroma only*, on fixed tonal
 *    (lightness) steps per theme. A cover that is almost white or almost black
 *    therefore cannot drag the surface with it — it only decides which colour
 *    family the interface is painted in.
 * 2. Text roles sit on tone steps far from their surface, so ordinary covers
 *    already pass.
 * 3. Every text role is finally pushed through [ensureContrast] against its own
 *    surface, which can always reach the required ratio because white and black
 *    cover the whole luminance range between them.
 */
object AlbumColorMapper {

    /** Readable body text, WCAG AA for normal size. */
    const val MINIMUM_TEXT_CONTRAST = 4.5

    /** Non-text tokens such as [AlbumColorRoles.outline] stay visible. */
    const val MINIMUM_OUTLINE_CONTRAST = 3.0

    /** Below this saturation a swatch is a grey: it must not tint the whole scheme. */
    private const val CHROMATIC_THRESHOLD = 0.10f

    /** The app base theme, for the no-cover fallback (S2). */
    fun base(dark: Boolean): AlbumColorRoles = if (dark) baseDark else baseLight

    /**
     * Roles derived from [palette]. Falls back to [base] when the palette has no
     * cover, so a caller can never end up with a colourless screen.
     */
    fun fromCover(palette: ArtworkPalette, dark: Boolean): AlbumColorRoles {
        val dominant = palette.dominant ?: return base(dark)
        return generated(dominant, palette.vibrant, dark)
    }

    private val baseDark: AlbumColorRoles by lazy {
        enforceContrast(
            AlbumColorRoles(
                primary = AppBaseColors.Dark.primary,
                onPrimary = AppBaseColors.Dark.onPrimary,
                primaryContainer = AppBaseColors.Dark.primaryContainer,
                onPrimaryContainer = AppBaseColors.Dark.onPrimaryContainer,
                secondary = AppBaseColors.Dark.secondary,
                onSecondary = AppBaseColors.Dark.onSecondary,
                secondaryContainer = AppBaseColors.Dark.secondaryContainer,
                onSecondaryContainer = AppBaseColors.Dark.onSecondaryContainer,
                tertiary = AppBaseColors.Dark.tertiary,
                onTertiary = AppBaseColors.Dark.onTertiary,
                tertiaryContainer = AppBaseColors.Dark.tertiaryContainer,
                onTertiaryContainer = AppBaseColors.Dark.onTertiaryContainer,
                background = AppBaseColors.Dark.background,
                onBackground = AppBaseColors.Dark.onBackground,
                surface = AppBaseColors.Dark.surface,
                onSurface = AppBaseColors.Dark.onSurface,
                surfaceContainerLowest = AppBaseColors.Dark.surfaceContainerLowest,
                surfaceContainerLow = AppBaseColors.Dark.surfaceContainerLow,
                surfaceContainer = AppBaseColors.Dark.surfaceContainer,
                surfaceContainerHigh = AppBaseColors.Dark.surfaceContainerHigh,
                surfaceContainerHighest = AppBaseColors.Dark.surfaceContainerHighest,
                surfaceVariant = AppBaseColors.Dark.surfaceVariant,
                onSurfaceVariant = AppBaseColors.Dark.onSurfaceVariant,
                outline = AppBaseColors.Dark.outline,
                outlineVariant = AppBaseColors.Dark.outlineVariant
            )
        )
    }

    private val baseLight: AlbumColorRoles by lazy {
        enforceContrast(
            AlbumColorRoles(
                primary = AppBaseColors.Light.primary,
                onPrimary = AppBaseColors.Light.onPrimary,
                primaryContainer = AppBaseColors.Light.primaryContainer,
                onPrimaryContainer = AppBaseColors.Light.onPrimaryContainer,
                secondary = AppBaseColors.Light.secondary,
                onSecondary = AppBaseColors.Light.onSecondary,
                secondaryContainer = AppBaseColors.Light.secondaryContainer,
                onSecondaryContainer = AppBaseColors.Light.onSecondaryContainer,
                tertiary = AppBaseColors.Light.tertiary,
                onTertiary = AppBaseColors.Light.onTertiary,
                tertiaryContainer = AppBaseColors.Light.tertiaryContainer,
                onTertiaryContainer = AppBaseColors.Light.onTertiaryContainer,
                background = AppBaseColors.Light.background,
                onBackground = AppBaseColors.Light.onBackground,
                surface = AppBaseColors.Light.surface,
                onSurface = AppBaseColors.Light.onSurface,
                surfaceContainerLowest = AppBaseColors.Light.surfaceContainerLowest,
                surfaceContainerLow = AppBaseColors.Light.surfaceContainerLow,
                surfaceContainer = AppBaseColors.Light.surfaceContainer,
                surfaceContainerHigh = AppBaseColors.Light.surfaceContainerHigh,
                surfaceContainerHighest = AppBaseColors.Light.surfaceContainerHighest,
                surfaceVariant = AppBaseColors.Light.surfaceVariant,
                onSurfaceVariant = AppBaseColors.Light.onSurfaceVariant,
                outline = AppBaseColors.Light.outline,
                outlineVariant = AppBaseColors.Light.outlineVariant
            )
        )
    }

    /** Tone steps of one theme: the only thing `dark` changes besides the chroma caps. */
    private class Tones(
        val background: Float,
        val surface: Float,
        val surfaceContainerLowest: Float,
        val surfaceContainerLow: Float,
        val surfaceContainer: Float,
        val surfaceContainerHigh: Float,
        val surfaceContainerHighest: Float,
        val onSurface: Float,
        val surfaceVariant: Float,
        val onSurfaceVariant: Float,
        val primary: Float,
        val onPrimary: Float,
        val primaryContainer: Float,
        val onPrimaryContainer: Float,
        val secondary: Float,
        val onSecondary: Float,
        val secondaryContainer: Float,
        val onSecondaryContainer: Float,
        val tertiary: Float,
        val onTertiary: Float,
        val tertiaryContainer: Float,
        val onTertiaryContainer: Float,
        val outline: Float,
        val outlineVariant: Float
    )

    private val darkTones = Tones(
        background = 0.05f,
        surface = 0.06f,
        surfaceContainerLowest = 0.03f,
        surfaceContainerLow = 0.08f,
        surfaceContainer = 0.11f,
        surfaceContainerHigh = 0.15f,
        surfaceContainerHighest = 0.20f,
        onSurface = 0.94f,
        surfaceVariant = 0.26f,
        onSurfaceVariant = 0.82f,
        primary = 0.78f,
        onPrimary = 0.14f,
        primaryContainer = 0.26f,
        onPrimaryContainer = 0.92f,
        secondary = 0.72f,
        onSecondary = 0.14f,
        secondaryContainer = 0.24f,
        onSecondaryContainer = 0.90f,
        tertiary = 0.72f,
        onTertiary = 0.14f,
        tertiaryContainer = 0.24f,
        onTertiaryContainer = 0.90f,
        outline = 0.62f,
        outlineVariant = 0.30f
    )

    private val lightTones = Tones(
        background = 0.98f,
        surface = 0.98f,
        surfaceContainerLowest = 1.00f,
        surfaceContainerLow = 0.96f,
        surfaceContainer = 0.94f,
        surfaceContainerHigh = 0.90f,
        surfaceContainerHighest = 0.86f,
        onSurface = 0.12f,
        surfaceVariant = 0.88f,
        onSurfaceVariant = 0.30f,
        primary = 0.40f,
        onPrimary = 0.98f,
        primaryContainer = 0.88f,
        onPrimaryContainer = 0.14f,
        secondary = 0.44f,
        onSecondary = 0.98f,
        secondaryContainer = 0.88f,
        onSecondaryContainer = 0.14f,
        tertiary = 0.44f,
        onTertiary = 0.98f,
        tertiaryContainer = 0.88f,
        onTertiaryContainer = 0.14f,
        outline = 0.50f,
        outlineVariant = 0.80f
    )

    private fun generated(dominant: Int, vibrant: Int?, dark: Boolean): AlbumColorRoles {
        val tones = if (dark) darkTones else lightTones
        val dominantHsl = argbToHsl(dominant)
        val vibrantHsl = vibrant?.let(::argbToHsl)

        // A grey cover must not paint a grey-with-a-random-hue interface: when
        // neither swatch is chromatic the whole scheme is neutral.
        val chromaticHsl = vibrantHsl?.takeIf { it[1] >= CHROMATIC_THRESHOLD }
            ?: dominantHsl.takeIf { it[1] >= CHROMATIC_THRESHOLD }
        val hue = chromaticHsl?.get(0) ?: dominantHsl[0]
        val seedChroma = chromaticHsl?.get(1) ?: 0f
        val chromatic = chromaticHsl != null

        val surfaceChroma = if (chromatic) (seedChroma * 0.20f).coerceIn(0.02f, if (dark) 0.10f else 0.16f) else 0f
        val primaryChroma = if (chromatic) seedChroma.coerceIn(0.45f, 0.85f) else 0f
        val containerChroma = if (chromatic) (seedChroma * 0.55f).coerceIn(0.20f, 0.55f) else 0f
        val secondaryChroma = if (chromatic) (seedChroma * 0.50f).coerceIn(0.15f, 0.40f) else 0f
        val tertiaryHue = (hue + 60f) % 360f
        val tertiaryChroma = if (chromatic) (seedChroma * 0.60f).coerceIn(0.20f, 0.45f) else 0f

        fun tone(hueForRole: Float, chroma: Float, lightness: Float): Int =
            hslToArgb(hueForRole, chroma, lightness)

        val surface = tone(hue, surfaceChroma, tones.surface)
        val background = tone(hue, surfaceChroma, tones.background)

        return enforceContrast(
            AlbumColorRoles(
                primary = tone(hue, primaryChroma, tones.primary),
                onPrimary = tone(hue, primaryChroma, tones.onPrimary),
                primaryContainer = tone(hue, containerChroma, tones.primaryContainer),
                onPrimaryContainer = tone(hue, containerChroma, tones.onPrimaryContainer),
                secondary = tone(hue, secondaryChroma, tones.secondary),
                onSecondary = tone(hue, secondaryChroma, tones.onSecondary),
                secondaryContainer = tone(hue, secondaryChroma, tones.secondaryContainer),
                onSecondaryContainer = tone(hue, secondaryChroma, tones.onSecondaryContainer),
                tertiary = tone(tertiaryHue, tertiaryChroma, tones.tertiary),
                onTertiary = tone(tertiaryHue, tertiaryChroma, tones.onTertiary),
                tertiaryContainer = tone(tertiaryHue, tertiaryChroma, tones.tertiaryContainer),
                onTertiaryContainer = tone(tertiaryHue, tertiaryChroma, tones.onTertiaryContainer),
                background = background,
                onBackground = tone(hue, surfaceChroma, tones.onSurface),
                surface = surface,
                onSurface = tone(hue, surfaceChroma, tones.onSurface),
                surfaceContainerLowest = tone(hue, surfaceChroma, tones.surfaceContainerLowest),
                surfaceContainerLow = tone(hue, surfaceChroma, tones.surfaceContainerLow),
                surfaceContainer = tone(hue, surfaceChroma, tones.surfaceContainer),
                surfaceContainerHigh = tone(hue, surfaceChroma, tones.surfaceContainerHigh),
                surfaceContainerHighest = tone(hue, surfaceChroma, tones.surfaceContainerHighest),
                surfaceVariant = tone(hue, surfaceChroma * 2f, tones.surfaceVariant),
                onSurfaceVariant = tone(hue, surfaceChroma * 2f, tones.onSurfaceVariant),
                outline = tone(hue, surfaceChroma * 2f, tones.outline),
                outlineVariant = tone(hue, surfaceChroma * 2f, tones.outlineVariant)
            )
        )
    }

    /**
     * Pushes every text role to at least [MINIMUM_TEXT_CONTRAST] against each
     * surface it can be written on, and the outline to
     * [MINIMUM_OUTLINE_CONTRAST] against the surface. Roles are only ever moved
     * towards the extreme of their own hue, so this cannot introduce a new hue.
     */
    private fun enforceContrast(roles: AlbumColorRoles): AlbumColorRoles {
        val surfaces = listOf(
            roles.background,
            roles.surface,
            roles.surfaceContainerLowest,
            roles.surfaceContainerLow,
            roles.surfaceContainer,
            roles.surfaceContainerHigh,
            roles.surfaceContainerHighest
        )

        var onSurface = roles.onSurface
        var onBackground = roles.onBackground
        for (surface in surfaces) {
            onSurface = ensureContrast(onSurface, surface, MINIMUM_TEXT_CONTRAST)
            onBackground = ensureContrast(onBackground, surface, MINIMUM_TEXT_CONTRAST)
        }
        var onSurfaceVariant = roles.onSurfaceVariant
        onSurfaceVariant = ensureContrast(onSurfaceVariant, roles.surfaceVariant, MINIMUM_TEXT_CONTRAST)
        for (surface in surfaces) {
            onSurfaceVariant = ensureContrast(onSurfaceVariant, surface, MINIMUM_TEXT_CONTRAST)
        }

        return roles.copy(
            onSurface = onSurface,
            onBackground = onBackground,
            onSurfaceVariant = onSurfaceVariant,
            onPrimary = ensureContrast(roles.onPrimary, roles.primary, MINIMUM_TEXT_CONTRAST),
            onPrimaryContainer = ensureContrast(
                roles.onPrimaryContainer,
                roles.primaryContainer,
                MINIMUM_TEXT_CONTRAST
            ),
            onSecondary = ensureContrast(roles.onSecondary, roles.secondary, MINIMUM_TEXT_CONTRAST),
            onSecondaryContainer = ensureContrast(
                roles.onSecondaryContainer,
                roles.secondaryContainer,
                MINIMUM_TEXT_CONTRAST
            ),
            onTertiary = ensureContrast(roles.onTertiary, roles.tertiary, MINIMUM_TEXT_CONTRAST),
            onTertiaryContainer = ensureContrast(
                roles.onTertiaryContainer,
                roles.tertiaryContainer,
                MINIMUM_TEXT_CONTRAST
            ),
            outline = ensureContrast(roles.outline, roles.surface, MINIMUM_OUTLINE_CONTRAST)
        )
    }
}
