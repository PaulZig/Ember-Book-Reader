package com.ember.reader.core.repository

import com.ember.reader.core.coroutine.ApplicationScope
import com.ember.reader.core.grimmory.GrimmoryTokenManager
import com.ember.reader.core.model.Server
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import timber.log.Timber

/** What came of trying to tie a book on the device to its copy on Grimmory. */
sealed interface LinkOutcome {
    /** Tied to [serverName]'s copy; the book's id is now [bookId]. */
    data class Linked(val bookId: String, val serverId: Long, val serverName: String) : LinkOutcome

    /** None of the signed-in Grimmory [servers] has the book; it could be uploaded to one. */
    data class NotFound(val servers: List<Server>) : LinkOutcome

    /** No Grimmory server is set up and signed in. */
    data object NoServer : LinkOutcome
}

/**
 * Ties books on the device (imported, opened from a file, or left behind when their server
 * copy went away) to the same book on a Grimmory server, so their progress, highlights and
 * bookmarks sync. Only a sure match links on its own, see [BookRepository.findExactGrimmoryMatch].
 */
@Singleton
class LocalBookLinker @Inject constructor(
    private val bookRepository: BookRepository,
    private val serverRepository: ServerRepository,
    private val tokenManager: GrimmoryTokenManager,
    @ApplicationScope private val applicationScope: CoroutineScope,
) {

    suspend fun grimmoryServers(): List<Server> =
        serverRepository.getAll().filter { it.isGrimmory && tokenManager.isLoggedIn(it.id) }

    /** Looks for [bookId] on every signed-in Grimmory server and links it to the first sure match. */
    suspend fun link(bookId: String): LinkOutcome {
        val servers = grimmoryServers()
        if (servers.isEmpty()) return LinkOutcome.NoServer
        for (server in servers) {
            linkTo(bookId, server)?.let { return it }
        }
        return LinkOutcome.NotFound(servers)
    }

    /**
     * Links [bookId] to the copy just uploaded to [serverId]. Grimmory adds an uploaded file to
     * its library a little later, so this looks again for up to [UPLOAD_WAIT_MS]. It runs in the
     * application's scope: leaving the upload screen does not stop it.
     */
    suspend fun linkAfterUpload(bookId: String, serverId: Long): LinkOutcome.Linked? =
        applicationScope.async {
            val server = serverRepository.getById(serverId) ?: return@async null
            var waited = 0L
            while (true) {
                linkTo(bookId, server)?.let { return@async it }
                if (waited >= UPLOAD_WAIT_MS) break
                delay(UPLOAD_POLL_MS)
                waited += UPLOAD_POLL_MS
            }
            Timber.d("Link: uploaded book $bookId not found on ${server.name} after ${waited}ms")
            null
        }.await()

    private suspend fun linkTo(bookId: String, server: Server): LinkOutcome.Linked? {
        val match = bookRepository.findExactGrimmoryMatch(bookId, server.id) ?: return null
        return bookRepository.relinkToServerBook(bookId, match.serverBookId)
            .onFailure { Timber.w(it, "Link: relinking $bookId to ${match.serverBookId} failed") }
            .map { LinkOutcome.Linked(match.serverBookId, server.id, server.name) }
            .getOrNull()
    }

    private companion object {
        const val UPLOAD_WAIT_MS = 60_000L
        const val UPLOAD_POLL_MS = 5_000L
    }
}
