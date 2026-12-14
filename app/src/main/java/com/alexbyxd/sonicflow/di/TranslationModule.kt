package com.alexbyxd.sonicflow.di

import android.content.Context
import com.alexbyxd.sonicflow.data.lyrics.translate.LyricsTranslationProvider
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
     * song + target language is only ever translated once. The endpoint is read
     * per call so changing it in Settings takes effect without an app restart.
     */
    @Provides
    @Singleton
    fun provideLyricsTranslationProvider(
        http: TranslationHttp,
        @ApplicationContext context: Context
    ): LyricsTranslationProvider {
        return LyricsTranslationProvider(
            http = http,
            endpointProvider = { TranslationSettings.endpoint(context) }
        )
    }
}
