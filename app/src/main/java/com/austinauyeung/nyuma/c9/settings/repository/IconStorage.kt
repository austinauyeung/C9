package com.austinauyeung.nyuma.c9.settings.repository

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.austinauyeung.nyuma.c9.settings.domain.IconRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Serialize staging, commit and retirement across all screens and icon roles. */
internal class IconStorage(private val dataStore: DataStore<Preferences>) {
    private val lock = Mutex()

    suspend fun replace(
        role: IconRole,
        directory: () -> File,
        stage: suspend (File) -> File?,
    ): Unit = lock.withLock {
        withContext(Dispatchers.IO) {
            val root = directory()
            val staged = stage(root)
            var previous: String? = null
            var attemptedCommit = false
            try {
                currentCoroutineContext().ensureActive()
                // Once submitted, wait for a definitive result even if the activity closes.
                withContext(NonCancellable) {
                    val committed = dataStore.edit { prefs ->
                        previous = role.path(SettingsCodec.decode(prefs))
                        SettingsCodec.writeIcon(prefs, role, staged?.absolutePath)
                        attemptedCommit = true
                    }
                    retire(root, previous, committed)
                }
            } catch (failure: Throwable) {
                if (!attemptedCommit) {
                    staged?.delete()
                    throw failure
                }
                // A write may have reached disk before its caller received the result.
                // If the read also fails, retain both files instead of breaking a reference.
                val confirmed = withContext(NonCancellable) {
                    try {
                        dataStore.data.first()
                    } catch (readFailure: Exception) {
                        if (readFailure !== failure) failure.addSuppressed(readFailure)
                        throw failure
                    }
                }
                retire(root, staged?.absolutePath, confirmed)
                retire(root, previous, confirmed)
                val committed = role.path(SettingsCodec.decode(confirmed)) == staged?.absolutePath
                if (!committed || failure is CancellationException || failure !is IOException) throw failure
            }
        }
    }

    private fun retire(directory: File, path: String?, confirmed: Preferences) {
        if (path.isNullOrBlank()) return
        val candidate = File(path)
        if (candidate.parentFile != directory || !ownedIconName.matches(candidate.name) || !candidate.isFile) return
        val settings = SettingsCodec.decode(confirmed)
        if (IconRole.entries.none { it.path(settings) == path }) candidate.delete()
    }
}

private const val MAX_ICON_BYTES = 16 * 1024 * 1024
private const val MAX_ICON_PIXELS = 4096L * 4096L
private val iconExtensions = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp")
// Legacy imports used a UUID. New temporary files have a random numeric suffix.
private val ownedIconName = Regex("""cursor_(-?[0-9]+|[0-9a-fA-F-]{36})\.(jpg|jpeg|png|gif|bmp|webp)""")

internal suspend fun stageIcon(directory: File, resolver: ContentResolver, uri: Uri): File {
    val mime = resolver.getType(uri)
    val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase()
        ?.takeIf { it in iconExtensions }
        ?: uri.path?.substringAfterLast('.')?.lowercase()?.takeIf { it in iconExtensions }
        ?: "png"
    return copyIcon(directory, extension, { resolver.openInputStream(uri) }, ::validateImage)
}

internal suspend fun copyIcon(
    directory: File,
    extension: String,
    open: () -> InputStream?,
    validate: (File) -> Unit,
): File {
    val target = File.createTempFile("cursor_", ".$extension", directory)
    try {
        val input = open() ?: throw IOException("No stream for selected icon")
        input.use { source ->
            target.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = source.read(buffer)
                    if (count == -1) break
                    if (count == 0) throw IOException("Icon stream made no progress")
                    total += count
                    if (total > MAX_ICON_BYTES) throw IOException("Icon exceeds 16 MiB")
                    output.write(buffer, 0, count)
                }
                if (total == 0) throw IOException("Empty icon")
            }
        }
        currentCoroutineContext().ensureActive()
        validate(target)
        return target
    } catch (failure: Throwable) {
        target.delete()
        throw failure
    }
}

private fun validateImage(file: File) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val width = bounds.outWidth
    val height = bounds.outHeight
    if (width !in 1..8192 || height !in 1..8192 || width.toLong() * height > MAX_ICON_PIXELS) {
        throw IOException("Invalid or oversized icon dimensions")
    }
    // Probe a sampled first frame without re-encoding or discarding animation data.
    val sample = BitmapFactory.Options().apply {
        inSampleSize = 1
        while (maxOf(width, height) / inSampleSize > 512) inSampleSize *= 2
    }
    val preview = BitmapFactory.decodeFile(file.absolutePath, sample) ?: throw IOException("Unreadable icon")
    preview.recycle()
}
