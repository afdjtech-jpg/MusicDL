package com.personal.musicdl

import android.app.Application
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.Size
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options

class App : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(SongArtFetcher.Factory())
            add(SongArtKeyer())
        }
        .crossfade(true)
        .build()
}

/** Portada incrustada en un archivo de audio local. */
data class SongArt(val uri: Uri)

val Song.art get() = SongArt(uri)

class SongArtFetcher(private val data: SongArt, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bmp = options.context.contentResolver.loadThumbnail(data.uri, Size(512, 512), null)
        return DrawableResult(BitmapDrawable(options.context.resources, bmp), isSampled = true, dataSource = DataSource.DISK)
    }

    class Factory : Fetcher.Factory<SongArt> {
        override fun create(data: SongArt, options: Options, imageLoader: ImageLoader): Fetcher =
            SongArtFetcher(data, options)
    }
}

class SongArtKeyer : Keyer<SongArt> {
    override fun key(data: SongArt, options: Options): String = "art:" + data.uri
}
