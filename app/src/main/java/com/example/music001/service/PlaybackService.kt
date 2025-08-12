package com.example.music001.service

import android.util.Log // Added for logging
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException // Added for Player.Listener
import androidx.media3.common.Player // Added for Player.Listener
import androidx.media3.common.Timeline // Added for Player.Listener
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

class PlaybackService : MediaLibraryService() {

    private lateinit var player: ExoPlayer
    private var mediaLibrarySession: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        initializePlayerAndSession()
        Log.d("PlaybackService", "PlaybackService onCreate")
    }

    private fun initializePlayerAndSession() {
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL) // Keep CPU awake during playback
            .build()

        // Detailed Player Event Listener
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                Log.d("PlaybackService", "Listener - isPlaying: $isPlaying")
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val stateString = when (playbackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> "UNKNOWN_STATE ($playbackState)"
                }
                Log.d("PlaybackService", "Listener - playbackState changed to: $stateString")
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("PlaybackService", "Listener - Player Error: ${error.message}, Code: ${error.errorCodeName}", error)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val reasonString = when (reason) {
                    Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> "AUTO"
                    Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> "PLAYLIST_CHANGED"
                    Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> "REPEAT"
                    Player.MEDIA_ITEM_TRANSITION_REASON_SEEK -> "SEEK"
                    else -> "UNKNOWN_REASON ($reason)"
                }
                Log.d("PlaybackService", "Listener - MediaItem transitioned. New item URI: ${mediaItem?.requestMetadata?.mediaUri}, Media ID: ${mediaItem?.mediaId}, Reason: $reasonString")
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                if (timeline.isEmpty) {
                    Log.d("PlaybackService", "Listener - Timeline is empty.")
                    return
                }
                Log.d("PlaybackService", "Listener - Timeline changed. Window count: ${timeline.windowCount}, Period count: ${timeline.periodCount}, Reason: $reason")
                for (i in 0 until timeline.windowCount) {
                    val window = timeline.getWindow(i, Timeline.Window())
                    Log.d("PlaybackService", "  Window $i: mediaItem.mediaId=${window.mediaItem.mediaId}, isSeekable=${window.isSeekable}, isDynamic=${window.isDynamic}")
                }
            }
        })

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, librarySessionCallback)
            .build()
        Log.d("PlaybackService", "Player and MediaLibrarySession initialized")
    }

    // Call this method to toggle shuffle mode
    fun toggleShuffleMode() {
        if (::player.isInitialized) {
            player.shuffleModeEnabled = !player.shuffleModeEnabled
            Log.d("PlaybackService", "Shuffle mode toggled to: ${player.shuffleModeEnabled}")
        }
    }

    // Call this method to cycle through repeat modes
    fun cycleRepeatMode() {
        if (::player.isInitialized) {
            when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> player.repeatMode = Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> player.repeatMode = Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> player.repeatMode = Player.REPEAT_MODE_OFF
            }
            Log.d("PlaybackService", "Repeat mode cycled to: ${player.repeatMode}")
        }
    }


    private val librarySessionCallback = object : MediaLibrarySession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val updatedMediaItems = mediaItems.map { mediaItem ->
                mediaItem
            }.toMutableList()
            // If you want these items to be added to the player's queue:
            // player.addMediaItems(updatedMediaItems)
            // player.prepare() // Consider if needed after adding
            Log.d("PlaybackService", "Callback - onAddMediaItems called. Current player timeline item count: ${player.mediaItemCount}. Items received: ${updatedMediaItems.map { it.mediaId }}")
            return Futures.immediateFuture(updatedMediaItems)
        }

        @OptIn(UnstableApi::class)
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            Log.d("PlaybackService", "Callback - onSetMediaItems called. Items: ${mediaItems.map { it.mediaId }}, startIndex: $startIndex, startPositionMs: $startPositionMs")

            // Set media items on the player
            player.setMediaItems(mediaItems, startIndex, startPositionMs)
            player.prepare() // Prepare the player with the new items
            player.play()    // Start playback

            val itemsWithStartPosition = MediaSession.MediaItemsWithStartPosition(
                mediaItems,
                startIndex,
                startPositionMs
            )
            return Futures.immediateFuture(itemsWithStartPosition)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        Log.d("PlaybackService", "onGetSession called by ${controllerInfo.packageName}")
        return mediaLibrarySession
    }

    override fun onDestroy() {
        Log.d("PlaybackService", "PlaybackService onDestroy")
        mediaLibrarySession?.run {
            Log.d("PlaybackService", "Releasing player and session")
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }
}
