package com.example.music001.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite // Added import
import androidx.compose.material.icons.filled.FavoriteBorder // Added import
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import coil.compose.AsyncImage
import com.example.music001.R
import com.example.music001.LibraryViewModel // Added import

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ExpandingPlayerView(
    currentMediaItem: MediaItem?,
    isPlaying: Boolean,
    onPlayPauseClicked: () -> Unit,
    onSkipNextClicked: () -> Unit,
    onSkipPreviousClicked: () -> Unit,
    libraryViewModel: LibraryViewModel, // Added libraryViewModel parameter
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope
) {
    var isExpanded by remember { mutableStateOf(false) }

    val songTitle = currentMediaItem?.mediaMetadata?.title?.toString() ?: "Unknown Title"
    val artistName = currentMediaItem?.mediaMetadata?.artist?.toString() ?: "Unknown Artist"
    val albumArtUri = currentMediaItem?.mediaMetadata?.artworkUri

    // Collect liked state
    val likedIds by libraryViewModel.likedSongIds.collectAsState()
    val currentSongIdString = currentMediaItem?.mediaId
    val currentSongIdLong = remember(currentSongIdString) { currentSongIdString?.toLongOrNull() }
    val isLiked = currentSongIdLong != null && likedIds.contains(currentSongIdLong)

    with(sharedTransitionScope) {
        Column(
            modifier = modifier.fillMaxWidth()
        ) {
            AnimatedVisibility(
                visible = !isExpanded,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .sharedBounds(
                            rememberSharedContentState(key = "player-bounds"),
                            animatedVisibilityScope = this@AnimatedVisibility,
                        )
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                            RoundedCornerShape(8.dp)
                        )
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { isExpanded = true }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = albumArtUri ?: R.drawable.ic_album_placeholder,
                        contentDescription = "Album Art (collapsed)",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .sharedElement(
                                rememberSharedContentState(key = "album-art"),
                                animatedVisibilityScope = this@AnimatedVisibility,
                            ),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = R.drawable.ic_album_placeholder)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(songTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(artistName, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    IconButton(onClick = {
                        onPlayPauseClicked()
                    }) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play"
                        )
                    }
                    IconButton(onClick = onSkipNextClicked) {
                        Icon(imageVector = Icons.Filled.SkipNext, contentDescription = "Skip Next")
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                modifier = Modifier.fillMaxSize(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .sharedBounds(
                            rememberSharedContentState(key = "player-bounds"),
                            animatedVisibilityScope = this@AnimatedVisibility,
                        )
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { isExpanded = false } 
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp, start = 24.dp, end = 24.dp, bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = albumArtUri ?: R.drawable.ic_album_placeholder,
                            contentDescription = "Album Art (expanded)",
                            modifier = Modifier
                                .fillMaxWidth(0.7f) 
                                .aspectRatio(1f) 
                                .clip(RoundedCornerShape(16.dp)) 
                                .sharedElement(
                                    rememberSharedContentState(key = "album-art"),
                                    animatedVisibilityScope = this@AnimatedVisibility,
                                ),
                            contentScale = ContentScale.Crop,
                            error = painterResource(id = R.drawable.ic_album_placeholder)
                        )
                        Spacer(Modifier.height(24.dp))
                        Text(
                            songTitle,
                            style = MaterialTheme.typography.headlineMedium, 
                            fontWeight = FontWeight.Bold,
                            maxLines = 2
                        )
                        Text(
                            artistName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(24.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround, // Changed for better spacing
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onSkipPreviousClicked, modifier = Modifier.size(56.dp)) {
                                Icon(Icons.Default.SkipPrevious, "Previous", modifier = Modifier.fillMaxSize(0.7f))
                            }
                            IconButton(
                                onClick = onPlayPauseClicked,
                                modifier = Modifier
                                    .size(72.dp) 
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.fillMaxSize(0.6f)
                                )
                            }
                            IconButton(onClick = onSkipNextClicked, modifier = Modifier.size(56.dp)) {
                                Icon(Icons.Default.SkipNext, "Next", modifier = Modifier.fillMaxSize(0.7f))
                            }
                            // Like Button
                            IconButton(
                                onClick = {
                                    currentSongIdLong?.let {
                                        libraryViewModel.toggleSongLikedStatus(it)
                                    }
                                },
                                modifier = Modifier.size(56.dp),
                                enabled = currentSongIdLong != null
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = if (isLiked) "Unlike" else "Like",
                                    tint = if (isLiked) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                    modifier = Modifier.fillMaxSize(0.7f)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Lyrics Tab Content Here", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(16.dp))
                            Text("Up Next Tab Content Here", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
    }
}