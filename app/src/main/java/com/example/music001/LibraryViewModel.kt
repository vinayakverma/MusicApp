package com.example.music001

import android.app.Application
import android.content.ComponentName
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C // Added for C.INDEX_UNSET
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline // Added for clarity, or use fully qualified name
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.ImageLoader
import coil.request.ImageRequest
import com.example.music001.service.PlaybackService // Ensure this import is correct
import com.example.music001.TimedLyricLine // Added import
import com.google.common.util.concurrent.ListenableFuture // Needed for controllerFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(
    application: Application,
    private val musicRepository: MusicRepository
) : AndroidViewModel(application) {

    private val _TAG = "LibraryViewModel"

    private var mediaController: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    // Coil ImageLoader instance
    private val imageLoader by lazy { ImageLoader(getApplication<Application>()) }

    private val _currentPlayingMediaItem = MutableStateFlow<MediaItem?>(null)
    val currentPlayingMediaItem: StateFlow<MediaItem?> = _currentPlayingMediaItem.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val _totalDurationMs = MutableStateFlow(0L)
    val totalDurationMs: StateFlow<Long> = _totalDurationMs.asStateFlow()

    val isShuffleEnabled: StateFlow<Boolean> = musicRepository.isShuffleEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, musicRepository.isShuffleEnabled.value)

    val repeatMode: StateFlow<Int> = musicRepository.repeatMode
        .stateIn(viewModelScope, SharingStarted.Lazily, musicRepository.repeatMode.value)

    val songs: StateFlow<List<Song>> = musicRepository.songs
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val recentlyPlayedSongs: StateFlow<List<Song>> = musicRepository.recentlyPlayedSongs
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val recentlyAddedSongs: StateFlow<List<Song>> = musicRepository.recentlyAddedSongs
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val searchHistory: StateFlow<List<String>> = musicRepository.searchHistory
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val likedSongIds: StateFlow<Set<Long>> = musicRepository.likedSongIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val likedSongs: StateFlow<List<Song>> = musicRepository.likedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentLyrics = MutableStateFlow<List<TimedLyricLine>?>(null) // Changed type
    val currentLyrics: StateFlow<List<TimedLyricLine>?> = _currentLyrics.asStateFlow() // Changed type

    private val _playbackQueue = MutableStateFlow<List<MediaItem>>(emptyList())
    val playbackQueue: StateFlow<List<MediaItem>> = _playbackQueue.asStateFlow()

    private var positionUpdateJob: Job? = null
    private var lyricsFetchJob: Job? = null

    private fun prefetchArtworkForNextItem(controller: MediaController?) {
        controller ?: return
        val nextItemIndex = controller.nextMediaItemIndex
        if (nextItemIndex != C.INDEX_UNSET && nextItemIndex < controller.mediaItemCount) {
            val nextMediaItem = controller.getMediaItemAt(nextItemIndex)
            nextMediaItem.mediaMetadata.artworkUri?.let {
                Log.d(_TAG, "Prefetching artwork for next item: ${nextMediaItem.mediaMetadata.title}")
                val request = ImageRequest.Builder(getApplication())
                    .data(it)
                    .build()
                imageLoader.enqueue(request)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _currentPlayingMediaItem.value = mediaItem
            _totalDurationMs.value = mediaController?.duration ?: 0L
            updatePlaybackQueue()
            Log.d(_TAG, "onMediaItemTransition: ${mediaItem?.mediaMetadata?.title}, duration: ${_totalDurationMs.value}")
            fetchLyricsForMediaItem(mediaItem)
            prefetchArtworkForNextItem(mediaController) // Prefetch for the new next item

            mediaItem?.mediaId?.toLongOrNull()?.let {
                addSongToRecentlyPlayed(it)
            }
        }

        override fun onIsPlayingChanged(isPlayingValue: Boolean) {
            _isPlaying.value = isPlayingValue
            Log.d(_TAG, "onIsPlayingChanged: $isPlayingValue")
            if (isPlayingValue) {
                startPositionUpdates()
            } else {
                stopPositionUpdates()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                _totalDurationMs.value = mediaController?.duration ?: 0L
                val currentItem = mediaController?.currentMediaItem
                if (_currentPlayingMediaItem.value?.mediaId != currentItem?.mediaId) {
                    _currentPlayingMediaItem.value = currentItem
                    fetchLyricsForMediaItem(currentItem) // Fetch lyrics if item changed
                     currentItem?.mediaId?.toLongOrNull()?.let { // Also add to recent if item changes here
                        addSongToRecentlyPlayed(it)
                    }
                }
                updatePlaybackQueue()
                prefetchArtworkForNextItem(mediaController) // Prefetch when player becomes ready
            } else if (playbackState == Player.STATE_ENDED) {
                _playbackPositionMs.value = 0L
            }
            Log.d(_TAG, "onPlaybackStateChanged: $playbackState, duration: ${_totalDurationMs.value}")
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) { // Corrected this line
            updatePlaybackQueue()
            prefetchArtworkForNextItem(mediaController) // Prefetch if timeline changes (e.g. new items added)
        }


        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            Log.e(_TAG, "Player error: ${error.message}", error)
        }
    }

    init {
        initializeMediaController()
        observeRepositoryStatesAndNotifyService()
        viewModelScope.launch {
            Log.d(_TAG, "Calling rescanSongs from ViewModel init")
            musicRepository.rescanSongs() // This will also trigger recently played songs update in repo
        }
    }

    private fun initializeMediaController() {
        val sessionToken = SessionToken(getApplication(), ComponentName(getApplication(), PlaybackService::class.java))
        this.controllerFuture = MediaController.Builder(getApplication(), sessionToken).buildAsync()

        this.controllerFuture?.addListener({
            try {
                mediaController = this.controllerFuture?.get()
                if (mediaController != null) {
                    mediaController?.addListener(playerListener)
                    Log.d(_TAG, "MediaController connected.")
                    val initialMediaItem = mediaController?.currentMediaItem
                    _currentPlayingMediaItem.value = initialMediaItem
                    _isPlaying.value = mediaController?.isPlaying ?: false
                    _totalDurationMs.value = mediaController?.duration ?: 0L
                    _playbackPositionMs.value = mediaController?.currentPosition ?: 0L
                    mediaController?.setShuffleModeEnabled(musicRepository.isShuffleEnabled.value)
                    mediaController?.setRepeatMode(musicRepository.repeatMode.value)
                    fetchLyricsForMediaItem(initialMediaItem)
                    initialMediaItem?.mediaId?.toLongOrNull()?.let { addSongToRecentlyPlayed(it) }
                    updatePlaybackQueue()
                    prefetchArtworkForNextItem(mediaController)
                    if (_isPlaying.value) startPositionUpdates()
                } else {
                    Log.e(_TAG, "MediaController future completed with null.")
                }
            } catch (e: Exception) {
                Log.e(_TAG, "Error connecting MediaController: ${e.message}", e)
            }
        }, MoreExecutors.directExecutor())
    }

    private fun updatePlaybackQueue() {
        val queue = mutableListOf<MediaItem>()
        mediaController?.let { controller ->
            for (i in 0 until controller.mediaItemCount) {
                queue.add(controller.getMediaItemAt(i))
            }
        }
        _playbackQueue.value = queue
        Log.d(_TAG, "Playback queue updated. Size: ${queue.size}")
    }


    private fun fetchLyricsForMediaItem(mediaItem: MediaItem?) {
        lyricsFetchJob?.cancel() // Cancel any ongoing lyrics fetch
        if (mediaItem == null) {
            _currentLyrics.value = null
            return
        }
        lyricsFetchJob = viewModelScope.launch {
            _currentLyrics.value = null // Changed to null for loading state
            Log.d(_TAG, "Fetching lyrics for: ${mediaItem.mediaMetadata.title}")
            val song = musicRepository.songs.value.find { it.id.toString() == mediaItem.mediaId }
            if (song != null) {
                val lyricsText = musicRepository.loadLyricsForSong(song)
                _currentLyrics.value = lyricsText
                if (lyricsText == null) {
                    Log.i(_TAG, "Lyrics not found or empty for: ${song.title}")
                } else {
                    Log.d(_TAG, "Lyrics loaded for: ${song.title}")
                }
            } else {
                Log.w(_TAG, "Could not find matching Song in repository for mediaId: ${mediaItem.mediaId}")
                _currentLyrics.value = null
            }
        }
    }

    private fun observeRepositoryStatesAndNotifyService() {
        viewModelScope.launch {
            musicRepository.isShuffleEnabled.collect { shuffleState ->
                Log.d(_TAG, "Observed shuffle state change from repo: $shuffleState. Notifying service.")
                mediaController?.setShuffleModeEnabled(shuffleState)
            }
        }
        viewModelScope.launch {
            musicRepository.repeatMode.collect { repeatState ->
                Log.d(_TAG, "Observed repeat mode change from repo: $repeatState. Notifying service.")
                mediaController?.setRepeatMode(repeatState)
            }
        }
    }

    private fun startPositionUpdates() {
        stopPositionUpdates()
        positionUpdateJob = viewModelScope.launch {
            while (_isPlaying.value && mediaController != null) {
                _playbackPositionMs.value = mediaController?.currentPosition ?: 0L
                delay(1000L)
            }
        }
    }

    private fun stopPositionUpdates() {
        positionUpdateJob?.cancel()
        positionUpdateJob = null
    }

    fun onPlayPauseClicked() {
        Log.d(_TAG, "onPlayPauseClicked. Current isPlaying: ${_isPlaying.value}")
        mediaController?.let {
            if (it.isPlaying) {
                it.pause()
            } else {
                it.play()
            }
        }
    }

    fun onSkipNextClicked() {
        Log.d(_TAG, "onSkipNextClicked")
        mediaController?.seekToNextMediaItem()
    }

    fun onSkipPreviousClicked() {
        Log.d(_TAG, "onSkipPreviousClicked")
        mediaController?.seekToPreviousMediaItem()
    }

    fun onSeekBarPositionChanged(newPosition: Long) {
        Log.d(_TAG, "onSeekBarPositionChanged: $newPosition")
        mediaController?.seekTo(newPosition)
        _playbackPositionMs.value = newPosition
    }

    fun playMediaItems(items: List<MediaItem>, startIndex: Int = 0) {
        Log.d(_TAG, "playMediaItems called. Count: ${items.size}, StartIndex: $startIndex")
        mediaController?.let {
            it.setMediaItems(items, startIndex, 0L)
            it.prepare()
            it.play()
            updatePlaybackQueue()
            prefetchArtworkForNextItem(it)
        }
    }

    fun onShuffleClicked() {
        Log.d(_TAG, "UI requested shuffle toggle.")
        musicRepository.toggleShuffleMode()
    }

    fun onRepeatClicked() {
        Log.d(_TAG, "UI requested repeat cycle.")
        musicRepository.cycleRepeatMode()
    }

    fun addSongToRecentlyPlayed(songId: Long) {
        viewModelScope.launch {
            musicRepository.addSongToRecentlyPlayed(songId)
        }
    }

    fun addSearchQueryToHistory(query: String) {
        viewModelScope.launch {
            musicRepository.addSearchQueryToHistory(query)
        }
    }

    fun clearRecentlyPlayed() {
        viewModelScope.launch {
            musicRepository.clearRecentlyPlayed()
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            musicRepository.clearSearchHistory()
        }
    }

    fun toggleSongLikedStatus(songId: Long) {
        viewModelScope.launch {
            musicRepository.toggleSongLikedStatus(songId)
        }
    }

    fun getSongsForPlaylist(playlistId: String): StateFlow<List<Song>> {
        return when (playlistId) {
            "liked_songs" -> likedSongs
            "recently_added" -> recentlyAddedSongs
            // "recently_played" -> recentlyPlayedSongs // If you also want to make this a navigable playlist
            else -> {
                // This is where you would add logic for custom playlists.
                // For now, it returns an empty list.
                // In the future, this could fetch from MusicRepository:
                // musicRepository.getSongsForCustomPlaylist(playlistId)
                MutableStateFlow(emptyList()) // Placeholder for custom/unknown playlists
            }
        }
    }

    fun getPlaylistTitle(playlistId: String): String {
        return when (playlistId) {
            "liked_songs" -> "Liked Songs"
            "recently_added" -> "Recently Added"
            // "recently_played" -> "Recently Played"
            else -> {
                // For custom playlists, you might fetch the name from the repository.
                // For now, a generic title:
                "Playlist" // Or you could use "Playlist $playlistId"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPositionUpdates()
        lyricsFetchJob?.cancel()
        mediaController?.removeListener(playerListener)

        this.controllerFuture?.let {
            MediaController.releaseFuture(it)
        }

        mediaController = null
        this.controllerFuture = null
        Log.d(_TAG, "MediaController release requested and ViewModel cleared.")
    }
}

class LibraryViewModelFactory(
    private val application: Application,
    private val musicRepository: MusicRepository
) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LibraryViewModel(application, musicRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
