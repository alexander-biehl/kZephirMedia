package com.alexbiehl.kzephirmedia.data

import android.content.ContentUris
import android.content.ContentResolver
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class MediaRepository(
    private val contentResolver: ContentResolver,
    private val mediaDao: MediaDao,
    private val syncStateDao: SyncStateDao,
    private val customPlaylistDao: CustomPlaylistDao
) {
    companion object {
        const val LAST_FULL_SCAN_KEY = "last_full_scan_epoch_ms"
        const val LAST_INDEXED_MODIFIED_SEC_KEY = "last_indexed_modified_sec"
        private const val DELETE_BATCH_SIZE = 900
    }

    fun observeArtists(): Flow<List<ArtistSummary>> = mediaDao.observeArtists()

    fun observeAlbumsForArtist(artistId: Long): Flow<List<AlbumSummary>> =
        mediaDao.observeAlbumsForArtist(artistId)

    fun observeSongsForAlbum(albumId: Long): Flow<List<SongSummary>> =
        mediaDao.observeSongsForAlbum(albumId)

    fun observeGenres(): Flow<List<GenreSummary>> = mediaDao.observeGenres()

    fun observeSongsForGenre(genreName: String): Flow<List<SongSummary>> =
        mediaDao.observeSongsForGenre(genreName)

    fun observePlaylists(): Flow<List<PlaylistSummary>> = customPlaylistDao.observePlaylists()

    suspend fun getSongsForArtist(artistId: Long): List<SongSummary> = mediaDao.getSongsForArtist(artistId)

    suspend fun getSongsForAlbum(albumId: Long): List<SongSummary> = mediaDao.getSongsForAlbum(albumId)

    suspend fun getSongsForPlaylist(playlistId: Long): List<SongSummary> = customPlaylistDao.getSongsForPlaylist(playlistId)

    suspend fun getSongsForGenre(genreName: String): List<SongSummary> = mediaDao.getSongsForGenre(genreName)

    suspend fun getSongsByIds(songIds: List<Long>): List<SongSummary> = mediaDao.getSongsByIds(songIds)

    suspend fun getAllSongsSorted(): List<SongSummary> = mediaDao.getAllSongsSorted()

    suspend fun ensureSeedPlaylistIfNeeded() {
        if (mediaDao.getSongCount() == 0) return
        val playlists = observePlaylistsSnapshot()
        if (playlists.isNotEmpty()) return

        val now = System.currentTimeMillis()
        val playlistId = customPlaylistDao.insertPlaylist(
            CustomPlaylistEntity(name = "All Songs", createdAtEpochMs = now, updatedAtEpochMs = now)
        )
        val songs = mediaDao.getAllSongsSorted()
        customPlaylistDao.upsertPlaylistSongs(
            songs.mapIndexed { index, song ->
                CustomPlaylistSongEntity(playlistId = playlistId, songId = song.id, position = index)
            }
        )
    }

    private suspend fun observePlaylistsSnapshot(): List<PlaylistSummary> = observePlaylists().first()

    suspend fun createPlaylist(name: String): Long {
        val now = System.currentTimeMillis()
        return customPlaylistDao.insertPlaylist(
            CustomPlaylistEntity(name = name, createdAtEpochMs = now, updatedAtEpochMs = now)
        )
    }

    suspend fun replacePlaylistSongs(playlistId: Long, songIds: List<Long>) {
        customPlaylistDao.clearPlaylistSongs(playlistId)
        customPlaylistDao.upsertPlaylistSongs(
            songIds.distinct().mapIndexed { index, songId ->
                CustomPlaylistSongEntity(playlistId = playlistId, songId = songId, position = index)
            }
        )
        customPlaylistDao.touchPlaylist(playlistId, System.currentTimeMillis())
    }

    suspend fun fullRescanFromMediaStore() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val lastIndexedModifiedSec = syncStateDao.getValue(LAST_INDEXED_MODIFIED_SEC_KEY)?.toLongOrNull() ?: 0L
        var maxModifiedSec = lastIndexedModifiedSec

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val baseProjection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST_ID,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.DATE_ADDED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            baseProjection += MediaStore.Audio.Media.VOLUME_NAME
        }

        val projection = baseProjection.toTypedArray()

        val artists = linkedMapOf<Long, ArtistEntity>()
        val albums = linkedMapOf<Long, AlbumEntity>()
        val genres = linkedSetOf<String>()
        val songs = mutableListOf<SongEntity>()

        val selection = if (lastIndexedModifiedSec > 0) {
            "${MediaStore.Audio.Media.IS_MUSIC} = 1 AND ${MediaStore.Audio.Media.DATE_MODIFIED} >= ?"
        } else {
            "${MediaStore.Audio.Media.IS_MUSIC} = 1"
        }
        val selectionArgs = if (lastIndexedModifiedSec > 0) {
            arrayOf(lastIndexedModifiedSec.toString())
        } else {
            null
        }

        contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            "${MediaStore.Audio.Media.ARTIST} COLLATE NOCASE ASC, ${MediaStore.Audio.Media.ALBUM} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val trackColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val modifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val addedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val volumeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.VOLUME_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val title = cursor.getString(titleColumn).orEmpty().ifBlank { "Unknown title" }
                val artistId = cursor.getLong(artistIdColumn)
                val artist = cursor.getString(artistColumn).orEmpty().ifBlank { "Unknown artist" }
                val albumId = cursor.getLong(albumIdColumn)
                val album = cursor.getString(albumColumn).orEmpty().ifBlank { "Unknown album" }
                val duration = cursor.getLong(durationColumn)
                val trackNumber = cursor.getInt(trackColumn)
                val modified = cursor.getLong(modifiedColumn)
                val added = cursor.getLong(addedColumn)
                val volumeName = if (volumeColumn >= 0) {
                    cursor.getString(volumeColumn).orEmpty().ifBlank { "external" }
                } else {
                    "external"
                }
                maxModifiedSec = maxOf(maxModifiedSec, modified)

                val genreName = "Unknown genre"

                artists[artistId] = ArtistEntity(id = artistId, name = artist)
                albums[albumId] = AlbumEntity(id = albumId, artistId = artistId, title = album, year = 0)
                genres += genreName

                songs += SongEntity(
                    id = id,
                    title = title,
                    artistId = artistId,
                    artistName = artist,
                    albumId = albumId,
                    albumTitle = album,
                    genreName = genreName,
                    durationMs = duration,
                    trackNumber = trackNumber,
                    contentUri = ContentUris.withAppendedId(collection, id).toString(),
                    dateModifiedSec = modified,
                    dateAddedSec = added,
                    storageVolume = volumeName,
                    lastSeenSyncEpochMs = now
                )
            }
        }

        if (artists.isNotEmpty()) {
            mediaDao.upsertArtists(artists.values.toList())
        }
        if (albums.isNotEmpty()) {
            mediaDao.upsertAlbums(albums.values.toList())
        }
        if (genres.isNotEmpty()) {
            mediaDao.upsertGenres(genres.map { GenreEntity(name = it) })
        }
        if (songs.isNotEmpty()) {
            mediaDao.upsertSongs(songs)
        }

        reconcileRemovedSongs(collection)

        mediaDao.deleteOrphanAlbums()
        mediaDao.deleteOrphanArtists()
        mediaDao.deleteOrphanGenres()

        syncStateDao.upsert(SyncStateEntity(LAST_FULL_SCAN_KEY, now.toString()))
        syncStateDao.upsert(SyncStateEntity(LAST_INDEXED_MODIFIED_SEC_KEY, maxModifiedSec.toString()))
        ensureSeedPlaylistIfNeeded()
    }

    private suspend fun reconcileRemovedSongs(collection: android.net.Uri) {
        val currentIds = mutableSetOf<Long>()
        contentResolver.query(
            collection,
            arrayOf(MediaStore.Audio.Media._ID),
            "${MediaStore.Audio.Media.IS_MUSIC} = 1",
            null,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            while (cursor.moveToNext()) {
                currentIds += cursor.getLong(idColumn)
            }
        }

        val existingIds = mediaDao.getAllSongIds()
        if (existingIds.isEmpty()) return

        val toDelete = existingIds.filterNot { it in currentIds }
        if (toDelete.isEmpty()) return

        toDelete.chunked(DELETE_BATCH_SIZE).forEach { chunk ->
            mediaDao.deleteSongsByIds(chunk)
        }
    }

    suspend fun getLastFullScanEpochMs(): Long =
        syncStateDao.getValue(LAST_FULL_SCAN_KEY)?.toLongOrNull() ?: 0L
}



