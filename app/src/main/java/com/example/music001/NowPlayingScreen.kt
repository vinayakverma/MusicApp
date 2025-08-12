package com.example.music001

import android.annotation.SuppressLint
import android.app.Application // Added import
import androidx.media3.common.MediaItem
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip // ENSURED IMPORT
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaMetadata
import coil.compose.AsyncImage
import com.example.music001.ui.theme.Music001Theme
import java.util.concurrent.TimeUnit
import com.example.music001.TimedLyricLine
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack


@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingScreen(
    currentPlayingMediaItem: MediaItem?,
    isPlaying: Boolean,
    playbackPosition: Long,
    totalDuration: Long,
    isShuffleEnabled: Boolean,
    repeatMode: Int, // 0: Off, 1: Repeat One, 2: Repeat All
    timedLyrics: List<TimedLyricLine>?,
    onPlayPauseClicked: () -> Unit,
    onSkipNextClicked: () -> Unit,
    onSkipPreviousClicked: () -> Unit,
    onSeekBarPositionChanged: (Long) -> Unit,
    onShuffleClicked: () -> Unit,
    onRepeatClicked: () -> Unit,
    onClose: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    libraryViewModel: LibraryViewModel, // Added LibraryViewModel
    modifier: Modifier = Modifier
) {
    val title = currentPlayingMediaItem?.mediaMetadata?.title?.toString() ?: "Unknown Title"
    val artist = currentPlayingMediaItem?.mediaMetadata?.artist?.toString() ?: "Unknown Artist"
    val albumArtUri = currentPlayingMediaItem?.mediaMetadata?.artworkUri

    var showLyricsPage by remember { mutableStateOf(false) }

    // Observe liked songs from ViewModel
    val likedSongIds by libraryViewModel.likedSongIds.collectAsState()
    val currentSongId = currentPlayingMediaItem?.mediaId?.toLongOrNull()
    val isLiked = currentSongId != null && likedSongIds.contains(currentSongId)

    // Removed local isDisliked state as it's not directly stored or used beyond this screen for now

    @SuppressLint("DefaultLocale")
    fun formatDuration(millis: Long): String {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
        return String.format("%02d:%02d", minutes, seconds)
    }

    val buttonHeight = 80.dp
    val buttonWidth = 80.dp
    val iconSize = 40.dp
    val pillRadius = buttonHeight / 2
    val squareCornerRadius = 8.dp

    val albumArtBoundsTransform = BoundsTransform { initialBounds, targetBounds ->
        tween(durationMillis = 600, easing = FastOutSlowInEasing)
    }

    with(sharedTransitionScope) {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = !showLyricsPage,
                    enter = fadeIn(animationSpec = tween(300, delayMillis = 150)),
                    exit = fadeOut(animationSpec = tween(150))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        var horizontalDragOffset by remember { mutableFloatStateOf(0f) }
                        val dragThresholdPx = with(LocalDensity.current) { 75.dp.toPx() }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Transparent)
                                .sharedElement(
                                    sharedContentState = rememberSharedContentState(key = "album_art_image"),
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    boundsTransform = albumArtBoundsTransform
                                )
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { horizontalDragOffset = 0f },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            horizontalDragOffset += dragAmount
                                        },
                                        onDragEnd = {
                                            when {
                                                horizontalDragOffset > dragThresholdPx -> onSkipPreviousClicked()
                                                horizontalDragOffset < -dragThresholdPx -> onSkipNextClicked()
                                            }
                                            horizontalDragOffset = 0f
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (albumArtUri == null) {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = "Album Art Placeholder",
                                    modifier = Modifier.size(100.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                AsyncImage(
                                    model = albumArtUri,
                                    contentDescription = "Album Art",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp)
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Slider(
                                    value = if (totalDuration > 0) playbackPosition.toFloat() else 0f,
                                    onValueChange = { onSeekBarPositionChanged(it.toLong()) },
                                    valueRange = 0f..(if (totalDuration > 0) totalDuration.toFloat() else 1f),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(formatDuration(playbackPosition), style = MaterialTheme.typography.labelSmall)
                                    Text(formatDuration(totalDuration), style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Like, Dislike, and (conditional) Lyrics buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Pill-shaped background for Like/Dislike
                                Row(
                                    modifier = Modifier.height(36.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), // Semi-transparent
                                            shape = CircleShape // Pill shape for the Row

                                        )
                                        .padding(horizontal = 4.dp, vertical = 4.dp), // Internal padding for the pill
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = {
                                        currentSongId?.let {
                                            libraryViewModel.toggleSongLikedStatus(it)
                                        }
                                    }) {
                                        Icon(
                                            imageVector = Icons.Filled.ThumbUp,
                                            contentDescription = "Like",
                                            tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    VerticalDivider(
                                        thickness = 1.dp,
                                        color = MaterialTheme.colorScheme.surfaceVariant)

                                    // Placeholder for Dislike if needed in future, currently not connected to ViewModel
                                    IconButton(onClick = {
                                        // TODO: Implement dislike functionality if needed
                                    }) {
                                        Icon(
                                            imageVector = Icons.Filled.ThumbDown,
                                            contentDescription = "Dislike",
                                            // tint = if (isDisliked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant // isDisliked removed for now
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(5.dp)) // Spacing after the pill, before lyrics button

                                if (timedLyrics != null && timedLyrics.isNotEmpty()) {
                                    Button(
                                        onClick = { showLyricsPage = true },
                                        shape = CircleShape,
                                        modifier = Modifier.height(36.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    ) {
                                        Text("lyrics")
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onShuffleClicked, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        imageVector = Icons.Filled.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (isShuffleEnabled) MaterialTheme.colorScheme.primary else LocalContentColor.current.copy(alpha = 0.6f),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                val prevShape = RoundedCornerShape(
                                    topStart = pillRadius, bottomStart = pillRadius,
                                    topEnd = squareCornerRadius, bottomEnd = squareCornerRadius
                                )
                                IconButton(
                                    onClick = onSkipPreviousClicked,
                                    modifier = Modifier
                                        .size(width = buttonWidth, height = buttonHeight)
                                        .background(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = prevShape
                                        )
                                        .clip(prevShape),
                                    colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
                                ) {
                                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Skip Previous", modifier = Modifier.size(iconSize))
                                }

                                val playPauseShape = RoundedCornerShape(squareCornerRadius)
                                IconButton(
                                    onClick = onPlayPauseClicked,
                                    modifier = Modifier
                                        .padding(horizontal = 2.dp)
                                        .size(width = buttonWidth, height = buttonHeight)
                                        .background(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = playPauseShape
                                        )
                                        .clip(playPauseShape),
                                    colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
                                ) {
                                    AnimatedContent(
                                        targetState = isPlaying,
                                        transitionSpec = {
                                            fadeIn(animationSpec = tween(150, delayMillis = 150)) togetherWith
                                                    fadeOut(animationSpec = tween(150)) using
                                                    SizeTransform(clip = false)
                                        }, label = "playPauseIconNowPlaying"
                                    ) { targetState ->
                                        Icon(
                                            imageVector = if (targetState) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (targetState) "Pause" else "Play",
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                }

                                val nextShape = RoundedCornerShape(
                                    topStart = squareCornerRadius, bottomStart = squareCornerRadius,
                                    topEnd = pillRadius, bottomEnd = pillRadius
                                )
                                IconButton(
                                    onClick = onSkipNextClicked,
                                    modifier = Modifier
                                        .size(width = buttonWidth, height = buttonHeight)
                                        .background(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = nextShape
                                        )
                                        .clip(nextShape),
                                    colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
                                ) {
                                    Icon(Icons.Filled.SkipNext, contentDescription = "Skip Next", modifier = Modifier.size(iconSize))
                                }

                                IconButton(onClick = onRepeatClicked, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        imageVector = if (repeatMode == 1) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                        contentDescription = "Repeat",
                                        tint = if (repeatMode != 0) MaterialTheme.colorScheme.primary else LocalContentColor.current.copy(alpha = 0.6f),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showLyricsPage,
                    enter = slideInHorizontally(initialOffsetX = { fullWidth -> fullWidth }, animationSpec = tween(300)),
                    exit = slideOutHorizontally(targetOffsetX = { fullWidth -> fullWidth }, animationSpec = tween(300))
                ) {
                    LyricsPageInternal(
                        title = title,
                        artist = artist,
                        timedLyrics = timedLyrics,
                        playbackPosition = playbackPosition,
                        isPlaying = isPlaying,
                        onPlayPauseClicked = onPlayPauseClicked,
                        onSkipNextClicked = onSkipNextClicked,
                        onSkipPreviousClicked = onSkipPreviousClicked,
                        onSeekBarPositionChanged = onSeekBarPositionChanged,
                        onCloseLyrics = { showLyricsPage = false }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                if (showLyricsPage) {
                                    showLyricsPage = false
                                } else {
                                    onClose()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (showLyricsPage) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (showLyricsPage) "Back" else "Close"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LyricsPageInternal(
    title: String,
    artist: String,
    timedLyrics: List<TimedLyricLine>?,
    playbackPosition: Long,
    isPlaying: Boolean,
    onPlayPauseClicked: () -> Unit,
    onSkipNextClicked: () -> Unit,
    onSkipPreviousClicked: () -> Unit,
    onSeekBarPositionChanged: (Long) -> Unit,
    onCloseLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(top = 72.dp) // Adjusted top padding to accommodate potential system bars if any
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(text = artist, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 16.dp))

        Box(modifier = Modifier.weight(1f)) { // Lyrics view takes available space
            LyricsView(
                timedLyrics = timedLyrics,
                currentPositionMs = playbackPosition,
                onLyricClicked = { timeMs -> onSeekBarPositionChanged(timeMs) }
            )
        }

        // Playback controls for Lyrics Page
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp), // Padding around controls
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onSkipPreviousClicked, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Skip Previous", modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = onPlayPauseClicked, modifier = Modifier.size(72.dp)) { // Larger central button
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.PauseCircleFilled else Icons.Filled.PlayCircleFilled,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(64.dp) // Larger icon for central button
                )
            }
            IconButton(onClick = onSkipNextClicked, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Skip Next", modifier = Modifier.size(36.dp))
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
fun NowPlayingScreenPreview_Paused_NoArt() {
    val mediaMetadata = MediaMetadata.Builder()
        .setTitle("Another Great Song")
        .setArtist("Cool Artist")
        .build()
    val mediaItem = MediaItem.Builder()
        .setMediaId("previewId1")
        .setMediaMetadata(mediaMetadata)
        .build()
    
    // Create a dummy LibraryViewModel for preview
    val application = LocalContext.current.applicationContext as Application
    val dummyRepo = MusicRepository(application) // This might need a context, be careful
    val dummyLibraryViewModel = LibraryViewModel(application, dummyRepo)


    Music001Theme {
        SharedTransitionLayout {
            AnimatedVisibility(visible = true, label = "previewAVS_NoArt") {
                NowPlayingScreen(
                    currentPlayingMediaItem = mediaItem,
                    isPlaying = false,
                    playbackPosition = 30000L,
                    totalDuration = 240000L,
                    isShuffleEnabled = false,
                    repeatMode = 0,
                    timedLyrics = listOf(
                        TimedLyricLine(0, "First line of lyrics"),
                        TimedLyricLine(5000, "Second line, 5 seconds in"),
                        TimedLyricLine(10000, "Another line at 10 seconds"),
                        TimedLyricLine(15000, "This is a much longer line to see how wrapping behaves and if it looks okay."),
                        TimedLyricLine(20000, "End of sample lyrics")
                    ),
                    onPlayPauseClicked = {},
                    onSkipNextClicked = {},
                    onSkipPreviousClicked = {},
                    onSeekBarPositionChanged = {},
                    onShuffleClicked = {},
                    onRepeatClicked = {},
                    onClose = {},
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedVisibility,
                    libraryViewModel = dummyLibraryViewModel // Pass dummy ViewModel
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
fun NowPlayingScreenPreview_Custom() {
    val mediaMetadata = MediaMetadata.Builder()
        .setTitle("My Awesome Song Title That Is Definitely Going To Be Too Long")
        .setArtist("The Best Artist Ever In The Whole Wide World Maybe")
        .build()
    val mediaItem = MediaItem.Builder()
        .setMediaId("previewId2")
        .setMediaMetadata(mediaMetadata)
        .build()

    // Create a dummy LibraryViewModel for preview
    val application = LocalContext.current.applicationContext as Application
    val dummyRepo = MusicRepository(application)
    val dummyLibraryViewModel = LibraryViewModel(application, dummyRepo)

    Music001Theme {
        SharedTransitionLayout {
            AnimatedVisibility(visible = true, label = "previewAVS_Custom") {
                NowPlayingScreen(
                    currentPlayingMediaItem = mediaItem,
                    isPlaying = true,
                    playbackPosition = 60000L,
                    totalDuration = 180000L,
                    isShuffleEnabled = true,
                    repeatMode = 1,
                    timedLyrics = null, // No lyrics for this preview
                    onPlayPauseClicked = {},
                    onSkipNextClicked = {},
                    onSkipPreviousClicked = {},
                    onSeekBarPositionChanged = {},
                    onShuffleClicked = {},
                    onRepeatClicked = {},
                    onClose = {},
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedVisibility,
                    libraryViewModel = dummyLibraryViewModel // Pass dummy ViewModel
                )
            }
        }
    }
}
