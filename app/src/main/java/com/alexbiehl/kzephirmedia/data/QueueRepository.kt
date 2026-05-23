package com.alexbiehl.kzephirmedia.data

import com.alexbiehl.kzephirmedia.playback.AddBehavior
import com.alexbiehl.kzephirmedia.playback.QueueMutationPlanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class QueueRepository(
    private val queueDao: QueueDao,
    private val mediaDao: MediaDao
) {
    fun observeQueueSongs(): Flow<List<QueueSong>> =
        queueDao.observeQueueSongsRaw().map { rows ->
            rows.map {
                QueueSong(
                    queueItemId = it.queueItemId,
                    position = it.position,
                    song = SongSummary(
                        id = it.id,
                        title = it.title,
                        artistName = it.artistName,
                        albumTitle = it.albumTitle,
                        durationMs = it.durationMs,
                        contentUri = it.contentUri
                    )
                )
            }
        }

    suspend fun getQueueSongs(): List<QueueSong> =
        queueDao.getQueueSongsRaw().map {
            QueueSong(
                queueItemId = it.queueItemId,
                position = it.position,
                song = SongSummary(
                    id = it.id,
                    title = it.title,
                    artistName = it.artistName,
                    albumTitle = it.albumTitle,
                    durationMs = it.durationMs,
                    contentUri = it.contentUri
                )
            )
        }

    suspend fun insertSongs(songIds: List<Long>, currentIndex: Int, addBehavior: AddBehavior) {
        if (songIds.isEmpty()) return

        val existing = queueDao.getQueueItems().sortedBy { it.position }
        val existingSongIds = existing.map { it.songId }
        val merged = QueueMutationPlanner.planInsertions(
            existingSongIds = existingSongIds,
            incomingSongIds = songIds,
            currentIndex = currentIndex,
            addBehavior = addBehavior
        )

        queueDao.clearQueue()
        queueDao.upsertQueueItems(
            merged.mapIndexed { index, songId ->
                QueueItemEntity(songId = songId, position = index, addedAtEpochMs = System.currentTimeMillis())
            }
        )
    }

    suspend fun removeQueueItem(queueItemId: Long) {
        queueDao.removeQueueItem(queueItemId)
        val reordered = queueDao.getQueueItems().sortedBy { it.position }
        queueDao.clearQueue()
        queueDao.upsertQueueItems(
            reordered.mapIndexed { index, item ->
                item.copy(id = 0, position = index)
            }
        )
    }

    suspend fun clearQueue() {
        queueDao.clearQueue()
    }

    suspend fun resolveSongUris(songIds: List<Long>): List<String> {
        return mediaDao.getSongsByIds(songIds).map { it.contentUri }
    }
}

