package com.example.music001

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.io.Serializable

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val path: String,
    var albumArtUri: String?,
    var uri: Uri? = null,
    var timedLyrics: List<TimedLyricLine>? = null, // Added for timed lyrics
    val dateModified: Long // Added for recently added feature
) : Serializable {
    //    constructor() : this(0,"","","",0,"",null,null,0L) // Example if a default constructor was needed
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as Song

        if (id != other.id) return false
        if (title != other.title) return false
        if (artist != other.artist) return false
        if (album != other.album) return false
        if (duration != other.duration) return false
        if (path != other.path) return false
        if (albumArtUri != other.albumArtUri) return false
        if (uri != other.uri) return false
        // Consider if timedLyrics should be part of equality
        return dateModified == other.dateModified // Added dateModified
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + artist.hashCode()
        result = 31 * result + album.hashCode()
        result = 31 * result + duration.hashCode()
        result = 31 * result + path.hashCode()
        result = 31 * result + (albumArtUri?.hashCode() ?: 0)
        result = 31 * result + (uri?.hashCode() ?: 0)
        result = 31 * result + dateModified.hashCode() // Added dateModified
        // Consider if timedLyrics should be part of hashCode
        return result
    }
}

// Extension function to convert Song to MediaItem
fun Song.toMediaItem(): MediaItem {
    return MediaItem.Builder()
        .setMediaId(this.id.toString())
        .setUri(this.uri) // Assumes 'uri' on Song is an android.net.Uri
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(this.title)
                .setArtist(this.artist)
                .setAlbumTitle(this.album)
                .setArtworkUri(this.albumArtUri?.let { Uri.parse(it) })
                // You could add .setExtras(Bundle().apply { putLong("dateModified", dateModified) }) if needed by Media3
                .build()
        )
        .build()
}
