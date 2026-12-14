package com.alexbyxd.sonicflow.di

import android.content.Context
import com.alexbyxd.sonicflow.data.lyrics.translate.LibreTranslateClient
import com.alexbyxd.sonicflow.data.lyrics.translate.LibreTranslateSource
import com.alexbyxd.sonicflow.data.lyrics.translate.LyricsTranslationProvider
import com.alexbyxd.sonicflow.data.lyrics.translate.LyricsTranslationSource
import com.alexbyxd.sonicflow.data.lyrics.translate.MlKitTranslationEngineImpl
import com.alexbyxd.sonicflow.data.lyrics.translate.MlKitTranslationSource
import com.alexbyxd.sonicflow.data.lyrics.translate.MyMemoryTranslationSource
import com.alexbyxd.sonicflow.data.lyrics.translate.OkHttpTranslationHttp
import com.alexbyxd.sonicflow.data.lyrics.translate.TranslationHttp
import com.alexbyxd.sonicflow.data.lyrics.translate.TranslationSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TranslationModule {

    @Provides
    @Singleton
    fun provideTranslationHttp(): TranslationHttp {
        return OkHttpTranslationHttp()
    }

    /**
     * Single session-wide provider: its in-memory cache is what guarantees a
     * song + target language is only ever translated once.
     *
     * Sources are ordered like the artwork provider's: ML Kit on-device
     * translation is tried first (offline once its models are downloaded, no
     * quota, lyrics stay on the device), the keyless MyMemory API is the
     * fallback when ML Kit is unavailable or cannot download a model, and the
     * LibreTranslate-compatible endpoint the user configured (if any) is only
     * appended last. The per-call provider reads the setting each time, so
     * changing it in Settings takes effect without an app restart.
     */
    @Provides
    @Singleton
    fun provideLyricsTranslationProvider(
        http: TranslationHttp,
        @ApplicationContext context: Context
    ): LyricsTranslationProvider {
        val libreClient = LibreTranslateClient(http)
        val mlKitEngine = MlKitTranslationEngineImpl()
        return LyricsTranslationProvider(
            sourcesProvider = {
                val sources = mutableListOf<LyricsTranslationSource>()
                sources += MlKitTranslationSource(mlKitEngine)
                sources += MyMemoryTranslationSource(http)
                TranslationSettings.configuredEndpoint(context)?.let { endpoint ->
                    sources += LibreTranslateSource(libreClient) { endpoint }
                }
                sources
            }
        )
    }
}
