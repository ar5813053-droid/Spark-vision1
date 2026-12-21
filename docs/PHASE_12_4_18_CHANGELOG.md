# Phase 12.4.18 — Spark File Manager & Spark Music

## Spark Music
- Portrait spatial window (360×640)
- MediaStore library scan (tracks/albums/artists/favorites/recent/playlists)
- Native MusicPlaybackService (MediaPlayer + MediaSession + foreground notification)
- Play/pause/next/prev/seek/shuffle/repeat, queue, background playback
- Mini player + Now Playing screen
- Shared global service across workspaces

## File Manager
- Spatial window with Home/Downloads/Music/Pictures/Docs
- List, navigate, mkdir, search
- Open audio → Spark Music
- Scoped storage respectful (no root)

## Integration
- App Bar + Library entries
- WPM managed panels (`panel_music`, `panel_files`)
- Closing music does not stop playback

## Permissions
READ_MEDIA_AUDIO, READ_EXTERNAL_STORAGE (≤32), FOREGROUND_SERVICE_MEDIA_PLAYBACK
