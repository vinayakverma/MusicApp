package com.example.music001

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import kotlinx.coroutines.launch

// Define this based on your bottom bar's actual height
// This was previously in MusicApp.kt
val FloatingBottomBarHeight = 144.dp // PlayerControls (56dp) + BottomNav (80dp) + Box padding (8dp)
private val alphabet = ('A'..'Z').toList()

@Composable
fun LibraryScreen(
    libraryViewModel: LibraryViewModel,
    onSongSelected: (List<MediaItem>, Int) -> Unit,
    bottomPaddingValues: PaddingValues, // This is the Scaffold's innerPadding
    currentPlayingMediaItem: MediaItem?
) {
    val songsFromViewModel by libraryViewModel.songs.collectAsState()

    // Sort songs by title for the A-Z scroller to work correctly
    val sortedSongs by remember(songsFromViewModel) {
        derivedStateOf {
            songsFromViewModel.sortedBy { it.title }
        }
    }

    val mediaItems by remember(sortedSongs) {
        derivedStateOf {
            sortedSongs.map { song ->
                MediaItem.Builder()
                    .setMediaId(song.id.toString())
                    .setUri(song.uri)
                    .setMediaMetadata(
                        androidx.media3.common.MediaMetadata.Builder()
                            .setTitle(song.title)
                            .setArtist(song.artist)
                            .setAlbumTitle(song.album)
                            .setArtworkUri(song.albumArtUri?.let { uriString -> Uri.parse(uriString) })
                            .build()
                    )
                    .build()
            }
        }
    }

    val layoutDirection = LocalLayoutDirection.current
    // Padding for the bottom of the LazyColumn so items can scroll above the floating bottom bar
    val listContentBottomPadding = bottomPaddingValues.calculateBottomPadding() + FloatingBottomBarHeight + 8.dp

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current

    var alphabetCharHeightPx by remember { mutableStateOf(0f) }
    var alphabetHeightPx by remember { mutableStateOf(0) }
    var actualScrollerWidthPx by remember { mutableStateOf(0) } // For measuring scroller width

    val scrollerEndPadding = 4.dp // Padding for the scroller from the absolute screen edge
    val additionalListEndPadding = 8.dp // Extra space between list content and scroller

    val actualScrollerWidthDp = with(LocalDensity.current) { actualScrollerWidthPx.toDp() }
    var activeLetterInScroller by remember { mutableStateOf<Char?>(null) }

    LaunchedEffect(listState.firstVisibleItemIndex, sortedSongs) {
        if (sortedSongs.isNotEmpty() && listState.firstVisibleItemIndex < sortedSongs.size) {
            val firstVisibleSong = sortedSongs[listState.firstVisibleItemIndex]
            activeLetterInScroller = firstVisibleSong.title.firstOrNull()?.uppercaseChar()
        } else if (sortedSongs.isEmpty()) {
            activeLetterInScroller = null
        }
    }


    if (sortedSongs.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = listContentBottomPadding), // Use specific padding for empty state
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = bottomPaddingValues.calculateStartPadding(layoutDirection) + 16.dp,
                    top = bottomPaddingValues.calculateTopPadding() + 16.dp,
                    end = bottomPaddingValues.calculateEndPadding(layoutDirection) + actualScrollerWidthDp + scrollerEndPadding + additionalListEndPadding, // Space for dynamic scroller
                    bottom = listContentBottomPadding // Allows items to scroll above bottom bar
                )
            ) {
                itemsIndexed(sortedSongs, key = { _, song -> song.id }) { index, song ->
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
                    if (index < sortedSongs.lastIndex) {
                        HorizontalDivider(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // A-Z Fast Scroller
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd) // Align the scroller block to the right
                    .fillMaxHeight()            // Scroller block takes full available height
                    .padding( // External padding for the scroller block, from screen edges (respecting safe areas)
                        top = bottomPaddingValues.calculateTopPadding() + 16.dp,
                        bottom = bottomPaddingValues.calculateBottomPadding() + 16.dp, // Unbothered by FloatingBottomBarHeight
                        end = bottomPaddingValues.calculateEndPadding(layoutDirection) + scrollerEndPadding
                    )
                    .background(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(percent = 50) // Dynamic pill shape
                    )
                    .onSizeChanged {
                        alphabetHeightPx = it.height
                        actualScrollerWidthPx = it.width // Update measured width
                        if (alphabet.isNotEmpty()) {
                            alphabetCharHeightPx = it.height.toFloat() / alphabet.size
                        }
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, _ ->
                            change.consume()
                            val y = change.position.y.coerceIn(0f, alphabetHeightPx.toFloat() -1)
                            val charIndex = (y / alphabetCharHeightPx).toInt().coerceIn(0, alphabet.size - 1)
                            val targetChar = alphabet[charIndex]
                            activeLetterInScroller = targetChar // Highlight during drag

                            val itemIndex = sortedSongs.indexOfFirst { song ->
                                song.title.firstOrNull()?.uppercaseChar() == targetChar
                            }

                            if (itemIndex != -1) {
                                scope.launch {
                                    listState.scrollToItem(itemIndex)
                                }
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                verticalArrangement = Arrangement.SpaceEvenly, // Distribute letters evenly
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                alphabet.forEach { char ->
                    val isActive = activeLetterInScroller == char
                    Text(
                        text = char.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .padding(horizontal = 4.dp) // Small padding for text inside scroller
                            .clickable {
                                activeLetterInScroller = char // Highlight on tap
                                val itemIndex = sortedSongs.indexOfFirst { song ->
                                    song.title
                                        .firstOrNull()
                                        ?.uppercaseChar() == char
                                }
                                if (itemIndex != -1) {
                                    scope.launch {
                                        listState.scrollToItem(itemIndex)
                                    }
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                    )
                }
            }
        }
    }
}
