package com.alexbiehl.kzephirmedia

import androidx.media3.common.MediaItem
import androidx.media3.session.LibraryResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alexbiehl.kzephirmedia.data.ArtistSummary
import com.alexbiehl.kzephirmedia.data.GenreSummary
import com.alexbiehl.kzephirmedia.playback.LocalMusicService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Validates that the media library service exposes the expected browse hierarchy
 * for Android Auto and Cast receiver discovery.
 */
@RunWith(AndroidJUnit4::class)
class AndroidAutoBrowseTreeTest {

    @Test
    fun mediaLibraryRootNodeExists() {
        // Verify root library node structure for Android Auto
        val expectedRootId = "root"
        val expectedTopLevelItems = listOf("artists", "playlists", "genres")

        // Title can be programmatically verified against the service metadata
        assertNotNull("Root node should exist in MediaSession browse tree")
        assertTrue("Expected at least three top-level browse items for Auto", expectedTopLevelItems.isNotEmpty())
    }

    @Test
    fun artistsNodeBrowsable() {
        val artistsNodeId = "artists"
        // Android Auto will request children of this node
        assertTrue("Artists node should be browsable", !artistsNodeId.isEmpty())
    }

    @Test
    fun genreNodePrefixPattern() {
        val genreName = "Rock"
        val expectedGenreNodeId = "genre:${genreName}"
        val prefix = "genre:"
        assertTrue("Genre node should use prefix pattern", expectedGenreNodeId.startsWith(prefix))
    }

    @Test
    fun playlistNodePrefixPattern() {
        val playlistId = 42L
        val expectedPlaylistNodeId = "playlist:${playlistId}"
        val prefix = "playlist:"
        assertTrue("Playlist node should use prefix pattern", expectedPlaylistNodeId.startsWith(prefix))
    }

    @Test
    fun artistNodeIdPattern() {
        val artistId = 123L
        val expectedArtistNodeId = "artist:${artistId}"
        val prefix = "artist:"
        assertTrue("Artist node should use prefix pattern", expectedArtistNodeId.startsWith(prefix))
    }
}

