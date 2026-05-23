# kZephirMedia

Backend-first local music player architecture using Media3, Room, WorkManager, Cast sender setup, and Android Auto-compatible MediaLibraryService browsing.

## Implemented in this iteration

- Media3 playback service using `MediaLibraryService` (`LocalMusicService`)
- Persistent library metadata cache in Room (`songs`, `artists`, `albums`, `genres`)
- App-managed custom playlists and persistent now-playing queue tables
- Queue add behavior selection (`Append` vs `Play next`)
- Queue item removal for ad-hoc now playing queue
- MediaStore scan + sync orchestration:
  - startup trigger
  - content observer trigger
  - periodic WorkManager fallback
  - manual full rescan (settings + overflow)
  - incremental upsert by `DATE_MODIFIED`
  - stale-song reconciliation for removals
- Compose shell with top-level `Artists`, `Playlists`, `Genres`
- Queue accessible globally via modal bottom sheet
- Cast sender button integration scaffold and Cast options provider
- Android Auto media app descriptor and browsable tree support in the media service

## Key files

- `app/src/main/java/com/alexbiehl/kzephirmedia/playback/LocalMusicService.kt`
- `app/src/main/java/com/alexbiehl/kzephirmedia/data/AppDatabase.kt`
- `app/src/main/java/com/alexbiehl/kzephirmedia/data/MediaRepository.kt`
- `app/src/main/java/com/alexbiehl/kzephirmedia/sync/MediaLibrarySyncManager.kt`
- `app/src/main/java/com/alexbiehl/kzephirmedia/ui/KZephirMediaApp.kt`

## Quick verify

```zsh
./gradlew :app:testDebugUnitTest
```

## Test Coverage

### Unit Tests
- `QueueMutationPlannerTest`: Validates queue insertion logic (append vs play-next behavior).

### Instrumentation Tests
- `NavigationAndQueueTest`: Queue planner behavior across edge cases (empty queue, invalid index, etc.).
- `AndroidAutoBrowseTreeTest`: Validates Android Auto media browse tree node patterns and hierarchy.

Run all tests:

```zsh
./gradlew :app:testDebugUnitTest :app:connectedAndroidTest
```

## Architecture Notes

### Data Layer
- **Entities**: Songs, Artists, Albums, Genres, CustomPlaylists, QueueItems, SyncState
- **Storage**: Room database with incremental sync watermarking (by `DATE_MODIFIED`)
- **Removal Reconciliation**: Periodic checks against live MediaStore to clean stale DB rows

### Media Session Layer
- `LocalMusicService`: Media3 `MediaLibraryService` with custom `ADD_SONGS` and `REMOVE_QUEUE_ITEM` commands
- Browse tree exposed to Android Auto and Cast receivers
- Persistent queue restored on each service startup

### Sync Layer
- Startup trigger on app launch
- Content observer triggers debounced scan on device media changes
- Periodic WorkManager fallback (12-hour interval)
- Manual rescan from settings + overflow menu
- Incremental upsert by `DATE_MODIFIED` watermark (`LAST_INDEXED_MODIFIED_SEC_KEY`)
- Deletion reconciliation for removed device media
- Orphan cleanup (artists/albums/genres not in any songs)

### UI Layer
- Compose-based screens with `navigation-compose` routing
- Top-level navigation: Artists → Albums → Songs, Genres → Songs, Playlists
- Global queue modal accessible from any screen
- Per-add behavior dialog (Append vs Play Next) shared across all queue insertion points
- Back button with proper hierarchy awareness

## Optional local checks

```zsh
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
```



