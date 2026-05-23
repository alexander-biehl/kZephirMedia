## Plan: Backend-First Media3 Music Player

Implement a backend-first architecture that establishes persistent local media indexing, playback/session services, queue persistence, and sync reliability before UI migration details. This reduces risk for large-library performance and ensures one stable source of truth for phone, Cast sender, and Android Auto. UI work then plugs into proven repositories and playback APIs, including a modal queue opened from top-level navigation and manual rescan access from both settings and library overflow.

### Steps
1. Upgrade core platform/deps in [`app/build.gradle.kts`](app/build.gradle.kts) and [`gradle/libs.versions.toml`](gradle/libs.versions.toml) to `minSdk 28`, Compose, `media3`, Room, WorkManager, Cast, Auto.
2. Define persistent domain/data layer in [`app/src/main/java/com/alexbiehl/kzephirmedia/data/`](app/src/main/java/com/alexbiehl/kzephirmedia/data/) with `SongEntity`, `ArtistEntity`, `AlbumEntity`, `GenreEntity`, `CustomPlaylistEntity`, `QueueItemEntity`.
3. Implement MediaStore ingestion and delta sync in [`app/src/main/java/com/alexbiehl/kzephirmedia/sync/`](app/src/main/java/com/alexbiehl/kzephirmedia/sync/) using startup scan, observers, periodic reconciliation, and full rescan command.
4. Build playback/session backend in [`app/src/main/java/com/alexbiehl/kzephirmedia/playback/`](app/src/main/java/com/alexbiehl/kzephirmedia/playback/) with `MediaSessionService`, `ExoPlayer`, persistent queue restore, per-add `AddBehaviorDialog` modes.
5. Wire platform integration in [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml) and [`app/src/main/res/xml/`](app/src/main/res/xml/) for permissions, foreground service notification, Cast sender metadata, Android Auto browse service.
6. Migrate UI/navigation in [`app/src/main/java/com/alexbiehl/kzephirmedia/ui/`](app/src/main/java/com/alexbiehl/kzephirmedia/ui/) to Compose `Artists`, `Playlists`, `Genres`, with navigation-item entry opening modal `NowPlayingQueueSheet`.

### Further Considerations
1. Draft API contract first for queue mutations: `append`, `playNext`, `removeOne`, `enqueueAlbum`, `enqueueArtist`, `enqueuePlaylist`.
2. Confirm Cast-first fallback behavior when session drops: continue local playback or pause and await user choice.
3. Draft for review: should custom playlists support reordering at v1 or defer to a follow-up iteration?
