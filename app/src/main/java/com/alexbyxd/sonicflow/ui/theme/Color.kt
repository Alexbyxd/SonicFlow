package com.alexbyxd.sonicflow.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.alexbyxd.sonicflow.ui.color.AppBaseColors

// The fixed app palette, still exposed as Compose colours for the screens that
// need a literal. The values live in `ui/color/AppBaseColors`, which the theme
// fallback (S2) reads too, so the two can never drift apart.

val Primary = Color(AppBaseColors.Dark.primary)
val OnPrimary = Color(AppBaseColors.Dark.onPrimary)
val PrimaryContainer = Color(AppBaseColors.Dark.primaryContainer)
val OnPrimaryContainer = Color(AppBaseColors.Dark.onPrimaryContainer)

val Secondary = Color(AppBaseColors.Dark.secondary)
val OnSecondary = Color(AppBaseColors.Dark.onSecondary)
val SecondaryContainer = Color(AppBaseColors.Dark.secondaryContainer)
val OnSecondaryContainer = Color(AppBaseColors.Dark.onSecondaryContainer)

val Tertiary = Color(AppBaseColors.Dark.tertiary)
val OnTertiary = Color(AppBaseColors.Dark.onTertiary)
val TertiaryContainer = Color(AppBaseColors.Dark.tertiaryContainer)
val OnTertiaryContainer = Color(AppBaseColors.Dark.onTertiaryContainer)

val Error = Color(0xFFF2B8B5)
val OnError = Color(0xFF601410)
val ErrorContainer = Color(0xFF8C1D18)
val OnErrorContainer = Color(0xFFF9DEDC)

val Outline = Color(AppBaseColors.Dark.outline)
val OutlineVariant = Color(AppBaseColors.Dark.outlineVariant)

val Surface = Color(AppBaseColors.Dark.surface)
val OnSurface = Color(AppBaseColors.Dark.onSurface)
val SurfaceVariant = Color(AppBaseColors.Dark.surfaceVariant)
val OnSurfaceVariant = Color(AppBaseColors.Dark.onSurfaceVariant)

val SurfaceContainerLowest = Color(AppBaseColors.Dark.surfaceContainerLowest)
val SurfaceContainerLow = Color(AppBaseColors.Dark.surfaceContainerLow)
val SurfaceContainer = Color(AppBaseColors.Dark.surfaceContainer)
val SurfaceContainerHigh = Color(AppBaseColors.Dark.surfaceContainerHigh)
val SurfaceContainerHighest = Color(AppBaseColors.Dark.surfaceContainerHighest)

// Standard Android ARGB Ints for XML/Canvas/Legacy View compatibility
val PrimaryArgb: Int get() = Primary.toArgb()
val OnPrimaryArgb: Int get() = OnPrimary.toArgb()
val PrimaryContainerArgb: Int get() = PrimaryContainer.toArgb()
val OnPrimaryContainerArgb: Int get() = OnPrimaryContainer.toArgb()

val SecondaryArgb: Int get() = Secondary.toArgb()
val OnSecondaryArgb: Int get() = OnSecondary.toArgb()
val SecondaryContainerArgb: Int get() = SecondaryContainer.toArgb()
val OnSecondaryContainerArgb: Int get() = OnSecondaryContainer.toArgb()

val TertiaryArgb: Int get() = Tertiary.toArgb()

val SurfaceArgb: Int get() = Surface.toArgb()
val OnSurfaceArgb: Int get() = OnSurface.toArgb()
val SurfaceVariantArgb: Int get() = SurfaceVariant.toArgb()
val OnSurfaceVariantArgb: Int get() = OnSurfaceVariant.toArgb()

val SurfaceContainerLowestArgb: Int get() = SurfaceContainerLowest.toArgb()
val SurfaceContainerLowArgb: Int get() = SurfaceContainerLow.toArgb()
val SurfaceContainerArgb: Int get() = SurfaceContainer.toArgb()
val SurfaceContainerHighArgb: Int get() = SurfaceContainerHigh.toArgb()
val SurfaceContainerHighestArgb: Int get() = SurfaceContainerHighest.toArgb()
