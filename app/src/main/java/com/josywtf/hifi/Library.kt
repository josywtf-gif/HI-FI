package com.josywtf.hifi

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class Track(val uri: Uri, val title: String, val artist: String, val album: String, val duration: Long,
    val folder: String, val genre: String, val artworkVersion: String = "") {
    val artwork: ArtworkRef get() = ArtworkRef(uri, artworkVersion)
    fun mediaItem(): MediaItem = MediaItem.Builder().setUri(uri).setMediaId(uri.toString())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).build())
        .build()
}

fun folderLabel(uri: Uri): String = runCatching {
    DocumentsContract.getTreeDocumentId(uri).substringAfter(':').ifBlank { DocumentsContract.getTreeDocumentId(uri) }
}.getOrDefault(uri.lastPathSegment ?: "Папка")

private val audioExtensions = setOf("mp3", "flac", "wav", "ogg", "opus", "m4a", "aac", "alac", "aiff", "aif", "wma", "ape", "dsf", "dff", "mka", "amr")

suspend fun scanLibrary(context: Context, folders: Set<Uri>): List<Track> = withContext(Dispatchers.IO) {
    val result = linkedMapOf<String, Track>()
    val visited = hashSetOf<String>()
    val resolver = context.contentResolver
    val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED, DocumentsContract.Document.COLUMN_SIZE)
    for (tree in folders.sortedBy { it.toString() }) {
        val pending = ArrayDeque<Pair<String, String>>()
        pending.add(DocumentsContract.getTreeDocumentId(tree) to folderLabel(tree))
        while (pending.isNotEmpty()) {
            ensureActive()
            val (id, folder) = pending.removeFirst()
            if (!visited.add(tree.authority + "|" + id)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
            val files = mutableListOf<Pair<Triple<String, String, String>, String>>()
            val cursor = resolver.query(children, columns, null, null, null)
                ?: error("Папка недоступна")
            cursor.use {
                while (it.moveToNext()) {
                    ensureActive()
                    val modified = it.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    val size = it.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val version = listOf(modified, size).joinToString(":") { index ->
                        if (index >= 0 && !it.isNull(index)) it.getLong(index).toString() else ""
                    }
                    files.add(Triple(it.getString(0), it.getString(1) ?: "Без названия", it.getString(2) ?: "") to version)
                }
            }
            for ((file, version) in files) {
                val (child, name, mime) = file
                ensureActive()
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    pending.add(child to "$folder/$name")
                } else if (mime.startsWith("audio/") || name.substringAfterLast('.', "").lowercase() in audioExtensions) {
                    val key = tree.authority + "|" + child
                    if (result.containsKey(key)) continue
                    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, child)
                    result[key] = readTrack(context, uri, name, folder).copy(artworkVersion = version)
                }
            }
        }
    }
    result.values.sortedBy { it.title.lowercase() }
}

private fun readTrack(context: Context, uri: Uri, name: String, folder: String): Track {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        fun tag(key: Int, fallback: String) = retriever.extractMetadata(key)
            ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: fallback
        return Track(uri, tag(MediaMetadataRetriever.METADATA_KEY_TITLE, name.substringBeforeLast('.')),
            tag(MediaMetadataRetriever.METADATA_KEY_ARTIST, "Неизвестный исполнитель"),
            tag(MediaMetadataRetriever.METADATA_KEY_ALBUM, "Без альбома"),
            tag(MediaMetadataRetriever.METADATA_KEY_DURATION, "0").toLongOrNull() ?: 0L,
            folder, tag(MediaMetadataRetriever.METADATA_KEY_GENRE, "Без жанра"))
    } catch (_: Exception) {
        return Track(uri, name.substringBeforeLast('.'), "Неизвестный исполнитель", "Без альбома", 0, folder, "Без жанра")
    } finally { runCatching { retriever.release() } }
}

fun timeLabel(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
    else "%d:%02d".format(s / 60, s % 60)
}
