package com.zerodb.audio.data.media

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.zerodb.audio.domain.model.LibraryTrack
import com.zerodb.audio.domain.port.LibraryScannerPort
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Fast Android `MediaStore` local lossless/audio library scanner implementing `LibraryScannerPort`.
 * Includes an in-memory LRU artwork cache for smooth 120fps Compose scrolling.
 */
class AndroidLibraryScanner(private val appContext: Context) : LibraryScannerPort {

    private val artCache = object : LruCache<Long, ByteArray>(16 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: ByteArray): Int = value.size
    }

    override fun scanLocalAudioLibrary(): List<LibraryTrack> {
        val tracks = mutableListOf<LibraryTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.DURATION} >= 3000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            appContext.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    val displayName = cursor.getString(nameCol) ?: ""
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = cursor.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "Unknown Album" else rawAlbum
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durCol)
                    val mime = cursor.getString(mimeCol) ?: ""
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null

                    val folder = when {
                        relCol >= 0 && !cursor.getString(relCol).isNullOrBlank() ->
                            cursor.getString(relCol).trimEnd('/').substringAfterLast('/', "Music")
                        !filePath.isNullOrBlank() ->
                            File(filePath).parentFile?.name ?: "Music"
                        else -> "Music"
                    }

                    val ext = displayName.substringAfterLast('.', "").uppercase()
                    val formatTag = when {
                        ext in setOf("FLAC", "WAV", "ALAC", "AIF", "AIFF", "M4A", "MP3", "OGG", "OPUS", "AAC") -> ext
                        mime.contains("flac", true) -> "FLAC"
                        mime.contains("wav", true) -> "WAV"
                        mime.contains("mp4", true) || mime.contains("m4a", true) -> "M4A"
                        mime.contains("mpeg", true) -> "MP3"
                        else -> "AUDIO"
                    }
                    val isLossless = formatTag in setOf("FLAC", "WAV", "ALAC", "AIF", "AIFF")

                    tracks += LibraryTrack(
                        id = id,
                        contentUri = contentUri,
                        filePath = filePath,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        folderName = folder,
                        durationMs = durationMs,
                        formatTag = formatTag,
                        isLossless = isLossless,
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }

        return tracks
    }

    override fun loadTrackArtworkBytes(track: LibraryTrack): ByteArray? {
        artCache.get(track.albumId)?.let { return it }

        val uri = Uri.parse(track.contentUri)
        val bytes = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val bmp = appContext.contentResolver.loadThumbnail(uri, Size(640, 640), null)
                ByteArrayOutputStream().use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    out.toByteArray()
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } ?: try {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(appContext, uri)
                mmr.embeddedPicture
            } finally {
                mmr.release()
            }
        } catch (_: Exception) {
            null
        }

        if (bytes != null) {
            artCache.put(track.albumId, bytes)
        }
        return bytes
    }
}
