package dev.knour.playnitecompanion

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache

class PlayniteApplication : Application(), ImageLoaderFactory {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            // Keep cover images in the disk cache even after HTTP cache headers expire,
            // so browsed covers remain available when the PC is offline.
            .respectCacheHeaders(false)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(1024L * 1024L * 1024L)
                    .build()
            }
            .build()
}
