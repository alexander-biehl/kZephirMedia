package com.alexbiehl.kzephirmedia.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@UnstableApi
class PlaybackController(context: Context) {
    private val appContext = context.applicationContext
    private var controllerFuture: ListenableFuture<MediaController>? = null

    suspend fun connect(): MediaController = withContext(Dispatchers.Main) {
        val existing = controllerFuture
        if (existing != null) {
            return@withContext existing.await()
        }

        val token = SessionToken(appContext, ComponentName(appContext, LocalMusicService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.await()
    }

    suspend fun addSongs(songIds: List<Long>, behavior: AddBehavior) {
        if (songIds.isEmpty()) return
        val controller = connect()
        val bundle = Bundle().apply {
            putLongArray(PlaybackCommands.EXTRA_SONG_IDS, songIds.toLongArray())
            putString(PlaybackCommands.EXTRA_ADD_BEHAVIOR, behavior.name)
        }
        controller.sendCustomCommand(SessionCommand(PlaybackCommands.ADD_SONGS, Bundle.EMPTY), bundle).await()
    }

    suspend fun removeQueueItem(queueItemId: Long) {
        val controller = connect()
        val bundle = Bundle().apply {
            putLong(PlaybackCommands.EXTRA_QUEUE_ITEM_ID, queueItemId)
        }
        controller.sendCustomCommand(SessionCommand(PlaybackCommands.REMOVE_QUEUE_ITEM, Bundle.EMPTY), bundle).await()
    }

    suspend fun play() {
        connect().play()
    }

    suspend fun pause() {
        connect().pause()
    }

    suspend fun skipToNext() {
        connect().seekToNext()
    }

    suspend fun nowPlayingMediaItem(): MediaItem? = connect().currentMediaItem

    suspend fun availableCommands(): SessionCommands = connect().availableSessionCommands

    fun release() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }
}

private suspend fun <T> ListenableFuture<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addListener(
        {
            runCatching { get() }
                .onSuccess { continuation.resume(it) }
                .onFailure { continuation.resumeWithException(it) }
        },
        MoreExecutors.directExecutor()
    )
}

