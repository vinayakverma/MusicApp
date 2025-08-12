package com.example.music001

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.example.music001.R // Assuming R is in this package
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: String?, // playlistId can be null if not passed, handle appropriately
    navController: NavHostController,
    libraryViewModel: LibraryViewModel,
    onSongSelected: (List<MediaItem>, Int) -> Unit,
) {
    // Get the dynamic song list and title from the ViewModel
    // Ensure playlistId is not null before using it, or provide a default
    val safePlaylistId = playlistId ?: "unknown_playlist" // Or handle error/navigation back

    val songsToDisplay by libraryViewModel.getSongsForPlaylist(safePlaylistId).collectAsState()
    val playlistTitle = libraryViewModel.getPlaylistTitle(safePlaylistId)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(playlistTitle) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    ) { innerPadding ->
        if (songsToDisplay.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),

                contentAlignment = Alignment.Center
            ) {
                if (safePlaylistId == "unknown_playlist" && playlistId == null) {
                    Text("Playlist ID not provided.")
                } else {
                    Text("No songs in this playlist yet.")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    ,
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                itemsIndexed(songsToDisplay, key = { _, song -> song.id }) { index, song ->
                    SongListItem( // Using the local SongListItem for now
                        song = song,
                        onClick = {
                            val mediaItems = songsToDisplay.map { it.toMediaItem() } // Make sure Song.toMediaItem() exists
                            onSongSelected(mediaItems, index)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

// Simple SongListItem, adjust as per your project's needs and existing components
@Composable
fun SongListItem(song: Song, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.albumArtUri ?: R.drawable.ic_album_placeholder,
            contentDescription = "Album art for ${song.title}",
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp)),
            contentScale = ContentScale.Crop,
            error = painterResource(id = R.drawable.ic_album_placeholder) // Ensure this placeholder exists
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(song.artist, style = MaterialTheme.typography.bodyMedium, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// Assuming Song.toMediaItem() extension function (add to Song.kt or a utility file)
// Make sure this is uncommented and correctly defined in your project
/*
fun Song.toMediaItem(): MediaItem {
    return MediaItem.Builder()
        .setMediaId(this.id.toString()) // Or this.path if that's your unique ID for Media3
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(this.title)
                .setArtist(this.artist)
                .setAlbumTitle(this.album)
                .setArtworkUri(this.albumArtUri?.let { Uri.parse(it) })
                .build()
        )
        .setUri(this.path) // Crucial: This should be the URI Media3 can play
        .build()
}
*/
