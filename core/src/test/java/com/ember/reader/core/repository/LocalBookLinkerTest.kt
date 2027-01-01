package com.ember.reader.core.repository

import com.ember.reader.core.grimmory.GrimmoryTokenManager
import com.ember.reader.core.model.Server
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LocalBookLinkerTest {

    private val grimmory = Server(
        id = 1,
        name = "Grimmory",
        url = "https://books.example",
        opdsUsername = "",
        opdsPassword = "",
        kosyncUsername = "",
        kosyncPassword = "",
        isGrimmory = true,
    )
    private val opds = Server(
        id = 2,
        name = "OPDS",
        url = "https://opds.example",
        opdsUsername = "",
        opdsPassword = "",
        kosyncUsername = "",
        kosyncPassword = "",
    )
    private val bookRepository = mockk<BookRepository>()
    private val serverRepository = mockk<ServerRepository> {
        coEvery { getAll() } returns listOf(opds, grimmory)
        coEvery { getById(1) } returns grimmory
    }
    private val tokenManager = mockk<GrimmoryTokenManager> { every { isLoggedIn(any()) } returns true }

    private fun linker(scope: TestScope) = LocalBookLinker(bookRepository, serverRepository, tokenManager, scope)

    @Test
    fun `a sure match on Grimmory links the book`() = runTest {
        coEvery { bookRepository.findExactGrimmoryMatch("local", 1) } returns
            BookRepository.RelinkMatch("server-book", "Grimmory", 1)
        coEvery { bookRepository.relinkToServerBook("local", "server-book") } returns Result.success(Unit)

        val outcome = linker(this).link("local")

        assertEquals(LinkOutcome.Linked("server-book", 1, "Grimmory"), outcome)
        coVerify(exactly = 0) { bookRepository.findExactGrimmoryMatch(any(), 2) }
    }

    @Test
    fun `no match leaves the book alone and names the servers to upload to`() = runTest {
        coEvery { bookRepository.findExactGrimmoryMatch("local", 1) } returns null

        assertEquals(LinkOutcome.NotFound(listOf(grimmory)), linker(this).link("local"))
        coVerify(exactly = 0) { bookRepository.relinkToServerBook(any(), any()) }
    }

    @Test
    fun `without a signed-in Grimmory server there is nothing to link to`() = runTest {
        every { tokenManager.isLoggedIn(1) } returns false

        assertEquals(LinkOutcome.NoServer, linker(this).link("local"))
    }

    @Test
    fun `after an upload it looks again until Grimmory lists the book`() = runTest {
        coEvery { bookRepository.findExactGrimmoryMatch("local", 1) } returnsMany listOf(
            null,
            null,
            BookRepository.RelinkMatch("server-book", "Grimmory", 1),
        )
        coEvery { bookRepository.relinkToServerBook("local", "server-book") } returns Result.success(Unit)

        val linked = linker(this).linkAfterUpload("local", 1)

        assertEquals(LinkOutcome.Linked("server-book", 1, "Grimmory"), linked)
        coVerify(exactly = 3) { bookRepository.findExactGrimmoryMatch("local", 1) }
    }

    @Test
    fun `after an upload it gives up once Grimmory has not listed the book for a minute`() = runTest {
        coEvery { bookRepository.findExactGrimmoryMatch("local", 1) } returns null

        assertNull(linker(this).linkAfterUpload("local", 1))
        coVerify(exactly = 13) { bookRepository.findExactGrimmoryMatch("local", 1) }
    }
}
