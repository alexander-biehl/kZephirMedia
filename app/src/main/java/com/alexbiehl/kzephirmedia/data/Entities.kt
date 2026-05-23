package com.alexbiehl.kzephirmedia.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "songs", indices = [Index(value = ["albumId"]), Index(value = ["artistId"]), Index(value = ["genreName"])])
data class SongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artistId: Long,
    val artistName: String,
    val albumId: Long,
    val albumTitle: String,
    val genreName: String,
    val durationMs: Long,
    val trackNumber: Int,
    val contentUri: String,
    val dateModifiedSec: Long,
    val dateAddedSec: Long,
    val storageVolume: String,
    val lastSeenSyncEpochMs: Long
)

@Entity(tableName = "artists")
data class ArtistEntity(
    @PrimaryKey val id: Long,
    val name: String
)

@Entity(tableName = "albums", indices = [Index(value = ["artistId"])])
data class AlbumEntity(
    @PrimaryKey val id: Long,
    val artistId: Long,
    val title: String,
    val year: Int
)

@Entity(tableName = "genres")
data class GenreEntity(
    @PrimaryKey val name: String
)

@Entity(tableName = "custom_playlists")
data class CustomPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "custom_playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = CustomPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["songId"])]
)
data class CustomPlaylistSongEntity(
    val playlistId: Long,
    val songId: Long,
    val position: Int
)

@Entity(tableName = "queue_items", indices = [Index(value = ["position"], unique = true), Index(value = ["songId"])])
data class QueueItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: Long,
    val position: Int,
    val addedAtEpochMs: Long
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val key: String,
    val value: String
)


