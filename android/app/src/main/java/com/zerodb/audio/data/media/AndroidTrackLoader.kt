package com.zerodb.audio.data.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.zerodb.audio.domain.model.LoadedTrack
import com.zerodb.audio.domain.port.TrackLoaderPort
import java.io.File

/**
 * Android `ContentResolver` + `MediaMetadataRetriever` adapter implementing `TrackLoaderPort`.
 */
class AndroidTrackLoader(private val appContext: Context) : TrackLoaderPort {

    override fun loadFromUriString(uriString: String): LoadedTrack? {
        val uri = Uri.parse(uriString)
        val cachedFile = try {
            val outFile = File(appContext.cacheDir, "active_track.audio")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            return null
        }

        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(appContext, uri)
            val title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "Local Lossless Track"
            val artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val artistAlbum = listOfNotNull(artist, album)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            val artworkBytes = mmr.embeddedPicture

            LoadedTrack(
                localFilePath = cachedFile,
                title = title,
                artistAlbum = artistAlbum,
                embeddedArtworkBytes = artworkBytes,
            )
        } catch (_: Exception) {
            LoadedTrack(
                localFilePath = cachedFile,
                title = uri.lastPathSegment?.substringAfterLast('/') ?: "Local Lossless Track",
                artistAlbum = "",
                embeddedArtworkBytes = null,
            )
        } finally {
            mmr.release()
        }
    }
}
