package com.alexbiehl.kzephirmedia.sync

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.alexbiehl.kzephirmedia.data.MediaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class MediaLibrarySyncManager(
    private val appContext: Context,
    private val mediaRepository: MediaRepository
) {
    companion object {
        private const val PERIODIC_SYNC_WORK = "periodic_media_store_sync"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingJob: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            scheduleDebouncedScan()
        }
    }

    fun start() {
        appContext.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            observer
        )
        scheduleImmediateScan()
        schedulePeriodicFallbackSync()
    }

    fun stop() {
        appContext.contentResolver.unregisterContentObserver(observer)
    }

    fun scheduleImmediateScan() {
        WorkManager.getInstance(appContext).enqueue(
            OneTimeWorkRequestBuilder<MediaStoreSyncWorker>().build()
        )
    }

    fun schedulePeriodicFallbackSync() {
        val workRequest = PeriodicWorkRequestBuilder<MediaStoreSyncWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_SYNC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            workRequest
        )
    }

    private fun scheduleDebouncedScan() {
        pendingJob?.cancel()
        pendingJob = scope.launch {
            delay(2000)
            runCatching { mediaRepository.fullRescanFromMediaStore() }
        }
    }
}


