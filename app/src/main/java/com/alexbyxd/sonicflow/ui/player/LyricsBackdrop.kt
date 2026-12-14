package com.alexbyxd.sonicflow.ui.player

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.artwork.rememberSongArtworkModel

/**
 * S15: full-bleed blurred cover behind the lyrics.
 *
 * The player sheet's own opaque background hides the shared [ArtworkPager]
 * layer behind the full player, so this draws the current cover above that
 * background and below the lyrics. API 31+ uses `Modifier.blur`; lower API
 * levels decode a tiny bitmap and scale it up (soft upscale) with a themed
 * gradient fallback when the song has no cover at all.
 */
@Composable
internal fun BlurredArtworkBackdrop(
    song: SongItem?,
    resolvedOnlineUrl: String?,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val model = rememberSongArtworkModel(song, resolvedOnlineUrl)
    val api31 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    if (model == null) {
        val scheme = MaterialTheme.colorScheme
        val fallbackBrush = remember(accentColor, scheme.surfaceVariant, scheme.primaryContainer) {
            Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.55f),
                    scheme.primaryContainer.copy(alpha = 0.75f),
                    scheme.surfaceVariant
                )
            )
        }
        Box(modifier = modifier.fillMaxSize().background(fallbackBrush))
        return
    }

    val request = remember(context, model, api31) {
        ImageRequest.Builder(context)
            .data(model)
            .crossfade(true)
            .apply {
                if (!api31) {
                    // Downscaled bitmap fallback for API < 31: a 32 px decode
                    // upscaled full-bleed reads as a soft blur.
                    size(32)
                }
            }
            .build()
    }

    val imageModifier = if (api31) {
        modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = 1.12f
                scaleY = 1.12f
            }
            .blur(radius = 42.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        modifier.fillMaxSize()
    }

    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = imageModifier
    )
}
