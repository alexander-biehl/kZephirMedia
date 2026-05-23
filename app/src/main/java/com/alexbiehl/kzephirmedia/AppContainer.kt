package com.alexbiehl.kzephirmedia

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.room.Room
import com.alexbiehl.kzephirmedia.data.AppDatabase
import com.alexbiehl.kzephirmedia.data.MediaRepository
import com.alexbiehl.kzephirmedia.data.QueueRepository
import com.alexbiehl.kzephirmedia.playback.PlaybackController
import com.alexbiehl.kzephirmedia.sync.MediaLibrarySyncManager

@UnstableApi
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase = Room.databaseBuilder(
        appContext,
        AppDatabase::class.java,
        "kzephirmedia.db"
    ).fallbackToDestructiveMigration().build()

    val mediaRepository: MediaRepository = MediaRepository(
        contentResolver = appContext.contentResolver,
        mediaDao = database.mediaDao(),
        syncStateDao = database.syncStateDao(),
        customPlaylistDao = database.customPlaylistDao()
    )

    val queueRepository: QueueRepository = QueueRepository(
        queueDao = database.queueDao(),
        mediaDao = database.mediaDao()
    )

    val syncManager: MediaLibrarySyncManager = MediaLibrarySyncManager(
        appContext = appContext,
        mediaRepository = mediaRepository
    )

    val playbackController: PlaybackController = PlaybackController(appContext)
}


