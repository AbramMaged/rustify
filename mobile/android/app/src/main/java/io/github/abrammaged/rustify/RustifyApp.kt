package io.github.abrammaged.rustify

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File

class RustifyApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        RustifyBridge.init(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(LocalAudioArtFetcher.Factory(this@RustifyApp))
        }
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(File(cacheDir, "image_cache"))
                .maxSizeBytes(100L * 1024L * 1024L)
                .build()
        }
        .crossfade(150)
        // Spotify CDN art URLs are content-addressed, so aggressive caching avoids repeat fetches.
        .respectCacheHeaders(false)
        .build()
}
