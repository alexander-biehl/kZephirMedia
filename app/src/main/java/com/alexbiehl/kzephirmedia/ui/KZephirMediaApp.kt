package com.alexbiehl.kzephirmedia.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alexbiehl.kzephirmedia.AppContainer
import com.alexbiehl.kzephirmedia.data.AlbumSummary
import com.alexbiehl.kzephirmedia.data.ArtistSummary
import com.alexbiehl.kzephirmedia.data.GenreSummary
import com.alexbiehl.kzephirmedia.data.PlaylistSummary
import com.alexbiehl.kzephirmedia.data.QueueSong
import com.alexbiehl.kzephirmedia.playback.AddBehavior
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import kotlinx.coroutines.launch

private object AppRoute {
    const val Artists = "artists"
    const val Playlists = "playlists"
    const val Genres = "genres"
    const val Settings = "settings"
    const val ArtistAlbums = "artist/{artistId}/{artistName}"
    const val AlbumSongs = "album/{albumId}/{albumTitle}"
    const val GenreSongs = "genre/{genreName}"

    fun artistAlbums(artistId: Long, artistName: String): String = "artist/$artistId/${Uri.encode(artistName)}"
    fun albumSongs(albumId: Long, albumTitle: String): String = "album/$albumId/${Uri.encode(albumTitle)}"
    fun genreSongs(genreName: String): String = "genre/${Uri.encode(genreName)}"
}

private data class TopLevelItem(val route: String, val label: String)

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KZephirMediaApp(container: AppContainer) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val queue by container.queueRepository.observeQueueSongs().collectAsStateWithLifecycle(initialValue = emptyList())
    val artists by container.mediaRepository.observeArtists().collectAsStateWithLifecycle(initialValue = emptyList())
    val playlists by container.mediaRepository.observePlaylists().collectAsStateWithLifecycle(initialValue = emptyList())
    val genres by container.mediaRepository.observeGenres().collectAsStateWithLifecycle(initialValue = emptyList())

    var showQueueSheet by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var pendingSongIds by remember { mutableStateOf<List<Long>>(emptyList()) }

    val topLevelItems = listOf(
        TopLevelItem(AppRoute.Artists, "Artists"),
        TopLevelItem(AppRoute.Playlists, "Playlists"),
        TopLevelItem(AppRoute.Genres, "Genres")
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val title = when (currentDestination?.route) {
        AppRoute.Artists -> "Artists"
        AppRoute.Playlists -> "Playlists"
        AppRoute.Genres -> "Genres"
        AppRoute.Settings -> "Settings"
        AppRoute.ArtistAlbums -> Uri.decode(backStackEntry?.arguments?.getString("artistName").orEmpty())
        AppRoute.AlbumSongs -> Uri.decode(backStackEntry?.arguments?.getString("albumTitle").orEmpty())
        AppRoute.GenreSongs -> Uri.decode(backStackEntry?.arguments?.getString("genreName").orEmpty())
        else -> "kZephirMedia"
    }

    if (pendingSongIds.isNotEmpty()) {
        AddBehaviorDialog(
            onDismiss = { pendingSongIds = emptyList() },
            onAppend = {
                val payload = pendingSongIds
                pendingSongIds = emptyList()
                scope.launch { container.playbackController.addSongs(payload, AddBehavior.APPEND) }
            },
            onPlayNext = {
                val payload = pendingSongIds
                pendingSongIds = emptyList()
                scope.launch { container.playbackController.addSongs(payload, AddBehavior.PLAY_NEXT) }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (currentDestination != null && !currentDestination.isTopLevel(topLevelItems.map { it.route })) {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    CastRouteButton()
                    IconButton(onClick = { showQueueSheet = true }) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Queue")
                    }
                    IconButton(onClick = { showOverflow = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                        DropdownMenuItem(
                            text = { Text("Rescan library") },
                            onClick = {
                                showOverflow = false
                                container.syncManager.scheduleImmediateScan()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            onClick = {
                                showOverflow = false
                                navController.navigate(AppRoute.Settings)
                            }
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                topLevelItems.forEach { item ->
                    val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        label = { Text(item.label) },
                        icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoute.Artists,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(AppRoute.Artists) {
                ArtistsScreen(
                    artists = artists,
                    onOpenArtist = { navController.navigate(AppRoute.artistAlbums(it.id, it.name)) }
                )
            }

            composable(
                route = AppRoute.ArtistAlbums,
                arguments = listOf(
                    navArgument("artistId") { type = NavType.LongType },
                    navArgument("artistName") { type = NavType.StringType }
                )
            ) { entry ->
                val artistId = entry.arguments?.getLong("artistId") ?: 0L
                val albums by container.mediaRepository.observeAlbumsForArtist(artistId)
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                ArtistAlbumsScreen(
                    albums = albums,
                    onOpenAlbum = { album ->
                        navController.navigate(AppRoute.albumSongs(album.id, album.title))
                    },
                    onAddAlbum = { album ->
                        scope.launch {
                            pendingSongIds = container.mediaRepository.getSongsForAlbum(album.id).map { it.id }
                        }
                    },
                    onAddArtist = {
                        scope.launch {
                            pendingSongIds = container.mediaRepository.getSongsForArtist(artistId).map { it.id }
                        }
                    }
                )
            }

            composable(
                route = AppRoute.AlbumSongs,
                arguments = listOf(
                    navArgument("albumId") { type = NavType.LongType },
                    navArgument("albumTitle") { type = NavType.StringType }
                )
            ) { entry ->
                val albumId = entry.arguments?.getLong("albumId") ?: 0L
                val albumTitle = Uri.decode(entry.arguments?.getString("albumTitle").orEmpty())
                val songs by container.mediaRepository.observeSongsForAlbum(albumId)
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                AlbumSongsScreen(
                    album = AlbumSummary(id = albumId, artistId = 0, title = albumTitle, year = 0, songCount = songs.size),
                    songs = songs,
                    onAddSong = { songId -> pendingSongIds = listOf(songId) }
                )
            }

            composable(AppRoute.Playlists) {
                PlaylistsScreen(
                    playlists = playlists,
                    onAddPlaylist = { playlist ->
                        scope.launch {
                            pendingSongIds = container.mediaRepository.getSongsForPlaylist(playlist.id).map { it.id }
                        }
                    },
                    onCreatePlaylist = {
                        scope.launch {
                            val id = container.mediaRepository.createPlaylist("Playlist ${System.currentTimeMillis()}")
                            val songs = container.mediaRepository.getAllSongsSorted().map { it.id }
                            container.mediaRepository.replacePlaylistSongs(id, songs)
                        }
                    }
                )
            }

            composable(AppRoute.Genres) {
                GenresScreen(
                    genres = genres,
                    onOpenGenre = { navController.navigate(AppRoute.genreSongs(it.name)) }
                )
            }

            composable(
                route = AppRoute.GenreSongs,
                arguments = listOf(navArgument("genreName") { type = NavType.StringType })
            ) { entry ->
                val genreName = Uri.decode(entry.arguments?.getString("genreName").orEmpty())
                val songs by container.mediaRepository.observeSongsForGenre(genreName)
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                GenreSongsScreen(
                    genre = GenreSummary(genreName, songs.size),
                    songs = songs,
                    onAddSong = { songId -> pendingSongIds = listOf(songId) }
                )
            }

            composable(AppRoute.Settings) {
                SettingsScreen(onRescanNow = { container.syncManager.scheduleImmediateScan() })
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            QueueSheet(
                queue = queue,
                onRemove = { queueItemId ->
                    scope.launch { container.playbackController.removeQueueItem(queueItemId) }
                },
                onPlay = { scope.launch { container.playbackController.play() } },
                onPause = { scope.launch { container.playbackController.pause() } }
            )
        }
    }
}

private fun NavDestination.isTopLevel(routes: List<String>): Boolean {
    return hierarchy.any { it.route in routes }
}

@Composable
private fun ArtistsScreen(artists: List<ArtistSummary>, onOpenArtist: (ArtistSummary) -> Unit) {
    LazyColumn {
        items(artists, key = { it.id }) { artist ->
            ListItem(
                headlineContent = { Text(artist.name) },
                supportingContent = { Text("${artist.albumCount} albums • ${artist.songCount} songs") },
                modifier = Modifier.clickable { onOpenArtist(artist) }
            )
        }
    }
}

@Composable
private fun ArtistAlbumsScreen(
    albums: List<AlbumSummary>,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onAddAlbum: (AlbumSummary) -> Unit,
    onAddArtist: () -> Unit
) {
    LazyColumn {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onAddArtist) { Text("Add artist to queue") }
            }
        }
        items(albums, key = { it.id }) { album ->
            ListItem(
                headlineContent = { Text(album.title) },
                supportingContent = { Text("${album.songCount} songs") },
                trailingContent = { TextButton(onClick = { onAddAlbum(album) }) { Text("Add") } },
                modifier = Modifier.clickable { onOpenAlbum(album) }
            )
        }
    }
}

@Composable
private fun AlbumSongsScreen(album: AlbumSummary, songs: List<com.alexbiehl.kzephirmedia.data.SongSummary>, onAddSong: (Long) -> Unit) {
    LazyColumn {
        items(songs, key = { it.id }) { song ->
            ListItem(
                headlineContent = { Text(song.title) },
                supportingContent = { Text(song.artistName) },
                trailingContent = { TextButton(onClick = { onAddSong(song.id) }) { Text("Add") } }
            )
        }
    }
}

@Composable
private fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    onAddPlaylist: (PlaylistSummary) -> Unit,
    onCreatePlaylist: () -> Unit
) {
    LazyColumn {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onCreatePlaylist) { Text("Create playlist") }
            }
        }
        items(playlists, key = { it.id }) { playlist ->
            ListItem(
                headlineContent = { Text(playlist.name) },
                supportingContent = { Text("${playlist.songCount} songs") },
                trailingContent = { TextButton(onClick = { onAddPlaylist(playlist) }) { Text("Add") } }
            )
        }
    }
}

@Composable
private fun GenresScreen(genres: List<GenreSummary>, onOpenGenre: (GenreSummary) -> Unit) {
    LazyColumn {
        items(genres, key = { it.name }) { genre ->
            ListItem(
                headlineContent = { Text(genre.name) },
                supportingContent = { Text("${genre.songCount} songs") },
                modifier = Modifier.clickable { onOpenGenre(genre) }
            )
        }
    }
}

@Composable
private fun GenreSongsScreen(genre: GenreSummary, songs: List<com.alexbiehl.kzephirmedia.data.SongSummary>, onAddSong: (Long) -> Unit) {
    LazyColumn {
        items(songs, key = { it.id }) { song ->
            ListItem(
                headlineContent = { Text(song.title) },
                supportingContent = { Text(song.artistName) },
                trailingContent = { TextButton(onClick = { onAddSong(song.id) }) { Text("Add") } }
            )
        }
    }
}

@Composable
private fun QueueSheet(
    queue: List<QueueSong>,
    onRemove: (Long) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onPlay) { Text("Play") }
            TextButton(onClick = onPause) { Text("Pause") }
        }
        LazyColumn {
            items(queue, key = { it.queueItemId }) { item ->
                ListItem(
                    headlineContent = { Text(item.song.title) },
                    supportingContent = { Text(item.song.artistName) },
                    trailingContent = {
                        TextButton(onClick = { onRemove(item.queueItemId) }) {
                            Text("Remove")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen(onRescanNow: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Library settings", style = MaterialTheme.typography.titleMedium)
        Text("Metadata is cached in a local database and synced with MediaStore changes.")
        TextButton(onClick = onRescanNow) {
            Text("Run full rescan now")
        }
    }
}

@Composable
private fun AddBehaviorDialog(onDismiss: () -> Unit, onAppend: () -> Unit, onPlayNext: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to queue") },
        text = { Text("Choose how to insert these songs into the now playing queue.") },
        confirmButton = {
            TextButton(onClick = onPlayNext) {
                Text("Play next")
            }
        },
        dismissButton = {
            TextButton(onClick = onAppend) {
                Text("Append")
            }
        }
    )
}

@Composable
private fun CastRouteButton() {
    AndroidView(factory = { context ->
        val button = androidx.mediarouter.app.MediaRouteButton(context)
        runCatching {
            CastContext.getSharedInstance(context)
            CastButtonFactory.setUpMediaRouteButton(context, button)
        }
        button
    })
}



