package com.example.music001

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.music001.ui.theme.Music001Theme


class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                Log.d("MainActivity", "POST_NOTIFICATIONS permission granted.")
            } else {
                Log.w("MainActivity", "POST_NOTIFICATIONS permission denied.")
            }
        }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    Log.d("MainActivity", "POST_NOTIFICATIONS permission already granted.")
                }
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) -> {
                    Log.d("MainActivity", "Showing rationale for POST_NOTIFICATIONS.")
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                else -> {
                    Log.d("MainActivity", "Requesting POST_NOTIFICATIONS permission directly.")
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    private val requestAudioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                Log.d("MainActivity", "READ_MEDIA_AUDIO permission granted.")
                setContentRelatedToMedia()
            } else {
                Log.w("MainActivity", "READ_MEDIA_AUDIO permission denied.")
                setContentRelatedToMedia() // Still set content, UI should handle missing songs
            }
        }

    private fun checkAndRequestAudioPermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        when {
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED -> {
                Log.d("MainActivity", "$permission permission already granted.")
                setContentRelatedToMedia()
            }
            shouldShowRequestPermissionRationale(permission) -> {
                Log.d("MainActivity", "Showing rationale for $permission.")
                requestAudioPermissionLauncher.launch(permission)
            }
            else -> {
                Log.d("MainActivity", "Requesting $permission permission directly.")
                requestAudioPermissionLauncher.launch(permission)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        askNotificationPermission()
        checkAndRequestAudioPermission()
    }

    private fun setContentRelatedToMedia() {
        setContent {
            Music001Theme {
                val context = LocalContext.current
                val application = context.applicationContext as Application
                val musicRepository = remember { MusicRepository.getInstance(application) }
                val libraryViewModel: LibraryViewModel = viewModel(
                    factory = LibraryViewModelFactory(application, musicRepository)
                )

                val currentPlayingMediaItem by libraryViewModel.currentPlayingMediaItem.collectAsStateWithLifecycle()
                val isPlaying by libraryViewModel.isPlaying.collectAsStateWithLifecycle()
                val playbackPositionMs by libraryViewModel.playbackPositionMs.collectAsStateWithLifecycle()
                val totalDurationMs by libraryViewModel.totalDurationMs.collectAsStateWithLifecycle()
                val isShuffleEnabled by libraryViewModel.isShuffleEnabled.collectAsStateWithLifecycle()
                val repeatMode by libraryViewModel.repeatMode.collectAsStateWithLifecycle()
                val currentLyrics by libraryViewModel.currentLyrics.collectAsStateWithLifecycle() // Added this line

                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                MusicApp(
                    modifier = Modifier.fillMaxSize(),
                    navController = navController,
                    libraryViewModel = libraryViewModel,
                    currentPlayingMediaItem = currentPlayingMediaItem,
                    isPlaying = isPlaying,
                    playbackPosition = playbackPositionMs,
                    totalDuration = totalDurationMs,
                    timedLyrics = currentLyrics, // MODIFIED: Changed from lyrics = currentLyrics
                    isShuffleEnabled = isShuffleEnabled,
                    repeatMode = repeatMode,
                    onPlayPauseClicked = { libraryViewModel.onPlayPauseClicked() },
                    onSkipNextClicked = { libraryViewModel.onSkipNextClicked() },
                    onSkipPreviousClicked = { libraryViewModel.onSkipPreviousClicked() },
                    onSeekBarPositionChanged = { newPosition ->
                        libraryViewModel.onSeekBarPositionChanged(newPosition)
                    },
                    onSongSelected = { playlistSongs, songIndex ->
                        val mediaItems = playlistSongs
                        if (mediaItems.isNotEmpty() && songIndex >= 0 && songIndex < mediaItems.size) {
                            libraryViewModel.playMediaItems(mediaItems, songIndex)
                            Log.d("MainActivity", "Playing from MediaItems list. Index: $songIndex, Item: ${mediaItems[songIndex].mediaMetadata?.title}")
                        } else {
                            Log.w("MainActivity", "onSongSelected: Invalid selection or empty playlist. Index: $songIndex, Playlist size: ${mediaItems.size}")
                        }
                    },
                    onShuffleClicked = { libraryViewModel.onShuffleClicked() },
                    onRepeatClicked = { libraryViewModel.onRepeatClicked() },
                    currentRoute = currentRoute
                )
            }
        }
    }
}
