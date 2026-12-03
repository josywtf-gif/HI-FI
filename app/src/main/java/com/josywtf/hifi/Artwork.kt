package com.josywtf.hifi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.AtomicFile
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class ArtworkRef(val uri: Uri, val version: String = "")

/** One bounded memory/disk cache, independent of the playback service and media queue. */
private object ArtworkCache {
    private const val DISK_LIMIT = 96L * 1024 * 1024
    private const val MAX_EDGE = 768
    private data class Entry(val bitmap: Bitmap?)
    private val memory = object : LruCache<String, Entry>(24 * 1024) {
        override fun sizeOf(key: String, value: Entry): Int =
            (value.bitmap?.allocationByteCount?.div(1024) ?: 1).coerceAtLeast(1)
    }
    private val lock = Mutex()
    private var writes = 0

    suspend fun load(context: Context, ref: ArtworkRef, large: Boolean): Bitmap? =
        withContext(Dispatchers.IO) {
            val key = MessageDigest.getInstance("SHA-256")
                .digest((ref.uri.toString() + "|" + ref.version).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it.toInt() and 255) }
            val memoryKey = key + if (large) "-large" else "-small"
            memory.get(memoryKey)?.let { return@withContext it.bitmap }
            lock.withLock {
                memory.get(memoryKey)?.let { return@withLock it.bitmap }
                val dir = File(context.cacheDir, "embedded-art-v1").apply { mkdirs() }
                val file = File(dir, key)
                val options = BitmapFactory.Options().apply { inSampleSize = if (large) 1 else 4 }
                if (file.isFile) {
                    if (file.length() == 0L) {
                        file.setLastModified(System.currentTimeMillis())
                        memory.put(memoryKey, Entry(null))
                        return@withLock null
                    }
                    val cached = BitmapFactory.decodeFile(file.path, options)
                    if (cached != null) {
                        file.setLastModified(System.currentTimeMillis())
                        memory.put(memoryKey, Entry(cached))
                        return@withLock cached
                    }
                    file.delete()
                }
                // Failed reads are not persisted as missing artwork; the user may regain access.
                val picture = try {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, ref.uri)
                        retriever.embeddedPicture
                    } finally { runCatching { retriever.release() } }
                } catch (_: Exception) { return@withLock null }
                val full = picture?.let { bytes ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val edge = maxOf(bounds.outWidth, bounds.outHeight)
                    if (edge <= 0) null else {
                        var sample = 1
                        while (edge / sample > MAX_EDGE * 2) sample *= 2
                        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                            BitmapFactory.Options().apply { inSampleSize = sample })
                        decoded?.let { resize(it, MAX_EDGE) }
                    }
                }
                val atomic = AtomicFile(file)
                runCatching {
                    val output = atomic.startWrite()
                    try {
                        if (full != null && !full.compress(Bitmap.CompressFormat.PNG, 100, output))
                            error("Artwork encoding failed")
                        atomic.finishWrite(output)
                    } catch (e: Exception) {
                        atomic.failWrite(output)
                        throw e
                    }
                    if (writes++ % 16 == 0) trim(dir)
                }
                val small = if (full != null && !large) resize(full, MAX_EDGE / 4) else full
                memory.put(memoryKey, Entry(small))
                if (full == null) memory.put(key + if (large) "-small" else "-large", Entry(null))
                small
            }
        }

    private fun resize(bitmap: Bitmap, edge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= edge) return bitmap
        val ratio = edge.toFloat() / longest
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
    }

    private fun trim(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() } ?: return
        var size = files.sumOf { it.length() }
        var count = files.size
        for (file in files) {
            if (size <= DISK_LIMIT && count <= 4000) break
            val bytes = file.length()
            if (file.delete()) { size -= bytes; count-- }
        }
    }
}

@Composable
fun TrackArtwork(ref: ArtworkRef?, modifier: Modifier = Modifier, large: Boolean = false) {
    val context = LocalContext.current.applicationContext
    key(ref, large) {
        var bitmap by remember { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(context, ref, large) {
            bitmap = ref?.let { ArtworkCache.load(context, it, large) }
        }
        Box(modifier.clip(if (large) PlayerShape else GroupShape).background(HifiColors.Artwork),
            contentAlignment = Alignment.Center) {
            val image = bitmap
            if (image != null) Image(image.asImageBitmap(), contentDescription = "Обложка",
                modifier = Modifier.matchParentSize(), contentScale = ContentScale.Fit)
            else Text("♫", color = HifiColors.Accent,
                style = if (large) MaterialTheme.typography.displayLarge else MaterialTheme.typography.titleLarge)
        }
    }
}
