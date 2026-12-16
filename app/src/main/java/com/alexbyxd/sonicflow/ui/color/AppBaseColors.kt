package com.alexbyxd.sonicflow.ui.color

/**
 * The fixed app palette the theme falls back to when no cover is available
 * (S2): the same tonal values SonicFlow has always shipped, kept as plain ARGB
 * ints so both the Compose theme and the pure mapper can read them.
 *
 * The dark set mirrors the values in `ui/theme/Color.kt`; the light set is the
 * Material 3 baseline those values are derived from.
 */
object AppBaseColors {

    object Dark {
        val primary = 0xFFD0BCFF.toInt()
        val onPrimary = 0xFF381E72.toInt()
        val primaryContainer = 0xFF4F378B.toInt()
        val onPrimaryContainer = 0xFFEADDFF.toInt()

        val secondary = 0xFFCCC2DC.toInt()
        val onSecondary = 0xFF332D41.toInt()
        val secondaryContainer = 0xFF4A4458.toInt()
        val onSecondaryContainer = 0xFFE8DEF8.toInt()

        val tertiary = 0xFFEFB8C8.toInt()
        val onTertiary = 0xFF492532.toInt()
        val tertiaryContainer = 0xFF633B48.toInt()
        val onTertiaryContainer = 0xFFFFD8E4.toInt()

        val background = 0xFF1C1B1F.toInt()
        val onBackground = 0xFFE6E1E5.toInt()
        val surface = 0xFF1C1B1F.toInt()
        val onSurface = 0xFFE6E1E5.toInt()

        val surfaceContainerLowest = 0xFF0F0D13.toInt()
        val surfaceContainerLow = 0xFF1D1B20.toInt()
        val surfaceContainer = 0xFF211F26.toInt()
        val surfaceContainerHigh = 0xFF2B2930.toInt()
        val surfaceContainerHighest = 0xFF36343B.toInt()

        val surfaceVariant = 0xFF49454F.toInt()
        val onSurfaceVariant = 0xFFCAC4D0.toInt()

        val outline = 0xFF938F99.toInt()
        val outlineVariant = 0xFF44474E.toInt()
    }

    object Light {
        val primary = 0xFF6750A4.toInt()
        val onPrimary = 0xFFFFFFFF.toInt()
        val primaryContainer = 0xFFEADDFF.toInt()
        val onPrimaryContainer = 0xFF21005D.toInt()

        val secondary = 0xFF625B71.toInt()
        val onSecondary = 0xFFFFFFFF.toInt()
        val secondaryContainer = 0xFFE8DEF8.toInt()
        val onSecondaryContainer = 0xFF1D192B.toInt()

        val tertiary = 0xFF7D5260.toInt()
        val onTertiary = 0xFFFFFFFF.toInt()
        val tertiaryContainer = 0xFFFFD8E4.toInt()
        val onTertiaryContainer = 0xFF31111D.toInt()

        val background = 0xFFFFFBFE.toInt()
        val onBackground = 0xFF1C1B1F.toInt()
        val surface = 0xFFFFFBFE.toInt()
        val onSurface = 0xFF1C1B1F.toInt()

        val surfaceContainerLowest = 0xFFFFFFFF.toInt()
        val surfaceContainerLow = 0xFFF7F2FA.toInt()
        val surfaceContainer = 0xFFF3EDF7.toInt()
        val surfaceContainerHigh = 0xFFECE6F0.toInt()
        val surfaceContainerHighest = 0xFFE6E0E9.toInt()

        val surfaceVariant = 0xFFE7E0EC.toInt()
        val onSurfaceVariant = 0xFF49454F.toInt()

        val outline = 0xFF79747E.toInt()
        val outlineVariant = 0xFFCAC4D0.toInt()
    }
}
