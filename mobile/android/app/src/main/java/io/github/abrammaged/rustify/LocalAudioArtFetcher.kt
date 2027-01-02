package io.github.abrammaged.rustify

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import coil.size.pxOrElse
import java.io.File

/**
 * Coil [Fetcher] for local audio cover art (`rustify-local-art://audio?...`).
 * Uses Android's native MediaStore thumbnail loader (API 29+), [MediaMetadataRetriever]
 * embedded picture extraction, and MediaStore album-art fallback without writing any
 * extra files to the user's storage.
 */
object LocalAudioArt {
    const val SCHEME = "rustify-local-art"

    fun buildUri(audioId: Long?, albumId: Long?, filePath: String?, fallbackFile: String? = null): String {
        val b = Uri.Builder()
            .scheme(SCHEME)
            .authority("audio")
        if (audioId != null && audioId > 0L) b.appendQueryParameter("id", audioId.toString())
        if (albumId != null && albumId > 0L) b.appendQueryParameter("album", albumId.toString())
        if (!filePath.isNullOrBlank()) b.appendQueryParameter("path", filePath)
        if (!fallbackFile.isNullOrBlank()) b.appendQueryParameter("fallback", fallbackFile)
        return b.build().toString()
    }

    /** Queries Android MediaStore once to map local file paths to `(audioId, albumId)`. */
    fun queryMediaStoreIndex(context: Context): Map<String, Pair<Long, Long>> {
        val out = HashMap<String, Pair<Long, Long>>()
        runCatching {
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DATA,
            )
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                while (cursor.moveToNext()) {
                    if (idCol < 0 || dataCol < 0) continue
                    val path = cursor.getString(dataCol) ?: continue
                    val id = cursor.getLong(idCol)
                    val albumId = if (albumCol >= 0) cursor.getLong(albumCol) else 0L
                    out[path] = id to albumId
                }
            }
        }
        return out
    }

    /** Looks up `(audioId, albumId)` by exact path first, normalizing `/sdcard/` symlink lazily only on miss. */
    fun lookupMediaIds(index: Map<String, Pair<Long, Long>>, filePath: String): Pair<Long, Long>? {
        index[filePath]?.let { return it }
        val normalized = if (filePath.startsWith("/sdcard/")) {
            "/storage/emulated/0/" + filePath.removePrefix("/sdcard/")
        } else {
            runCatching { File(filePath).canonicalPath }.getOrNull()
        }
        return normalized?.let { index[it] }
    }
}

class LocalAudioArtFetcher(
    private val context: Context,
    private val uri: Uri,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val targetW = options.size.width.pxOrElse { 512 }.coerceIn(64, 1024)
        val targetH = options.size.height.pxOrElse { 512 }.coerceIn(64, 1024)
        val audioId = uri.getQueryParameter("id")?.toLongOrNull()
        val albumId = uri.getQueryParameter("album")?.toLongOrNull()
        val filePath = uri.getQueryParameter("path")
        val fallbackFile = uri.getQueryParameter("fallback")

        val bmp = loadBitmap(audioId, albumId, filePath, fallbackFile, targetW, targetH) ?: return null
        val safeBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            bmp.config == Bitmap.Config.HARDWARE &&
            options.config != Bitmap.Config.HARDWARE
        ) {
            bmp.copy(Bitmap.Config.ARGB_8888, false)?.also { bmp.recycle() } ?: bmp
        } else {
            bmp
        }
        return DrawableResult(
            drawable = safeBmp.toDrawable(context.resources),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    private fun loadBitmap(
        audioId: Long?,
        albumId: Long?,
        filePath: String?,
        fallbackFile: String?,
        targetW: Int,
        targetH: Int,
    ): Bitmap? {
        // 1. Android 10+ native MediaStore thumbnail (reads embedded MP3/M4A/FLAC/OGG art + folder cover.jpg).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && audioId != null && audioId > 0L) {
            val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, audioId)
            val thumb = runCatching {
                context.contentResolver.loadThumbnail(contentUri, Size(targetW, targetH), null)
            }.getOrNull()
            if (thumb != null) return thumb
        }

        // 2. Direct MediaMetadataRetriever embedded picture (works for unindexed files & all API levels).
        val embedded = runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                val openedByUri = if (audioId != null && audioId > 0L) {
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, audioId)
                    runCatching {
                        mmr.setDataSource(context, contentUri)
                        true
                    }.getOrDefault(false)
                } else {
                    false
                }
                if (!openedByUri) {
                    if (!filePath.isNullOrBlank() && File(filePath).isFile) {
                        mmr.setDataSource(filePath)
                    } else {
                        return@runCatching null
                    }
                }
                mmr.embeddedPicture
            } finally {
                runCatching { mmr.release() }
            }
        }.getOrNull()
        if (embedded != null && embedded.isNotEmpty()) {
            decodeSampled(embedded, targetW, targetH)?.let { return it }
        }

        // 3. Classic MediaStore album-art provider URI.
        if (albumId != null && albumId > 0L) {
            val albumUri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
            val bytes = runCatching {
                context.contentResolver.openInputStream(albumUri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                decodeSampled(bytes, targetW, targetH)?.let { return it }
            }
        }

        // 4. Rust-extracted cover cache file fallback (if present).
        if (!fallbackFile.isNullOrBlank()) {
            val cleanPath = fallbackFile.removePrefix("file://")
            val f = File(cleanPath)
            if (f.isFile) {
                runCatching { f.readBytes() }.getOrNull()?.let { bytes ->
                    decodeSampled(bytes, targetW, targetH)?.let { return it }
                }
            }
        }
        return null
    }

    private fun decodeSampled(bytes: ByteArray, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= reqW && bounds.outHeight / (sample * 2) >= reqH) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    class Factory(private val context: Context) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != LocalAudioArt.SCHEME) return null
            return LocalAudioArtFetcher(context.applicationContext, data, options)
        }
    }
}
