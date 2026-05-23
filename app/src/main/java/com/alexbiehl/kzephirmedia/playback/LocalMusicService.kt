package com.alexbiehl.kzephirmedia.playback

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.alexbiehl.kzephirmedia.KZephirMediaApplication
import com.alexbiehl.kzephirmedia.data.QueueSong
import com.alexbiehl.kzephirmedia.data.SongSummary
import com.alexbiehl.kzephirmedia.R
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@UnstableApi
class LocalMusicService : MediaLibraryService() {
    companion object {
        private const val ROOT = "root"
        private const val NODE_ARTISTS = "artists"
        private const val NODE_GENRES = "genres"
        private const val NODE_PLAYLISTS = "playlists"
        private const val NODE_ARTIST_PREFIX = "artist:"
        private const val NODE_GENRE_PREFIX = "genre:"
        private const val NODE_PLAYLIST_PREFIX = "playlist:"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaLibrarySession

    private val appContainer by lazy { (application as KZephirMediaApplication).appContainer }

    override fun onCreate() {
        super.onCreate()

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this)))
            .build()

        mediaSession = MediaLibrarySession.Builder(this, player, LibraryCallback()).build()

        appContainer.syncManager.start()
        serviceScope.launch {
            refreshPlayerQueueFromDatabase(autoplay = false)
        }
    }

    override fun onDestroy() {
        appContainer.syncManager.stop()
        mediaSession.release()
        player.release()
        super.onDestroy()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = mediaSession

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(PlaybackCommands.ADD_SONGS, Bundle.EMPTY))
                .add(SessionCommand(PlaybackCommands.REMOVE_QUEUE_ITEM, Bundle.EMPTY))
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                PlaybackCommands.ADD_SONGS -> {
                    val songIds = args.getLongArray(PlaybackCommands.EXTRA_SONG_IDS)?.toList().orEmpty()
                    val behavior = AddBehavior.valueOf(
                        args.getString(PlaybackCommands.EXTRA_ADD_BEHAVIOR, AddBehavior.APPEND.name)
                    )
                    serviceScope.launch {
                        appContainer.queueRepository.insertSongs(
                            songIds = songIds,
                            currentIndex = player.currentMediaItemIndex,
                            addBehavior = behavior
                        )
                        refreshPlayerQueueFromDatabase(autoplay = true)
                    }
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                PlaybackCommands.REMOVE_QUEUE_ITEM -> {
                    val queueItemId = args.getLong(PlaybackCommands.EXTRA_QUEUE_ITEM_ID)
                    serviceScope.launch {
                        appContainer.queueRepository.removeQueueItem(queueItemId)
                        refreshPlayerQueueFromDatabase(autoplay = false)
                    }
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                else -> Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = browsableItem(ROOT, getString(R.string.app_name))
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val children = when {
                parentId == ROOT -> listOf(
                    browsableItem(NODE_ARTISTS, "Artists"),
                    browsableItem(NODE_PLAYLISTS, "Playlists"),
                    browsableItem(NODE_GENRES, "Genres")
                )

                parentId == NODE_ARTISTS -> runBlockingArtists()
                parentId.startsWith(NODE_ARTIST_PREFIX) -> runBlockingArtistSongs(parentId)
                parentId == NODE_GENRES -> runBlockingGenres()
                parentId.startsWith(NODE_GENRE_PREFIX) -> runBlockingGenreSongs(parentId)
                parentId == NODE_PLAYLISTS -> runBlockingPlaylists()
                parentId.startsWith(NODE_PLAYLIST_PREFIX) -> runBlockingPlaylistSongs(parentId)
                else -> emptyList()
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(children), params))
        }
    }

    private fun runBlockingArtists(): List<MediaItem> {
        val artists = kotlinx.coroutines.runBlocking { appContainer.mediaRepository.observeArtists().first() }
        return artists.map { artist ->
            browsableItem("$NODE_ARTIST_PREFIX${artist.id}", artist.name)
        }
    }

    private fun runBlockingArtistSongs(parentId: String): List<MediaItem> {
        val artistId = parentId.removePrefix(NODE_ARTIST_PREFIX).toLongOrNull() ?: return emptyList()
        val songs = kotlinx.coroutines.runBlocking { appContainer.mediaRepository.getSongsForArtist(artistId) }
        return songs.map { playableItem(it) }
    }

    private fun runBlockingGenres(): List<MediaItem> {
        val genres = kotlinx.coroutines.runBlocking { appContainer.mediaRepository.observeGenres().first() }
        return genres.map { genre ->
            browsableItem("$NODE_GENRE_PREFIX${genre.name}", genre.name)
        }
    }

    private fun runBlockingGenreSongs(parentId: String): List<MediaItem> {
        val genreName = parentId.removePrefix(NODE_GENRE_PREFIX)
        val songs = kotlinx.coroutines.runBlocking { appContainer.mediaRepository.getSongsForGenre(genreName) }
        return songs.map { playableItem(it) }
    }

    private fun runBlockingPlaylists(): List<MediaItem> {
        val playlists = kotlinx.coroutines.runBlocking { appContainer.mediaRepository.observePlaylists().first() }
        return playlists.map { playlist ->
            browsableItem("$NODE_PLAYLIST_PREFIX${playlist.id}", playlist.name)
        }
    }

    private fun runBlockingPlaylistSongs(parentId: String): List<MediaItem> {
        val playlistId = parentId.removePrefix(NODE_PLAYLIST_PREFIX).toLongOrNull() ?: return emptyList()
        val songs = kotlinx.coroutines.runBlocking { appContainer.mediaRepository.getSongsForPlaylist(playlistId) }
        return songs.map { playableItem(it) }
    }

    private suspend fun refreshPlayerQueueFromDatabase(autoplay: Boolean) {
        val queue = appContainer.queueRepository.getQueueSongs()
        val mediaItems = queue.map { toQueueMediaItem(it) }
        val previousIndex = player.currentMediaItemIndex.coerceAtLeast(0)

        player.setMediaItems(mediaItems, previousIndex, player.currentPosition)
        player.prepare()
        if (autoplay && mediaItems.isNotEmpty()) {
            player.playWhenReady = true
        }
    }

    private fun toQueueMediaItem(queueSong: QueueSong): MediaItem {
        return MediaItem.Builder()
            .setMediaId("queue:${queueSong.queueItemId}:song:${queueSong.song.id}")
            .setUri(queueSong.song.contentUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(queueSong.song.title)
                    .setArtist(queueSong.song.artistName)
                    .setAlbumTitle(queueSong.song.albumTitle)
                    .build()
            )
            .build()
    }

    private fun playableItem(song: SongSummary): MediaItem {
        return MediaItem.Builder()
            .setMediaId("song:${song.id}")
            .setUri(song.contentUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsPlayable(true)
                    .setTitle(song.title)
                    .setArtist(song.artistName)
                    .setAlbumTitle(song.albumTitle)
                    .build()
            )
            .build()
    }

    private fun browsableItem(id: String, title: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setTitle(title)
                    .build()
            )
            .build()
    }
}


