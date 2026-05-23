package com.alexbiehl.kzephirmedia.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        ArtistEntity::class,
        AlbumEntity::class,
        GenreEntity::class,
        CustomPlaylistEntity::class,
        CustomPlaylistSongEntity::class,
        QueueItemEntity::class,
        SyncStateEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun customPlaylistDao(): CustomPlaylistDao
    abstract fun queueDao(): QueueDao
    abstract fun syncStateDao(): SyncStateDao
}



