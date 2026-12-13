package com.alexbyxd.sonicflow.di

import com.alexbyxd.sonicflow.data.artwork.ArtworkHttp
import com.alexbyxd.sonicflow.data.artwork.ArtworkProvider
import com.alexbyxd.sonicflow.data.artwork.DeezerArtworkSource
import com.alexbyxd.sonicflow.data.artwork.ItunesArtworkSource
import com.alexbyxd.sonicflow.data.artwork.OkHttpArtworkHttp
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ArtworkModule {

    @Provides
    @Singleton
    fun provideArtworkHttp(): ArtworkHttp {
        return OkHttpArtworkHttp()
    }

    /**
     * Single session-wide provider: its in-memory cache is what guarantees a
     * song is only ever looked up once.
     */
    @Provides
    @Singleton
    fun provideArtworkProvider(http: ArtworkHttp): ArtworkProvider {
        return ArtworkProvider(
            listOf(
                DeezerArtworkSource(http),
                ItunesArtworkSource(http)
            )
        )
    }
}
