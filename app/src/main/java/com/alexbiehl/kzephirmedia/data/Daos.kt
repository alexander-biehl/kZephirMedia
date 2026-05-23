package com.alexbiehl.kzephirmedia.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtists(artists: List<ArtistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlbums(albums: List<AlbumEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGenres(genres: List<GenreEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongs(songs: List<SongEntity>)

    @Query("DELETE FROM songs")
    suspend fun clearSongs()

    @Query("DELETE FROM artists")
    suspend fun clearArtists()

    @Query("DELETE FROM albums")
    suspend fun clearAlbums()

    @Query("DELETE FROM genres")
    suspend fun clearGenres()

    @Transaction
    suspend fun replaceLibrary(
        artists: List<ArtistEntity>,
        albums: List<AlbumEntity>,
        genres: List<GenreEntity>,
        songs: List<SongEntity>
    ) {
        clearSongs()
        clearAlbums()
        clearArtists()
        clearGenres()
        upsertArtists(artists)
        upsertAlbums(albums)
        upsertGenres(genres)
        upsertSongs(songs)
    }

    @Query(
        """
        SELECT a.id, a.name,
        (SELECT COUNT(DISTINCT al.id) FROM albums al WHERE al.artistId = a.id) AS albumCount,
        (SELECT COUNT(*) FROM songs s WHERE s.artistId = a.id) AS songCount
        FROM artists a
        ORDER BY a.name COLLATE NOCASE
        """
    )
    fun observeArtists(): Flow<List<ArtistSummary>>

    @Query(
        """
        SELECT al.id, al.artistId, al.title, al.year,
        (SELECT COUNT(*) FROM songs s WHERE s.albumId = al.id) AS songCount
        FROM albums al
        WHERE al.artistId = :artistId
        ORDER BY al.title COLLATE NOCASE
        """
    )
    fun observeAlbumsForArtist(artistId: Long): Flow<List<AlbumSummary>>

    @Query(
        """
        SELECT id, title, artistName, albumTitle, durationMs, contentUri
        FROM songs
        WHERE albumId = :albumId
        ORDER BY trackNumber ASC, title COLLATE NOCASE
        """
    )
    fun observeSongsForAlbum(albumId: Long): Flow<List<SongSummary>>

    @Query(
        """
        SELECT name,
        (SELECT COUNT(*) FROM songs s WHERE s.genreName = g.name) AS songCount
        FROM genres g
        ORDER BY name COLLATE NOCASE
        """
    )
    fun observeGenres(): Flow<List<GenreSummary>>

    @Query(
        """
        SELECT id, title, artistName, albumTitle, durationMs, contentUri
        FROM songs
        WHERE genreName = :genreName
        ORDER BY artistName COLLATE NOCASE, albumTitle COLLATE NOCASE, trackNumber ASC
        """
    )
    fun observeSongsForGenre(genreName: String): Flow<List<SongSummary>>

    @Query(
        """
        SELECT id, title, artistName, albumTitle, durationMs, contentUri
        FROM songs
        WHERE genreName = :genreName
        ORDER BY artistName COLLATE NOCASE, albumTitle COLLATE NOCASE, trackNumber ASC
        """
    )
    suspend fun getSongsForGenre(genreName: String): List<SongSummary>

    @Query(
        """
        SELECT id, title, artistName, albumTitle, durationMs, contentUri
        FROM songs
        WHERE artistId = :artistId
        ORDER BY albumTitle COLLATE NOCASE, trackNumber ASC
        """
    )
    suspend fun getSongsForArtist(artistId: Long): List<SongSummary>

    @Query(
        """
        SELECT id, title, artistName, albumTitle, durationMs, contentUri
        FROM songs
        WHERE albumId = :albumId
        ORDER BY trackNumber ASC, title COLLATE NOCASE
        """
    )
    suspend fun getSongsForAlbum(albumId: Long): List<SongSummary>

    @Query(
        """
        SELECT id, title, artistName, albumTitle, durationMs, contentUri
        FROM songs
        WHERE id IN (:songIds)
        ORDER BY title COLLATE NOCASE
        """
    )
    suspend fun getSongsByIds(songIds: List<Long>): List<SongSummary>

    @Query(
        """
        SELECT id, title, artistName, albumTitle, durationMs, contentUri
        FROM songs
        ORDER BY artistName COLLATE NOCASE, albumTitle COLLATE NOCASE, trackNumber ASC
        """
    )
    suspend fun getAllSongsSorted(): List<SongSummary>

    @Query("SELECT COUNT(*) FROM songs")
    suspend fun getSongCount(): Int

    @Query("SELECT id FROM songs")
    suspend fun getAllSongIds(): List<Long>

    @Query("DELETE FROM songs WHERE id IN (:songIds)")
    suspend fun deleteSongsByIds(songIds: List<Long>)

    @Query("DELETE FROM artists WHERE id NOT IN (SELECT DISTINCT artistId FROM songs)")
    suspend fun deleteOrphanArtists()

    @Query("DELETE FROM albums WHERE id NOT IN (SELECT DISTINCT albumId FROM songs)")
    suspend fun deleteOrphanAlbums()

    @Query("DELETE FROM genres WHERE name NOT IN (SELECT DISTINCT genreName FROM songs)")
    suspend fun deleteOrphanGenres()
}

@Dao
interface CustomPlaylistDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: CustomPlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistSongs(items: List<CustomPlaylistSongEntity>)

    @Query("DELETE FROM custom_playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearPlaylistSongs(playlistId: Long)

    @Query("UPDATE custom_playlists SET updatedAtEpochMs = :updatedAt WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, updatedAt: Long)

    @Query(
        """
        SELECT p.id, p.name,
        (SELECT COUNT(*) FROM custom_playlist_songs cps WHERE cps.playlistId = p.id) AS songCount
        FROM custom_playlists p
        ORDER BY p.name COLLATE NOCASE
        """
    )
    fun observePlaylists(): Flow<List<PlaylistSummary>>

    @Query(
        """
        SELECT s.id, s.title, s.artistName, s.albumTitle, s.durationMs, s.contentUri
        FROM custom_playlist_songs cps
        JOIN songs s ON s.id = cps.songId
        WHERE cps.playlistId = :playlistId
        ORDER BY cps.position ASC
        """
    )
    suspend fun getSongsForPlaylist(playlistId: Long): List<SongSummary>

    @Query("SELECT songId FROM custom_playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getSongIdsForPlaylist(playlistId: Long): List<Long>
}

@Dao
interface QueueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueueItems(items: List<QueueItemEntity>)

    @Query("DELETE FROM queue_items")
    suspend fun clearQueue()

    @Query("DELETE FROM queue_items WHERE id = :queueItemId")
    suspend fun removeQueueItem(queueItemId: Long)

    @Query("SELECT * FROM queue_items ORDER BY position ASC")
    suspend fun getQueueItems(): List<QueueItemEntity>

    @Query(
        """
        SELECT q.id AS queueItemId, q.position,
               s.id, s.title, s.artistName, s.albumTitle, s.durationMs, s.contentUri
        FROM queue_items q
        JOIN songs s ON s.id = q.songId
        ORDER BY q.position ASC
        """
    )
    fun observeQueueSongsRaw(): Flow<List<QueueWithSongRow>>

    @Query(
        """
        SELECT q.id AS queueItemId, q.position,
               s.id, s.title, s.artistName, s.albumTitle, s.durationMs, s.contentUri
        FROM queue_items q
        JOIN songs s ON s.id = q.songId
        ORDER BY q.position ASC
        """
    )
    suspend fun getQueueSongsRaw(): List<QueueWithSongRow>
}

@Dao
interface SyncStateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: SyncStateEntity)

    @Query("SELECT value FROM sync_state WHERE `key` = :key")
    suspend fun getValue(key: String): String?
}

data class QueueWithSongRow(
    val queueItemId: Long,
    val position: Int,
    val id: Long,
    val title: String,
    val artistName: String,
    val albumTitle: String,
    val durationMs: Long,
    val contentUri: String
)



