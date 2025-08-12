package com.example.music001

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed // Added import
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue // Required for TextField
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size

// Assuming FloatingBottomBarHeight is defined elsewhere, e.g., in MainActivity or a dimensions file.
// val FloatingBottomBarHeight = 80.dp // Example value, adjust as needed <- REMOVED

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    bottomPaddingValues: PaddingValues,
    libraryViewModel: LibraryViewModel,
    onSongSelected: (List<MediaItem>, Int) -> Unit,
    currentPlayingMediaItem: MediaItem?,
    isSearchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val layoutDirection = LocalLayoutDirection.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Ensure FloatingBottomBarHeight is accessible here, assuming it's defined globally or passed in
    // If it's not, this line will cause an error.
    val listBottomPadding = bottomPaddingValues.calculateBottomPadding() + /* FloatingBottomBarHeight + */ 8.dp // Temporarily commented out to see if it's the only usage

    val recentlyPlayedSongs by libraryViewModel.recentlyPlayedSongs.collectAsState()
    val searchHistory by libraryViewModel.searchHistory.collectAsState()

    LaunchedEffect(isSearchActive, keyboardController) {
        if (isSearchActive) {
            focusRequester.requestFocus()
            keyboardController?.show()
        } else {
            // Optional: Clear focus and hide keyboard when search becomes inactive
            // focusManager.clearFocus() // You would need LocalFocusManager.current
            keyboardController?.hide()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = bottomPaddingValues.calculateStartPadding(layoutDirection) + 16.dp,
                top = bottomPaddingValues.calculateTopPadding(),
                end = bottomPaddingValues.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = 0.dp
            ),
        horizontalAlignment = Alignment.Start
    ) {
        TextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
                if (it.isNotEmpty() && !isSearchActive) {
                    onSearchActiveChange(true)
                }
                // Add to search history when query is submitted (e.g., by keyboard action or delay)
                // For simplicity, adding when it's not empty and search is active.
                // More robust would be on a specific search action.
                if (it.isNotEmpty() && isSearchActive) {
                    // Debounce or add on specific action (e.g. keyboard done)
                }
            },
            placeholder = { Text("Search Music") },
            leadingIcon = null, // Removed leading icon
            trailingIcon = { // Updated trailing icon logic
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear search query")
                    }
                } else {
                    Icon(Icons.Filled.Search, contentDescription = "Search Icon")
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(percent = 50),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        onSearchActiveChange(true)
                    }
                }
        )

        if (isSearchActive) {
            if (searchQuery.isEmpty()) {
                // Search is active, but query is empty: Show search history
                if (searchHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = listBottomPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No search history yet.")
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ){
                            Text("Search History", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { libraryViewModel.clearSearchHistory() }) {
                                Text("Clear")
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = listBottomPadding)
                        ) {
                            items(searchHistory.size, key = { index -> searchHistory[index] }) { index -> // Consider itemsIndexed if a divider is needed here too
                                val historyItem = searchHistory[index]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { // Allow clicking history item to search
                                            searchQuery = historyItem
                                            // Optionally, immediately trigger search or just populate field
                                        }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.History,
                                        contentDescription = "Search history item",
                                        modifier = Modifier.padding(end = 16.dp)
                                    )
                                    Text(historyItem, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
            } else {
                // Search is active, and query is not empty: Show filtered song list
                // Add to search history when user effectively searches (e.g. after a small delay)
                LaunchedEffect(searchQuery) {
                    if(searchQuery.length > 2) { // Add to history if query is somewhat substantial
                        kotlinx.coroutines.delay(500) // Debounce
                        libraryViewModel.addSearchQueryToHistory(searchQuery)
                    }
                }

                val songs by libraryViewModel.songs.collectAsState()
                val mediaItems = remember(songs) {
                    songs.map { song ->
                        MediaItem.Builder()
                            .setMediaId(song.id.toString())
                            .setUri(song.uri)
                            .setMediaMetadata(
                                androidx.media3.common.MediaMetadata.Builder()
                                    .setTitle(song.title)
                                    .setArtist(song.artist)
                                    .setAlbumTitle(song.album)
                                    .setArtworkUri(song.albumArtUri?.let { Uri.parse(it) })
                                    .build()
                            )
                            .build()
                    }
                }
                val filteredSongs = remember(songs, searchQuery) {
                    songs.filter {
                        it.title.contains(searchQuery, ignoreCase = true) ||
                        it.artist.contains(searchQuery, ignoreCase = true) ||
                        it.album.contains(searchQuery, ignoreCase = true)
                    }
                }

                if (filteredSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = listBottomPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No results found for \"${searchQuery}\".")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = listBottomPadding)
                    ) {
                        itemsIndexed(filteredSongs, key = { _, song -> song.id }) { index, song ->
                            val isCurrentlyPlaying = song.id.toString() == currentPlayingMediaItem?.mediaId
                            SongListItem(
                                song = song,
                                onClick = {
                                    val originalIndex = mediaItems.indexOfFirst { it.mediaId == song.id.toString() }
                                    if (originalIndex != -1) {
                                        onSongSelected(mediaItems, originalIndex)
                                    }
                                 },
                                isCurrentlyPlaying = isCurrentlyPlaying
                            )
                            if (index < filteredSongs.lastIndex) {
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        } else {
            // Not isSearchActive: Show "Recently Played"
            if (recentlyPlayedSongs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = listBottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No recently played songs yet.")
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ){
                        Text("Recently Played", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { libraryViewModel.clearRecentlyPlayed() }) {
                            Text("Clear")
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = listBottomPadding)
                    ) {
                        itemsIndexed(recentlyPlayedSongs, key = { _, song -> song.id }) { index, song ->
                            val isCurrentlyPlaying = song.id.toString() == currentPlayingMediaItem?.mediaId
                            // Need to reconstruct mediaItems for recently played list if it's different
                            // For simplicity, creating a single item list for onSongSelected
                            val recentlyPlayedMediaItem = MediaItem.Builder()
                                .setMediaId(song.id.toString())
                                .setUri(song.uri)
                                .setMediaMetadata(
                                    androidx.media3.common.MediaMetadata.Builder()
                                        .setTitle(song.title)
                                        .setArtist(song.artist)
                                        .setAlbumTitle(song.album)
                                        .setArtworkUri(song.albumArtUri?.let { Uri.parse(it) })
                                        .build()
                                )
                                .build()

                            SongListItem(
                                song = song,
                                onClick = { onSongSelected(listOf(recentlyPlayedMediaItem), 0) },
                                isCurrentlyPlaying = isCurrentlyPlaying
                            )
                            if (index < recentlyPlayedSongs.lastIndex) {
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SongListItem( // Copied from MusicApp.kt, ensure all dependencies are met or adjust
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrentlyPlaying: Boolean
) {
    val textColor = if (isCurrentlyPlaying) {
        MaterialTheme.colorScheme.primary
    } else {
        LocalContentColor.current
    }
    val imageSizePx = with(LocalDensity.current) { 48.dp.roundToPx() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 0.dp, vertical = 8.dp), // Adjusted padding to be symmetrical if divider is outside
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (song.albumArtUri == null) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = "Placeholder album art",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(song.albumArtUri)
                        .size(Size(imageSizePx, imageSizePx))
                        .build(),
                    contentDescription = "Album art for ${song.title}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = textColor
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = textColor
            )
        }
        if (isCurrentlyPlaying) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = "Currently playing indicator",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        // Removed the three-dot menu for simplicity in this context
    }
}
