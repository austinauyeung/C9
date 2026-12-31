package com.austinauyeung.nyuma.c9

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.austinauyeung.nyuma.c9.settings.domain.IconRole
import com.austinauyeung.nyuma.c9.settings.repository.IconStorage
import com.austinauyeung.nyuma.c9.settings.repository.SettingsCodec
import com.austinauyeung.nyuma.c9.settings.repository.copyIcon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

class IconStorageTest {
    @get:Rule
    val directory = TemporaryFolder()

    private fun existingIcon(): File = File.createTempFile("cursor_", ".png", directory.root)

    private fun withCursor(file: File) = TestPreferences(
        mutablePreferencesOf(stringPreferencesKey("cursor_image_path") to file.absolutePath)
    )

    @Test
    fun nullStreamsInvalidImagesOversizeAndCancelledCopiesLeaveNoStagedFile() = runBlocking {
        suspend fun attempt(open: () -> InputStream?, validate: (File) -> Unit = {}): Throwable? {
            val failure = runCatching { copyIcon(directory.root, "png", open, validate) }.exceptionOrNull()
            assertTrue(directory.root.listFiles()!!.isEmpty())
            return failure
        }
        assertTrue(attempt({ null }) is IOException)
        assertTrue(attempt({ byteArrayOf().inputStream() }) is IOException)
        assertTrue(attempt({ "bad".byteInputStream() }) { throw IOException("invalid") } is IOException)
        assertTrue(attempt({ throw CancellationException() }) is CancellationException)
        val interrupted = object : InputStream() {
            override fun read(): Int = throw IOException("interrupted")
        }
        assertTrue(attempt({ interrupted }) is IOException)
        val oversized = object : InputStream() {
            override fun read(): Int = 0
            override fun read(buffer: ByteArray, offset: Int, length: Int) = length
        }
        assertTrue(attempt({ oversized }) is IOException)
    }

    @Test
    fun failedWritePreservesOldIconAndRemovesUncommittedFile() = runBlocking {
        val old = existingIcon()
        val store = withCursor(old).apply { failBeforeCommit = true }
        val storage = IconStorage(store)
        val failure = runCatching {
            storage.replace(IconRole.CURSOR, { directory.root }) { existingIcon() }
        }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals(old.absolutePath, SettingsCodec.decode(store.stored).cursorImagePath)
        assertEquals(listOf(old), directory.root.listFiles()!!.toList())
    }

    @Test
    fun lostConfirmationCannotDeleteAnAlreadyCommittedIcon() = runBlocking {
        val old = existingIcon()
        val new = existingIcon()
        val store = withCursor(old).apply { failAfterCommit = true }
        val storage = IconStorage(store)
        storage.replace(IconRole.CURSOR, { directory.root }) { new }
        assertEquals(new.absolutePath, SettingsCodec.decode(store.stored).cursorImagePath)
        assertTrue(new.exists())
        assertFalse(old.exists())
    }

    @Test
    fun missingConfirmationAndReadFailureKeepBothCandidates() = runBlocking {
        val old = existingIcon()
        val new = existingIcon()
        val store = withCursor(old).apply {
            failAfterCommit = true
            failRead = true
        }
        val failure = runCatching {
            IconStorage(store).replace(IconRole.CURSOR, { directory.root }) { new }
        }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertTrue(old.exists())
        assertTrue(new.exists())
    }

    @Test
    fun sharedIconsAreRetiredOnlyAfterTheLastRoleClears() = runBlocking {
        val shared = existingIcon()
        val store = TestPreferences(
            mutablePreferencesOf(
                stringPreferencesKey("cursor_image_path") to shared.absolutePath,
                stringPreferencesKey("clickable_image_path") to shared.absolutePath,
            )
        )
        val storage = IconStorage(store)
        storage.replace(IconRole.CURSOR, { directory.root }) { null }
        assertNull(SettingsCodec.decode(store.stored).cursorImagePath)
        assertTrue(shared.exists())
        storage.replace(IconRole.CLICKABLE, { directory.root }) { null }
        assertFalse(shared.exists())
    }

    @Test
    fun laterReplacementWaitsForTheFirstAndRetiresItsFile() = runBlocking {
        val old = existingIcon()
        val first = existingIcon()
        val last = existingIcon()
        val started = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()
        val store = withCursor(old)
        val storage = IconStorage(store)
        val one = launch {
            storage.replace(IconRole.CURSOR, { directory.root }) {
                started.complete(Unit)
                proceed.await()
                first
            }
        }
        started.await()
        val two = launch {
            storage.replace(IconRole.CURSOR, { directory.root }) { last }
        }
        proceed.complete(Unit)
        one.join()
        two.join()
        assertEquals(last.absolutePath, SettingsCodec.decode(store.stored).cursorImagePath)
        assertEquals(listOf(last), directory.root.listFiles()!!.toList())
    }

    @Test
    fun cancellingDuringStagingKeepsThePriorIcon() = runBlocking {
        val old = existingIcon()
        val started = CompletableDeferred<Unit>()
        val store = withCursor(old)
        val job = launch {
            IconStorage(store).replace(IconRole.CURSOR, { directory.root }) {
                started.complete(Unit)
                awaitCancellation()
            }
        }
        started.await()
        job.cancelAndJoin()
        assertEquals(old.absolutePath, SettingsCodec.decode(store.stored).cursorImagePath)
        assertTrue(old.exists())
    }
}
