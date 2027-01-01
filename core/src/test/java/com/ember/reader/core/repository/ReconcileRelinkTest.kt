package com.ember.reader.core.repository

import android.content.Context
import com.ember.reader.core.database.dao.BookDao
import com.ember.reader.core.database.entity.BookEntity
import com.ember.reader.core.grimmory.GrimmoryAppBook
import com.ember.reader.core.grimmory.GrimmoryAppClient
import com.ember.reader.core.grimmory.GrimmoryAppPage
import com.ember.reader.core.model.BookFormat
import com.ember.reader.core.model.Server
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * A downloaded book whose Grimmory copy went away, as when Grimmory merges two books into one,
 * is relinked to the server's book that is the same rather than left unlinked on the device.
 */
class ReconcileRelinkTest {

    @TempDir
    lateinit var tempDir: File

    private val server = Server(
        id = 1L,
        name = "Grimmory",
        url = "https://books.example",
        opdsUsername = "",
        opdsPassword = "",
        kosyncUsername = "",
        kosyncPassword = "",
        isGrimmory = true,
    )
    private val bookDao = mockk<BookDao>(relaxUnitFun = true)
    private val grimmoryAppClient = mockk<GrimmoryAppClient>()
    private lateinit var repository: BookRepository

    private val merged = BookEntity(
        id = "merged",
        serverId = 1L,
        opdsEntryId = "urn:booklore:book:107",
        title = "The Chaplain's War",
        author = "Brad R. Torgersen",
        format = BookFormat.EPUB,
        addedAt = Instant.EPOCH,
    )

    private fun downloaded(id: String, title: String, serverId: Long?, opdsEntryId: String?) = BookEntity(
        id = id,
        serverId = serverId,
        opdsEntryId = opdsEntryId,
        title = title,
        author = "Brad R. Torgersen",
        format = BookFormat.EPUB,
        addedAt = Instant.EPOCH,
        localPath = File(tempDir, "books/$id.epub").path,
    )

    @BeforeEach
    fun setUp() {
        val context = mockk<Context> { every { filesDir } returns tempDir }
        coEvery { bookDao.upsertServerBook(any(), any(), any(), any()) } answers { callOriginal() }
        coEvery { bookDao.getByOpdsEntryId("urn:booklore:book:107", 1L) } returns merged
        coEvery { bookDao.getUnlinkedDownloadedBooks() } returns emptyList()
        coEvery { bookDao.getById("merged") } returns merged
        every { grimmoryAppClient.coverUrlOf(any(), any<GrimmoryAppBook>()) } returns ""
        coEvery { grimmoryAppClient.getBooks(any(), any(), page = 0, size = any()) } returns Result.success(
            GrimmoryAppPage(
                content = listOf(
                    GrimmoryAppBook(id = 107, title = "The Chaplain's War", authors = listOf("Brad R. Torgersen"), primaryFileType = "EPUB"),
                ),
            ),
        )
        repository = BookRepository(
            context, bookDao, mockk(), mockk(), grimmoryAppClient, mockk(), mockk(), mockk(),
        )
    }

    private fun serverHolds(vararg books: BookEntity) {
        coEvery { bookDao.getOpdsEntryIdsForServer(1L) } returns books.mapNotNull { it.opdsEntryId }
        coEvery { bookDao.getBooksByServerId(1L) } returns books.toList()
        books.forEach { coEvery { bookDao.getById(it.id) } returns it }
    }

    @Test
    fun `a download of a book merged away is relinked to the book it was merged into`() = runTest {
        val old = downloaded("old", "The Chaplain's War", 1L, "urn:booklore:book:42")
        serverHolds(merged, old)

        repository.reconcileGrimmoryLibrary(server)

        coVerify { bookDao.relink("old", "merged", old.localPath!!, any(), any()) }
        coVerify(exactly = 0) { bookDao.detachServerAssociation(any(), any()) }
    }

    @Test
    fun `a download with no same book left on the server is left unlinked on the device`() = runTest {
        val old = downloaded("old", "Some Other Book", 1L, "urn:booklore:book:42")
        serverHolds(merged, old)

        repository.reconcileGrimmoryLibrary(server)

        coVerify { bookDao.detachServerAssociation(1L, listOf("urn:booklore:book:42")) }
        coVerify(exactly = 0) { bookDao.relink(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `a book left unlinked earlier is relinked once the server has it`() = runTest {
        val unlinked = downloaded("unlinked", "The Chaplain's War", null, "urn:booklore:book:42")
        serverHolds(merged)
        coEvery { bookDao.getUnlinkedDownloadedBooks() } returns listOf(unlinked)
        coEvery { bookDao.getById("unlinked") } returns unlinked

        repository.reconcileGrimmoryLibrary(server)

        coVerify { bookDao.relink("unlinked", "merged", unlinked.localPath!!, any(), any()) }
    }
}
