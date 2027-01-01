package com.ember.reader.ui.book.components

import com.ember.reader.core.model.Book
import com.ember.reader.core.model.BookFormat
import com.ember.reader.core.model.Server
import com.ember.reader.ui.book.components.BookMenuItem.ADD_TO_UP_NEXT
import com.ember.reader.ui.book.components.BookMenuItem.DELETE
import com.ember.reader.ui.book.components.BookMenuItem.EDIT_METADATA
import com.ember.reader.ui.book.components.BookMenuItem.ORGANIZE
import com.ember.reader.ui.book.components.BookMenuItem.PULL_PROGRESS
import com.ember.reader.ui.book.components.BookMenuItem.PUSH_PROGRESS
import com.ember.reader.ui.book.components.BookMenuItem.RELINK
import com.ember.reader.ui.book.components.BookMenuItem.REMOVE_FROM_UP_NEXT
import com.ember.reader.ui.book.components.BookMenuItem.SHARE
import com.ember.reader.ui.book.components.BookMenuItem.UPLOAD
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The book menu offers the same items for a book on a library card and on its page. */
class BookMenuItemsTest {

    private fun server(id: Long, grimmory: Boolean, canOrganize: Boolean = false) = Server(
        id = id,
        name = "Server $id",
        url = "https://$id.example",
        opdsUsername = "",
        opdsPassword = "",
        kosyncUsername = "",
        kosyncPassword = "",
        isGrimmory = grimmory,
        canMoveOrganizeFiles = canOrganize,
    )

    private fun book(serverId: Long?, downloaded: Boolean, format: BookFormat = BookFormat.EPUB) = Book(
        id = "b",
        serverId = serverId,
        opdsEntryId = serverId?.let { "urn:booklore:book:7" },
        title = "Title",
        format = format,
        localPath = if (downloaded) "/books/b.epub" else null,
        addedAt = Instant.EPOCH,
    )

    private val grimmory = server(1, grimmory = true, canOrganize = true)
    private val opds = server(2, grimmory = false)

    @Test
    fun `a downloaded Grimmory book syncs, shares and can be organized`() {
        assertEquals(
            listOf(EDIT_METADATA, SHARE, ORGANIZE, PULL_PROGRESS, PUSH_PROGRESS, DELETE),
            bookMenuItems(book(1, downloaded = true), grimmory, listOf(grimmory), inUpNext = false),
        )
    }

    @Test
    fun `a server book not downloaded has nothing to share`() {
        assertEquals(
            listOf(EDIT_METADATA, PULL_PROGRESS, PUSH_PROGRESS, DELETE),
            bookMenuItems(book(2, downloaded = false), opds, listOf(opds), inUpNext = false),
        )
    }

    @Test
    fun `a book only on the device can be relinked, or uploaded where there is Grimmory`() {
        assertEquals(
            listOf(EDIT_METADATA, SHARE, RELINK, UPLOAD, DELETE),
            bookMenuItems(book(null, downloaded = true), null, listOf(grimmory, opds), inUpNext = false),
        )
        assertEquals(
            listOf(EDIT_METADATA, SHARE, RELINK, DELETE),
            bookMenuItems(book(null, downloaded = true), null, listOf(opds), inUpNext = false),
        )
    }

    @Test
    fun `an audiobook goes into Up Next or out of it, and is not shared`() {
        val audiobook = book(1, downloaded = true, format = BookFormat.AUDIOBOOK)
        assertEquals(
            listOf(EDIT_METADATA, ADD_TO_UP_NEXT, ORGANIZE, PULL_PROGRESS, PUSH_PROGRESS, DELETE),
            bookMenuItems(audiobook, grimmory, listOf(grimmory), inUpNext = false),
        )
        assertEquals(REMOVE_FROM_UP_NEXT, bookMenuItems(audiobook, grimmory, listOf(grimmory), inUpNext = true)[1])
    }
}
