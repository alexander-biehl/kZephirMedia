package com.alexbiehl.kzephirmedia.data

data class ArtistSummary(
    val id: Long,
    val name: String,
    val albumCount: Int,
    val songCount: Int
)

data class AlbumSummary(
    val id: Long,
    val artistId: Long,
    val title: String,
    val year: Int,
    val songCount: Int
)

data class GenreSummary(
    val name: String,
    val songCount: Int
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val songCount: Int
)

data class SongSummary(
    val id: Long,
    val title: String,
    val artistName: String,
    val albumTitle: String,
    val durationMs: Long,
    val contentUri: String
)

data class QueueSong(
    val queueItemId: Long,
    val position: Int,
    val song: SongSummary
)

