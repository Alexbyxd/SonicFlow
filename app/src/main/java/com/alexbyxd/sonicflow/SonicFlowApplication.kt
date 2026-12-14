package com.alexbyxd.sonicflow

import android.annotation.SuppressLint
import android.app.Application
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.bumptech.glide.Glide
import com.bumptech.glide.GlideBuilder
import com.alexbyxd.sonicflow.ui.LanguageSettings
import com.alexbyxd.sonicflow.util.CacheManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SonicFlowApplication : Application(), ImageLoaderFactory {

    companion object {
        lateinit var instance: SonicFlowApplication
            private set
    }


    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25) // Dedicated high-speed memory cache (25% of available application heap)
                    .strongReferencesEnabled(true)
                    .weakReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(this.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(250 * 1024 * 1024) // 250MB size quota for offline artwork persistent caching
                    .build()
            }
            .crossfade(true)
            .crossfade(300) // Expressive 300ms transition fade-in
            .allowHardware(true) // Offload rendering directly to GPU hardware buffers for zero UI thread lag
            .allowRgb565(false) // Disable 16-bit compression to ensure pure ARGB_8888 color resolution on premium displays
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    @SuppressLint("VisibleForTests")
    override fun onCreate() {
        super.onCreate()
        instance = this

        // Per-app language (S6): Latin American Spanish on a fresh install,
        // then whatever the user picked in Settings / system per-app settings.
        LanguageSettings.initialize(this)

        // Warm up native FFmpeg binaries in background thread so playback can bind instantly later
        Thread {
            try {
                com.arthenica.ffmpegkit.FFmpegKitConfig.ignoreSignal(com.arthenica.ffmpegkit.Signal.SIGXCPU)
                com.arthenica.ffmpegkit.FFmpegKit.executeAsync("-version") { }
            } catch (_: Exception) {
            }
        }.start()
        
        // Initialize global theme mode
        val prefs = getSharedPreferences("AppSettings", MODE_PRIVATE)
        val isDarkMode = prefs.getBoolean("dark_mode", true)
        AppCompatDelegate.setDefaultNightMode(
            if (isDarkMode) AppCompatDelegate.MODE_NIGHT_YES 
            else AppCompatDelegate.MODE_NIGHT_NO
        )

        // Wallpaper dynamic colours are not applied any more (S2): SonicFlowTheme
        // paints the app from the cover palette and falls back to the base theme,
        // so nothing re-applies the system palette over the cover scheme.

        // Suppress expected Glide warnings for missing album arts
        Glide.init(this, GlideBuilder().setLogLevel(Log.ERROR))

        // Clean up old temp files on app start
        CacheManager.clearOldCache(this)
    }
}
