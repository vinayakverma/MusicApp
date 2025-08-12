package com.example.music001

import android.app.Application
import android.content.ContentUris
import android.content.Context
import android.content.SharedPreferences
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.regex.Pattern

class MusicRepository(private val application: Application) {
    private val _TAG = "MusicRepository"
    private val _PARSE_DEBUG_TAG = "MusicRepository_ParseDebug" // Tag for parsing debug

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val sharedPreferences: SharedPreferences by lazy {
        application.getSharedPreferences("music_repository_prefs", Context.MODE_PRIVATE)
    }

    companion object {
        @Volatile private var INSTANCE: MusicRepository? = null
        private const val PREF_KEY_RECENTLY_PLAYED = "recently_played_song_ids"
        private const val PREF_KEY_SEARCH_HISTORY = "search_history_queries"
        private const val PREF_KEY_LIKED_SONGS = "liked_song_ids" // New key for liked songs
        private const val MAX_HISTORY_ITEMS = 20 // Max items for both lists

        fun getInstance(application: Application): MusicRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: MusicRepository(application).also { INSTANCE = it }
            }
    }

    // This StateFlow will hold the list of songs
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> get() = _songs // Expose as StateFlow

    // To indicate if scanning is in progress (optional, for UI feedback)
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> get() = _isScanning

    // State for shuffle mode
    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> get() = _isShuffleEnabled

    // State for repeat mode
    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> get() = _repeatMode

    private val _recentlyPlayedSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentlyPlayedSongs: StateFlow<List<Song>> = _recentlyPlayedSongs.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    // Liked Songs
    private val _likedSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val likedSongIds: StateFlow<Set<Long>> = _likedSongIds.asStateFlow()

    private val _likedSongs = MutableStateFlow<List<Song>>(emptyList())
    val likedSongs: StateFlow<List<Song>> = _likedSongs.asStateFlow()

    // Recently Added Songs Flow
    // Assuming 'Song' has a 'dateModified: Long' property.
    val recentlyAddedSongs: StateFlow<List<Song>> = _songs
        .map { allSongs ->
            allSongs.sortedByDescending { it.dateModified } // it.dateModified should exist
                .take(100)
        }
        .stateIn(
            scope = repositoryScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )


    // Regex to parse LRC timestamp lines. Example: [00:12.34] or [00:12.345]
    private val lrcTimestampTextPattern = Pattern.compile("""^\[(\d{2}):(\d{2})\.(\d{2,3})](.*)$""")

    init {
        loadSearchHistory()
        loadLikedSongIds() // Load liked song IDs
        repositoryScope.launch {
            loadRecentlyPlayed()
            updateLikedSongsFlow() // Initial update for liked songs list
        }
    }

    private fun loadSearchHistory() {
        val historySet = sharedPreferences.getStringSet(PREF_KEY_SEARCH_HISTORY, emptySet()) ?: emptySet()
        _searchHistory.value = historySet.toList().take(MAX_HISTORY_ITEMS)
        Log.d(_TAG, "Loaded search history: ${_searchHistory.value}")
    }

    private fun loadLikedSongIds() {
        val likedIdsSet = sharedPreferences.getStringSet(PREF_KEY_LIKED_SONGS, emptySet()) ?: emptySet()
        _likedSongIds.value = likedIdsSet.mapNotNull { it.toLongOrNull() }.toSet()
        Log.d(_TAG, "Loaded liked song IDs: ${_likedSongIds.value}")
    }

    private suspend fun updateLikedSongsFlow() = withContext(Dispatchers.Default) {
        if (_songs.value.isEmpty() && _likedSongIds.value.isNotEmpty()) {
            Log.w(_TAG, "Songs list is empty, but there are liked song IDs. Liked songs list might be incomplete until songs are scanned.")
        }
        val currentLikedIds = _likedSongIds.value
        val currentSongs = _songs.value
        _likedSongs.value = currentSongs.filter { it.id in currentLikedIds }
        Log.d(_TAG, "Updated liked songs flow. Count: ${_likedSongs.value.size}")
    }


    private suspend fun updateRecentlyPlayedSongsFlow(songIds: List<String>) {
        if (_songs.value.isEmpty()) {
            Log.w(_TAG, "Songs list is empty while trying to update recently played flow. May be incomplete.")
        }
        val recentSongsList = songIds.mapNotNull { idString ->
            _songs.value.find { it.id.toString() == idString }
        }
        _recentlyPlayedSongs.value = recentSongsList
        Log.d(_TAG, "Updated recently played songs flow: ${recentSongsList.map { it.title }}")
    }

    private suspend fun loadRecentlyPlayed() {
        val recentIdsSet = sharedPreferences.getStringSet(PREF_KEY_RECENTLY_PLAYED, LinkedHashSet()) ?: LinkedHashSet()
        val recentIdsList = ArrayList(recentIdsSet).reversed().take(MAX_HISTORY_ITEMS)
        updateRecentlyPlayedSongsFlow(recentIdsList)
        Log.d(_TAG, "Loaded recently played song IDs: $recentIdsList")
    }

    suspend fun toggleSongLikedStatus(songId: Long) = withContext(Dispatchers.IO) {
        val currentLikedIds = _likedSongIds.value.toMutableSet()
        if (songId in currentLikedIds) {
            currentLikedIds.remove(songId)
            Log.d(_TAG, "Unliked song: $songId")
        } else {
            currentLikedIds.add(songId)
            Log.d(_TAG, "Liked song: $songId")
        }
        sharedPreferences.edit().putStringSet(PREF_KEY_LIKED_SONGS, currentLikedIds.map { it.toString() }.toSet()).apply()
        _likedSongIds.value = currentLikedIds
        updateLikedSongsFlow() // Update the list of Song objects
    }


    suspend fun addSongToRecentlyPlayed(songId: Long) = withContext(Dispatchers.IO) {
        val currentRecentIds = ArrayList(sharedPreferences.getStringSet(PREF_KEY_RECENTLY_PLAYED, LinkedHashSet()) ?: LinkedHashSet())
        val songIdStr = songId.toString()

        currentRecentIds.remove(songIdStr)
        currentRecentIds.add(0, songIdStr)

        val updatedIds = currentRecentIds.take(MAX_HISTORY_ITEMS)

        sharedPreferences.edit().putStringSet(PREF_KEY_RECENTLY_PLAYED, LinkedHashSet(updatedIds)).apply()
        Log.d(_TAG, "Added song to recently played: $songIdStr. New list: $updatedIds")
        updateRecentlyPlayedSongsFlow(updatedIds)
    }

    suspend fun addSearchQueryToHistory(query: String) = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext

        val currentHistory = ArrayList(sharedPreferences.getStringSet(PREF_KEY_SEARCH_HISTORY, LinkedHashSet()) ?: LinkedHashSet())

        currentHistory.remove(query)
        currentHistory.add(0, query)

        val updatedHistory = currentHistory.take(MAX_HISTORY_ITEMS)

        sharedPreferences.edit().putStringSet(PREF_KEY_SEARCH_HISTORY, LinkedHashSet(updatedHistory)).apply()
        _searchHistory.value = updatedHistory
        Log.d(_TAG, "Added to search history: $query. New history: $updatedHistory")
    }

    suspend fun clearRecentlyPlayed() = withContext(Dispatchers.IO) {
        sharedPreferences.edit().remove(PREF_KEY_RECENTLY_PLAYED).apply()
        _recentlyPlayedSongs.value = emptyList()
        Log.d(_TAG, "Cleared recently played songs.")
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        sharedPreferences.edit().remove(PREF_KEY_SEARCH_HISTORY).apply()
        _searchHistory.value = emptyList()
        Log.d(_TAG, "Cleared search history.")
    }


    suspend fun rescanSongs() {
        Log.d(_TAG, "rescanSongs called")
        _isScanning.value = true
        val songList = querySongsFromMediaStore()
        _songs.value = songList
        _isScanning.value = false
        Log.d(_TAG, "Rescan complete. Found ${songList.size} songs.")
        
        // Update dependent flows
        val recentIdsSet = sharedPreferences.getStringSet(PREF_KEY_RECENTLY_PLAYED, LinkedHashSet()) ?: LinkedHashSet()
        updateRecentlyPlayedSongsFlow(ArrayList(recentIdsSet).reversed().take(MAX_HISTORY_ITEMS))
        updateLikedSongsFlow() // Important: Update liked songs after main song list is refreshed
    }

    private suspend fun querySongsFromMediaStore(): List<Song> = withContext(Dispatchers.IO) {
        val songList = mutableListOf<Song>()
        val contentResolver = application.contentResolver

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA, 
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_MODIFIED // Added DATE_MODIFIED
        )

        // Consider adding a check for specific audio formats if needed, e.g., MediaStore.Audio.Media.MIME_TYPE
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0" // Basic filter for music files
        // Sorting by DATE_MODIFIED descending can be an alternative to sorting later, but initial load by title is common.
        // If you always want the main 'songs' list sorted by date modified, you can change sortOrder here.
        // For now, keeping title sort for the main list, and recentlyAddedSongs will sort separately.
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use { cur ->
                val idColumn = cur.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationColumn = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val pathColumn = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val albumIdColumn = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val dateModifiedColumn = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED) // Added

                while (cur.moveToNext()) {
                    val id = cur.getLong(idColumn)
                    val title = cur.getString(titleColumn) ?: "Unknown Title"
                    val artist = cur.getString(artistColumn) ?: "Unknown Artist"
                    val album = cur.getString(albumColumn) ?: "Unknown Album"
                    val duration = cur.getLong(durationColumn)
                    val pathValue = cur.getString(pathColumn) ?: ""
                    val albumId = cur.getLong(albumIdColumn)
                    val dateModifiedSeconds = cur.getLong(dateModifiedColumn) // This is in seconds
                    val dateModifiedMillis = dateModifiedSeconds * 1000L // Convert to milliseconds

                    val songContentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    val albumArtUriString = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()

                    if (pathValue.isNotBlank() && File(pathValue).exists()) {
                        songList.add(
                            Song(
                                id = id,
                                title = title,
                                artist = artist,
                                album = album,
                                duration = duration,
                                path = pathValue,
                                albumArtUri = albumArtUriString,
                                uri = songContentUri,
                                dateModified = dateModifiedMillis // Added dateModified
                            )
                        )
                    } else {
                        Log.w(_TAG, "Song with path '$pathValue' for title '$title' does not exist or path is blank. Skipping.")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(_TAG, "Error querying songs from MediaStore: ${e.message}", e)
            // Optionally, rethrow or handle more gracefully depending on desired app behavior
        } finally {
            cursor?.close()
        }
        Log.d(_TAG, "Querying MediaStore found ${songList.size} songs.")
        return@withContext songList
    }

    suspend fun getSongById(mediaId: String): Song? = withContext(Dispatchers.IO) {
        return@withContext _songs.value.find { it.id.toString() == mediaId }
    }

    suspend fun loadLyricsForSong(song: Song): List<TimedLyricLine>? = withContext(Dispatchers.IO) {
        if (song.path.isBlank()) {
            Log.w(_TAG, "Song path is blank for title: ${song.title}, cannot load lyrics.")
            return@withContext null
        }

        val songFile = File(song.path)
        if (!songFile.exists()) {
            Log.w(_TAG, "Song file does not exist at path: ${song.path}")
            return@withContext null
        }

        val songFileNameWithoutExtension = songFile.nameWithoutExtension
        val lrcFileName = "$songFileNameWithoutExtension.lrc"
        val lrcFile = songFile.parentFile?.let { File(it, lrcFileName) }

        if (lrcFile == null || !lrcFile.exists()) {
            Log.i(_TAG, "LRC file not found for ${song.title} at ${lrcFile?.absolutePath ?: "N/A"}")
            return@withContext null
        }

        val timedLyrics = mutableListOf<TimedLyricLine>()
        try {
            Log.d(_PARSE_DEBUG_TAG, "Starting to parse LRC file: ${lrcFile.name} for song: ${song.title}")
            lrcFile.readLines().forEach { line ->
                val matcher = lrcTimestampTextPattern.matcher(line)
                if (matcher.matches()) {
                    try {
                        val minutes = matcher.group(1)?.toLong() ?: 0
                        val seconds = matcher.group(2)?.toLong() ?: 0
                        val millisecondsPart = matcher.group(3) ?: "0"
                        val milliseconds = if (millisecondsPart.length == 2) {
                            millisecondsPart.toLong() * 10
                        } else {
                            millisecondsPart.toLong()
                        }
                        val totalMilliseconds = (minutes * 60 + seconds) * 1000 + milliseconds
                        val text = matcher.group(4)?.trim() ?: ""
                        if (text.isNotEmpty()) {
                            timedLyrics.add(TimedLyricLine(totalMilliseconds, text))
                             Log.d(_PARSE_DEBUG_TAG, "Parsed: $totalMilliseconds ms -> '$text'")
                        } else {
                             Log.d(_PARSE_DEBUG_TAG, "Parsed timestamp $totalMilliseconds ms, but text is empty. Line: '$line'")
                        }
                    } catch (e: NumberFormatException) {
                        Log.w(_PARSE_DEBUG_TAG, "Could not parse timestamp from line: '$line'", e)
                    }
                } else {
                     Log.d(_PARSE_DEBUG_TAG, "Line does not match LRC format (will be ignored): '$line'")
                }
            }

            if (timedLyrics.isEmpty()) {
                Log.i(_TAG, "LRC file for ${song.title} was empty or no valid timed lyric lines found.")
                return@withContext null
            } else {
                timedLyrics.sortBy { it.timestampMs }
                Log.d(_TAG, "Loaded and parsed ${timedLyrics.size} timed lyric lines for ${song.title}.")
                song.timedLyrics = timedLyrics
                return@withContext timedLyrics
            }

        } catch (e: IOException) {
            Log.e(_TAG, "Error reading LRC file for ${song.title}: ${e.message}", e)
            return@withContext null
        }
    }


    fun fetchSongsFlow(): StateFlow<List<Song>> {
        return songs
    }
    fun toggleShuffleMode() {
        _isShuffleEnabled.value = !_isShuffleEnabled.value
    }

    fun cycleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
}
