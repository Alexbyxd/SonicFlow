@file:Suppress("UNCHECKED_CAST")

package com.alexbyxd.sonicflow.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowCompat.getInsetsController
import com.alexbyxd.sonicflow.ui.color.AlbumColorMapper
import com.alexbyxd.sonicflow.ui.color.ArtworkPalette
import com.alexbyxd.sonicflow.ui.color.ArtworkPaletteStore

@Composable
fun <T> SharedPreferences.observeKey(key: String, defaultValue: T): State<T> {
    val state = remember { mutableStateOf(defaultValue) }
    DisposableEffect(this, key) {
        state.value = when (defaultValue) {
            is Boolean -> getBoolean(key, defaultValue) as T
            is String -> getString(key, defaultValue) as T
            is Float -> getFloat(key, defaultValue) as T
            is Int -> getInt(key, defaultValue) as T
            is Long -> getLong(key, defaultValue) as T
            else -> defaultValue
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, changedKey ->
            if (changedKey == key) {
                state.value = when (defaultValue) {
                    is Boolean -> prefs.getBoolean(key, defaultValue) as T
                    is String -> prefs.getString(key, defaultValue) as T
                    is Float -> prefs.getFloat(key, defaultValue) as T
                    is Int -> prefs.getInt(key, defaultValue) as T
                    is Long -> prefs.getLong(key, defaultValue) as T
                    else -> defaultValue
                }
            }
        }
        registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    return state
}

/** Duration of the cover-to-cover colour transition (S3). */
private const val PaletteTransitionMillis = 400

/**
 * SonicFlow's root composable theme.
 *
 * The palette of the playing album cover paints the whole interface (S1) and
 * replaces both the wallpaper dynamic colours and the fixed theme (S2); the
 * cover swatches come from [ArtworkPaletteStore], the single source of truth
 * that every screen, the media notification and the widgets share. With no
 * cover the app base scheme is used, never an uncoloured screen. Changing songs
 * animates the roles in [PaletteTransitionMillis] on top of the current theme
 * object, so nothing is recreated and nothing flickers (S3).
 *
 * @param darkTheme         Whether to use dark mode colors.
 * @param dynamicAlbumColor Explicit cover swatch, for previews and tests. When
 *                          `null` (the app path) the global cover palette drives
 *                          the theme.
 * @param content           The composable content.
 */
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SonicFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicAlbumColor: Int? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("AppSettings", Context.MODE_PRIVATE)
    }
    val amoledEnabled by prefs.observeKey("amoled_black", false)

    val coverPalette by ArtworkPaletteStore.palette.collectAsState()
    val targetPalette = remember(coverPalette, dynamicAlbumColor) {
        dynamicAlbumColor?.let { ArtworkPalette(dominant = it) } ?: coverPalette
    }

    // One animation drives everything: the swatches are interpolated, the roles
    // are re-derived from the interpolated swatch every frame, so no role can
    // lag behind another and the contrast rule holds on every frame of the
    // transition. The weight fades the cover scheme in and out of the base one.
    val baseSeed = remember(darkTheme) { AlbumColorMapper.base(darkTheme).primary }
    val animatedDominant by animateColorAsState(
        targetValue = Color(targetPalette.dominant ?: baseSeed),
        animationSpec = tween(PaletteTransitionMillis),
        label = "artworkDominant"
    )
    val animatedVibrant by animateColorAsState(
        targetValue = Color(targetPalette.vibrant ?: targetPalette.dominant ?: baseSeed),
        animationSpec = tween(PaletteTransitionMillis),
        label = "artworkVibrant"
    )
    val coverWeight by animateFloatAsState(
        targetValue = if (targetPalette.hasCover) 1f else 0f,
        animationSpec = tween(PaletteTransitionMillis),
        label = "artworkCoverWeight"
    )

    val roles = remember(animatedDominant, animatedVibrant, coverWeight, darkTheme) {
        val baseRoles = AlbumColorMapper.base(darkTheme)
        if (coverWeight <= 0f) {
            baseRoles
        } else {
            baseRoles.blend(
                AlbumColorMapper.fromCover(
                    ArtworkPalette(
                        dominant = animatedDominant.toArgb(),
                        vibrant = animatedVibrant.toArgb()
                    ),
                    darkTheme
                ),
                coverWeight
            )
        }
    }

    val colorScheme = remember(roles, darkTheme, amoledEnabled) {
        val scheme = roles.toColorScheme(darkTheme)
        if (darkTheme && amoledEnabled) scheme.withAmoledSurfaces() else scheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity()
            activity?.window?.let { window ->
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = Typography,
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
