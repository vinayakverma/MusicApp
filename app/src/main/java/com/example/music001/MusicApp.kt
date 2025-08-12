@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
package com.example.music001

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform // Added import
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing // Added import
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
// import androidx.compose.foundation.lazy.LazyColumn // No longer directly used here for LibraryScreen
// import androidx.compose.foundation.lazy.items // items is used in LibraryScreen, no longer directly here
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder // Added import for Heart icon
import androidx.compose.material3.* // Keep for ModalBottomSheetLayout
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity // Added import
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType // Added import
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument // Added import
import coil.compose.AsyncImage
import coil.request.ImageRequest // Added import for Coil's ImageRequest
import coil.size.Size // Added import
import com.example.music001.ui.theme.Music001Theme
import kotlinx.coroutines.launch
import com.example.music001.AppBottomNavigationBar // Added import for the new BottomNavigationBar
// FloatingBottomBarHeight is now in LibraryScreen.kt

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    object Library : Screen("library", "Library", Icons.Filled.Home)
    object ForYou : Screen("foryou", "For You", Icons.Filled.Explore) // Icon changed to Explore
    object Browse : Screen("browse", "Browse", Icons.Filled.Search)
}

val items = listOf(
    Screen.Library,
    Screen.Browse,
    Screen.ForYou,
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CombinedPlayerAndBottomBar(
    modifier: Modifier = Modifier,
    currentPlayingMediaItem: MediaItem?,
    isPlaying: Boolean,
    onPlayPauseClicked: () -> Unit,
    onSkipNextClicked: () -> Unit,
    onSkipPreviousClicked: () -> Unit,
    onExpandPlayer: () -> Unit,
    currentScreenRoute: String,
    onScreenSelected: (Screen) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    navItems: List<Screen>
) {
    with(sharedTransitionScope) {
        Column(
            modifier = modifier
                .sharedElement(
                    sharedContentState = rememberSharedContentState(key = "player_card_transition"),
                    animatedVisibilityScope = animatedVisibilityScope
                )
                .fillMaxWidth()
                .shadow(elevation = 8.dp, shape = RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            PlayerControls(
                currentPlayingMediaItem = currentPlayingMediaItem,
                isPlaying = isPlaying,
                onPlayPauseClicked = onPlayPauseClicked,
                onSkipNextClicked = onSkipNextClicked,
                onSkipPreviousClicked = onSkipPreviousClicked,
                onExpandPlayer = onExpandPlayer,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )
            HorizontalDivider(
                Modifier,
                DividerDefaults.Thickness,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
            )
            AppBottomNavigationBar(
                currentScreenRoute = currentScreenRoute,
                onItemSelected = { route: String ->
                    val selectedScreen = navItems.find { it.route == route }
                    selectedScreen?.let { onScreenSelected(it) }
                },
                navItems = navItems,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MusicApp(
    modifier: Modifier = Modifier,
    navController: NavHostController,
    libraryViewModel: LibraryViewModel,
    currentPlayingMediaItem: MediaItem?,
    playbackPosition: Long,
    totalDuration: Long,
    isPlaying: Boolean,
    timedLyrics: List<TimedLyricLine>?,
    onPlayPauseClicked: () -> Unit,
    onSkipNextClicked: () -> Unit,
    onSkipPreviousClicked: () -> Unit,
    onSeekBarPositionChanged: (Long) -> Unit,
    onSongSelected: (List<MediaItem>, Int) -> Unit,
    currentRoute: String?,
    isShuffleEnabled: Boolean,
    repeatMode: Int,
    onShuffleClicked: () -> Unit,
    onRepeatClicked: () -> Unit
) {
    var bottomBarVisible by remember { mutableStateOf(true) }
    var showBottomSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var isBrowseSearchActive by remember { mutableStateOf(false) }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -1) {
                    if (bottomBarVisible) bottomBarVisible = false
                }
                if (available.y > 1) {
                    if (!bottomBarVisible) bottomBarVisible = true
                }
                return Offset.Zero
            }
        }
    }

    SharedTransitionLayout {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            modifier = modifier.nestedScroll(nestedScrollConnection),
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars) // Added this line
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    AnimatedVisibility(
                        visible = bottomBarVisible && !showBottomSheet,
                        enter = slideInVertically(animationSpec = tween(durationMillis = 500), initialOffsetY = { it }),
                        exit = slideOutVertically(animationSpec = tween(durationMillis = 500), targetOffsetY = { it })
                    ) {
                        CombinedPlayerAndBottomBar(
                            currentPlayingMediaItem = currentPlayingMediaItem,
                            isPlaying = isPlaying,
                            onPlayPauseClicked = onPlayPauseClicked,
                            onSkipNextClicked = onSkipNextClicked,
                            onSkipPreviousClicked = onSkipPreviousClicked,
                            onExpandPlayer = { showBottomSheet = true },
                            currentScreenRoute = currentRoute ?: Screen.Library.route,
                            onScreenSelected = { screen ->
                                if (screen.route == Screen.Browse.route && currentRoute == Screen.Browse.route) {
                                    isBrowseSearchActive = !isBrowseSearchActive
                                } else if (screen.route != Screen.Browse.route) { // Deactivate if navigating away from Browse
                                    isBrowseSearchActive = false
                                }
                                // When navigating to Browse from another screen, default isSearchActive to false (handled by remember initial value)
                                // or explicitly set isBrowseSearchActive = false if needed before navigation.
                                // The current logic means search stays active if you navigate Browse -> ForYou -> Browse,
                                // unless explicitly reset or handled by LaunchedEffect in BrowseScreen based on currentRoute.

                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            navItems = items,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this@AnimatedVisibility
                        )
                    }
                }
            }
        ) { innerPadding ->
            val layoutDirection = LocalLayoutDirection.current
            NavHost(
                navController = navController,
                startDestination = Screen.Library.route,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = innerPadding.calculateStartPadding(layoutDirection),
                        top = innerPadding.calculateTopPadding(),
                        end = innerPadding.calculateEndPadding(layoutDirection)
                        // Bottom padding is handled by individual screens or globally if NowPlayingScreen isn't edge-to-edge
                    )
            ) {
                composable(
                    Screen.Library.route,
                    enterTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeIn(animationSpec = tween(300))
                        } else if (targetIndex > initialIndex) {
                            slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300))
                        } else {
                            slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(300))
                        }
                    },
                    exitTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeOut(animationSpec = tween(300))
                        } else if (targetIndex > initialIndex) {
                            slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300))
                        } else {
                            slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300))
                        }
                    },
                    popEnterTransition = {
                        val initialRoute = initialState.destination.route // Screen being popped
                        val targetRoute = targetState.destination.route // This screen
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                         if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                             fadeIn(animationSpec = tween(300))
                        } else if (targetIndex < initialIndex) { // Popping to a screen with a lower index
                            slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(300))
                        } else { // Popping to a screen with a higher index (less common for typical back nav)
                            slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300))
                        }
                    },
                    popExitTransition = {
                        val initialRoute = initialState.destination.route // This screen
                        val targetRoute = targetState.destination.route // Screen being navigated to by pop
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeOut(animationSpec = tween(300))
                        } else if (targetIndex < initialIndex) { // Popping to a screen with a lower index
                            slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300))
                        } else { // Popping to a screen with a higher index
                            slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300))
                        }
                    }
                ) {
                    // LibraryScreen is now imported from com.example.music001.LibraryScreen
                    LibraryScreen(
                        libraryViewModel = libraryViewModel,
                        onSongSelected = onSongSelected,
                        bottomPaddingValues = innerPadding,
                        currentPlayingMediaItem = currentPlayingMediaItem
                    )
                }
                composable(
                    Screen.ForYou.route,
                    enterTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeIn(animationSpec = tween(300))
                        } else if (targetIndex > initialIndex) {
                            slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300))
                        } else {
                            slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(300))
                        }
                    },
                    exitTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeOut(animationSpec = tween(300))
                        } else if (targetIndex > initialIndex) {
                            slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300))
                        } else {
                            slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300))
                        }
                    },
                    popEnterTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                         if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                             fadeIn(animationSpec = tween(300))
                        } else if (targetIndex < initialIndex) {
                            slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(300))
                        } else {
                            slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300))
                        }
                    },
                    popExitTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeOut(animationSpec = tween(300))
                        } else if (targetIndex < initialIndex) {
                            slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300))
                        } else {
                            slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300))
                        }
                    }
                ) {
                    ForYouScreen( // MODIFIED HERE
                        bottomPaddingValues = innerPadding,
                        navController = navController,
                        libraryViewModel = libraryViewModel
                    )
                }
                composable(
                    Screen.Browse.route,
                    enterTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeIn(animationSpec = tween(300))
                        } else if (targetIndex > initialIndex) {
                            slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300))
                        } else {
                            slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(300))
                        }
                    },
                    exitTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeOut(animationSpec = tween(300))
                        } else if (targetIndex > initialIndex) {
                            slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300))
                        } else {
                            slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300))
                        }
                    },
                    popEnterTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                         if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                             fadeIn(animationSpec = tween(300))
                        } else if (targetIndex < initialIndex) {
                            slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(300))
                        } else {
                            slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300))
                        }
                    },
                    popExitTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val initialIndex = items.indexOfFirst { it.route == initialRoute }
                        val targetIndex = items.indexOfFirst { it.route == targetRoute }
                        if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
                            fadeOut(animationSpec = tween(300))
                        } else if (targetIndex < initialIndex) {
                            slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300))
                        } else {
                            slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300))
                        }
                    }
                ) {
                    // Call the BrowseScreen from BrowseScreen.kt
                    BrowseScreen(
                        bottomPaddingValues = innerPadding,
                        libraryViewModel = libraryViewModel,
                        onSongSelected = onSongSelected,
                        currentPlayingMediaItem = currentPlayingMediaItem,
                        isSearchActive = isBrowseSearchActive,
                        onSearchActiveChange = { isActive -> isBrowseSearchActive = isActive }
                    )
                }

                // NEW ROUTE FOR PLAYLIST DETAIL
                composable(
                    route = "playlist_detail/{playlistId}",
                    arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                    // Add transitions if desired
                ) { backStackEntry ->
                    val playlistId = backStackEntry.arguments?.getString("playlistId")
                    PlaylistDetailScreen(
                        playlistId = playlistId,
                        navController = navController,
                        libraryViewModel = libraryViewModel,
                        onSongSelected = { mediaItems, startIndex ->
                            // Use onSongSelected passed to MusicApp
                            onSongSelected(mediaItems, startIndex)
                        },
                    )
                }
            }

            AnimatedVisibility(
                visible = showBottomSheet,
                modifier = Modifier.fillMaxSize(),
                enter = fadeIn(animationSpec = tween(500)),
                exit = fadeOut(animationSpec = tween(500))
            ) {
                 val currentAnimatedVisibilityScope = this@AnimatedVisibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = { showBottomSheet = false })
                ) {
                    NowPlayingScreen(
                        currentPlayingMediaItem = currentPlayingMediaItem,
                        isPlaying = isPlaying,
                        playbackPosition = playbackPosition,
                        totalDuration = totalDuration,
                        isShuffleEnabled = isShuffleEnabled,
                        repeatMode = repeatMode,
                        timedLyrics = timedLyrics,
                        onPlayPauseClicked = onPlayPauseClicked,
                        onSkipNextClicked = onSkipNextClicked,
                        onSkipPreviousClicked = onSkipPreviousClicked,
                        onSeekBarPositionChanged = onSeekBarPositionChanged,
                        onShuffleClicked = onShuffleClicked,
                        onRepeatClicked = onRepeatClicked,
                        onClose = { showBottomSheet = false },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = currentAnimatedVisibilityScope,
                        libraryViewModel = libraryViewModel
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PlayerControls(
    modifier: Modifier = Modifier,
    currentPlayingMediaItem: MediaItem?,
    isPlaying: Boolean,
    onPlayPauseClicked: () -> Unit,
    onSkipNextClicked: () -> Unit,
    onSkipPreviousClicked: () -> Unit,
    onExpandPlayer: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    val scope = rememberCoroutineScope()
    val title = currentPlayingMediaItem?.mediaMetadata?.title?.toString() ?: "Not Playing"
    val albumArtUri = currentPlayingMediaItem?.mediaMetadata?.artworkUri

    val buttonHeight = 48.dp
    val skipButtonWidth = 36.dp
    val playPauseButtonWidth = 36.dp
    val iconSize = 60.dp
    val outerPillRadius = buttonHeight / 2
    val innerPillRadius = 4.dp

    var isPreviousPulsing by remember { mutableStateOf(false) }
    var isNextPulsing by remember { mutableStateOf(false) }

    val albumArtBoundsTransform = BoundsTransform { initialBounds, targetBounds ->
        tween(durationMillis = 600, easing = FastOutSlowInEasing)
    }

    with(sharedTransitionScope) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(80.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            Row(
                modifier = Modifier
                    .weight(3f)
                    .clickable(onClick = onExpandPlayer)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .sharedElement(
                        sharedContentState = rememberSharedContentState(key = "album_art_image"),
                        animatedVisibilityScope = animatedVisibilityScope,
                        boundsTransform = albumArtBoundsTransform
                    )
                ) {
                    if (albumArtUri == null) {
                        Icon(
                            Icons.Filled.MusicNote,
                            contentDescription = "Album Art Placeholder",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                )
            }
            Spacer(modifier = Modifier.weight(0.2f))

            val prevAnimatedTopEnd by animateDpAsState(targetValue = if (isPreviousPulsing) outerPillRadius else innerPillRadius, label = "prevTopEnd")
            val prevAnimatedBottomEnd by animateDpAsState(targetValue = if (isPreviousPulsing) outerPillRadius else innerPillRadius, label = "prevBottomEnd")
            IconButton(
                onClick = {
                    scope.launch {
                        isPreviousPulsing = true
                        kotlinx.coroutines.delay(150)
                        isPreviousPulsing = false
                    }
                    onSkipPreviousClicked()
                },
                modifier = Modifier
                    .padding(horizontal = 1.dp)
                    .size(width = skipButtonWidth, height = buttonHeight)
                    .background(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(
                            topStart = outerPillRadius, bottomStart = outerPillRadius,
                            topEnd = prevAnimatedTopEnd, bottomEnd = prevAnimatedBottomEnd
                        )
                    )
                    .clip(
                        RoundedCornerShape(
                            topStart = outerPillRadius, bottomStart = outerPillRadius,
                            topEnd = prevAnimatedTopEnd, bottomEnd = prevAnimatedBottomEnd
                        )
                    ),
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Skip Previous", modifier = Modifier.size(iconSize))
            }

            val playPauseAnimatedCornerRadius by animateDpAsState(targetValue = if (isPlaying) outerPillRadius else innerPillRadius, label = "playPauseCorner")
            IconButton(
                onClick = onPlayPauseClicked,
                modifier = Modifier
                    .size(width = playPauseButtonWidth, height = buttonHeight)
                    .background(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(playPauseAnimatedCornerRadius)
                    )
                    .clip(RoundedCornerShape(playPauseAnimatedCornerRadius)),
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(150, delayMillis = 150)) togetherWith
                                fadeOut(animationSpec = tween(150)) using
                                SizeTransform(clip = false)
                    }, label = "playPauseIcon"
                ) { targetState ->
                    Icon(
                        imageVector = if (targetState) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (targetState) "Pause" else "Play",
                        modifier = Modifier.size(iconSize)
                    )
                }
            }

            val nextAnimatedTopStart by animateDpAsState(targetValue = if (isNextPulsing) outerPillRadius else innerPillRadius, label = "nextTopStart")
            val nextAnimatedBottomStart by animateDpAsState(targetValue = if (isNextPulsing) outerPillRadius else innerPillRadius, label = "nextBottomStart")
            IconButton(
                onClick = {
                    scope.launch {
                        isNextPulsing = true
                        kotlinx.coroutines.delay(150)
                        isNextPulsing = false
                    }
                    onSkipNextClicked()
                },
                modifier = Modifier
                    .padding(horizontal = 1.dp)
                    .size(width = skipButtonWidth, height = buttonHeight)
                    .background(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(
                            topStart = nextAnimatedTopStart, bottomStart = nextAnimatedBottomStart,
                            topEnd = outerPillRadius, bottomEnd = outerPillRadius
                        )
                    )
                    .clip(
                        RoundedCornerShape(
                            topStart = nextAnimatedTopStart, bottomStart = nextAnimatedBottomStart,
                            topEnd = outerPillRadius, bottomEnd = outerPillRadius
                        )
                    ),
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Skip Next", modifier = Modifier.size(iconSize))
            }
        }
    }
}

// LibraryScreen composable is now removed from here and lives in LibraryScreen.kt

// SongListItem is now in BrowseScreen.kt, remove from here if no other direct uses in MusicApp.kt
// ForYouScreen remains as is, unless it also needs SongListItem directly.

// ForYouScreen is now in ForYouScreen.kt, remove from here
// @Composable
// fun ForYouScreen(bottomPaddingValues: PaddingValues) {
//     val layoutDirection = LocalLayoutDirection.current
//     LazyColumn(
//         modifier = Modifier.fillMaxSize(),
//         contentPadding = PaddingValues(
//             start = bottomPaddingValues.calculateStartPadding(layoutDirection) + 16.dp, // Added 16dp
//             top = bottomPaddingValues.calculateTopPadding() + 16.dp, // Added 16dp
//             end = bottomPaddingValues.calculateEndPadding(layoutDirection) + 16.dp, // Added 16dp
//             bottom = bottomPaddingValues.calculateBottomPadding() + FloatingBottomBarHeight + 16.dp // Adjusted for consistency
//         )
//     ) {
//         item {
//             Box(
//                 modifier = Modifier
//                     .fillParentMaxSize() // This might be too large if other content is expected
//                     .padding(16.dp), // Padding within the box itself
//                 contentAlignment = Alignment.Center
//             ) {
//                 Text("ForYou Screen - Add scrollable content here", style = MaterialTheme.typography.headlineMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
//             }
//         }
//     }
// }

// BrowseScreen composable is now removed from here and lives in BrowseScreen.kt

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
fun DefaultPreview() {
    Music001Theme {
        val context = LocalContext.current
        val navController = rememberNavController()
        // Correctly initialize LibraryViewModel for preview
        val application = context.applicationContext as android.app.Application
        val musicRepository = remember { MusicRepository(application) } // Assuming MusicRepository is accessible
        val libraryViewModel = remember { LibraryViewModel(application, musicRepository) }


        val sampleMediaItem = MediaItem.Builder()
            .setMediaId("preview_song_1")
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle("Awesome Preview Song")
                    .setArtist("The Previewers")
                    .setAlbumTitle("Greatest Hits Preview")
                    .setArtworkUri(null) // Example with no artwork
                    .build()
            )
            .build()


        val sampleTimedLyrics = listOf(
            TimedLyricLine(0, "First line of the preview song"),
            TimedLyricLine(5000, "After 5 seconds, this line appears"),
            TimedLyricLine(10000, "And then this one, at the 10-second mark"),
            TimedLyricLine(15000, "Lyrics scrolling, yeah!")
        )


        MusicApp(
            navController = navController,
            libraryViewModel = libraryViewModel, // Pass the initialized ViewModel
            currentPlayingMediaItem = sampleMediaItem,
            playbackPosition = 10000L,
            totalDuration = 180000L,
            isPlaying = true,
            timedLyrics = sampleTimedLyrics,
            onPlayPauseClicked = {},
            onSkipNextClicked = {},
            onSkipPreviousClicked = {},
            onSeekBarPositionChanged = {},
            onSongSelected = { _, _ -> },
            currentRoute = Screen.Library.route, // Example route
            isShuffleEnabled = false,
            repeatMode = 0, // Example repeat mode
            onShuffleClicked = {},
            onRepeatClicked = {}
        )
    }
}
