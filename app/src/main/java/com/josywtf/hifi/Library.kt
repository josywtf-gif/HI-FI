package com.josywtf.hifi

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Track(val uri: Uri, val title: String, val artist: String, val album: String, val duration: Long) {
    fun mediaItem(): MediaItem = MediaItem.Builder().setUri(uri).setMediaId(uri.toString())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).build())
        .build()
}

suspend fun scanLibrary(context: Context): List<Track> = withContext(Dispatchers.IO) {
    val result = mutableListOf<Track>()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val columns = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION)
    context.contentResolver.query(collection, columns,
        MediaStore.Audio.Media.IS_MUSIC + " != 0", null,
        MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC")?.use { cursor ->
        while (cursor.moveToNext()) {
            result += Track(ContentUris.withAppendedId(collection, cursor.getLong(0)),
                cursor.getString(1)?.takeIf { it.isNotBlank() } ?: "Без названия",
                cursor.getString(2)?.takeUnless { it.isBlank() || it == "<unknown>" } ?: "Неизвестный исполнитель",
                cursor.getString(3)?.takeUnless { it.isBlank() || it == "<unknown>" } ?: "Без альбома",
                cursor.getLong(4))
        }
    }
    result
}

fun timeLabel(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
    else "%d:%02d".format(s / 60, s % 60)
}
