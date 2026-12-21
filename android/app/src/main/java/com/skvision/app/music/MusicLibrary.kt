package com.skvision.app.music

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: String,
    val albumId: Long,
    val path: String,
    val size: Long
)

object MusicLibrary {
    @Volatile private var cache: List<Track> = emptyList()
    @Volatile private var lastScan: Long = 0

    fun scan(context: Context, force: Boolean = false): List<Track> {
        val now = System.currentTimeMillis()
        if (!force && cache.isNotEmpty() && now - lastScan < 30_000) return cache
        val list = ArrayList<Track>()
        try {
            val collection: Uri =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.SIZE
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC}!=0"
            context.contentResolver.query(
                collection, projection, selection, null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { c: Cursor ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val iData = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                val iSize = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val title = c.getString(iTitle) ?: "Unknown"
                    val artist = c.getString(iArtist) ?: "Unknown"
                    val album = c.getString(iAlbum) ?: "Unknown"
                    val dur = c.getLong(iDur).coerceAtLeast(0)
                    val albumId = c.getLong(iAlbumId)
                    val path = if (iData >= 0) (c.getString(iData) ?: "") else ""
                    val size = if (iSize >= 0) c.getLong(iSize) else 0L
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
                    ).toString()
                    list.add(Track(id, title, artist, album, dur, uri, albumId, path, size))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        cache = list
        lastScan = now
        return list
    }

    fun tracksJson(context: Context, force: Boolean = false): String {
        val arr = JSONArray()
        scan(context, force).forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("artist", t.artist)
                put("album", t.album)
                put("duration", t.durationMs)
                put("uri", t.uri)
                put("albumId", t.albumId)
                put("path", t.path)
                put("size", t.size)
            })
        }
        return arr.toString()
    }

    fun findById(context: Context, id: Long): Track? =
        scan(context).firstOrNull { it.id == id }

    fun albumArtUri(albumId: Long): String {
        if (albumId <= 0) return ""
        return ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"), albumId
        ).toString()
    }
}
