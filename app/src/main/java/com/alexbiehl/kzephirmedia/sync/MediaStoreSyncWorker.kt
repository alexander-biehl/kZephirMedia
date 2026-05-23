package com.alexbiehl.kzephirmedia.sync

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.alexbiehl.kzephirmedia.KZephirMediaApplication

class MediaStoreSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    @OptIn(UnstableApi::class)
    override suspend fun doWork(): Result {
        val app = applicationContext as KZephirMediaApplication
        return try {
            app.appContainer.mediaRepository.fullRescanFromMediaStore()
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}


