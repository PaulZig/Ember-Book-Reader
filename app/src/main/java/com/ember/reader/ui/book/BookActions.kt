package com.ember.reader.ui.book

import com.ember.reader.core.grimmory.GrimmoryAuthExpiredException
import com.ember.reader.core.grimmory.GrimmoryHttpException
import com.ember.reader.core.model.Book
import com.ember.reader.core.repository.AppPreferencesRepository
import com.ember.reader.core.repository.BookRepository
import com.ember.reader.core.repository.ReadingProgressRepository
import com.ember.reader.core.repository.ServerRepository
import com.ember.reader.core.sync.ProgressSyncManager
import com.ember.reader.core.sync.PushResult
import com.ember.reader.core.sync.SkipReason
import com.ember.reader.core.sync.SourceOutcome
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * What the book menu does, the same from a library card and from the book's page (see
 * [BookActionsMenuItems]). Each action returns the message to show, where it has one.
 */
@Singleton
class BookActions @Inject constructor(
    private val bookRepository: BookRepository,
    private val serverRepository: ServerRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    private val progressSyncManager: ProgressSyncManager,
    private val appPreferencesRepository: AppPreferencesRepository,
) {

    /** The ids of the audiobooks queued in the player's Up Next. */
    val upNext: Flow<Set<String>> = appPreferencesRepository.audiobookUpNextFlow.map { it.toSet() }

    suspend fun toggleUpNext(bookId: String) {
        appPreferencesRepository.updateAudiobookUpNext { if (bookId in it) it - bookId else it + bookId }
    }

    /** Removes the book from the library and deletes its file from the device. */
    suspend fun delete(bookId: String) {
        bookRepository.deleteBook(bookId)
    }

    suspend fun pullProgress(book: Book): String {
        val serverId = book.serverId ?: return "This book isn't on a server"
        val server = serverRepository.getById(serverId) ?: return "Server not found"
        val result = pullProgressFrom(book, server.id)
        return if (result.isNotBlank()) "Pulled$result" else "No remote progress found"
    }

    /** Pulls [book]'s progress from [serverId]; " (42% from kosync)", or "" when there is none. */
    suspend fun pullProgressFrom(book: Book, serverId: Long): String {
        val server = serverRepository.getById(serverId) ?: return ""
        val remote = progressSyncManager.pullBestProgress(server, book) ?: return ""
        readingProgressRepository.applyRemoteProgress(remote.progress)
        return " (${(remote.progress.percentage * 100).roundToInt()}% from ${remote.source})"
    }

    suspend fun pushProgress(book: Book): String {
        val serverId = book.serverId ?: return "This book isn't on a server"
        val server = serverRepository.getById(serverId) ?: return "Server not found"
        val progress = readingProgressRepository.getByBookId(book.id)
        if (progress == null || progress.percentage <= 0f) return "No local progress to push"
        val result = progressSyncManager.pushProgress(server, book)
        return describePushResult(result, progress.percentage)
    }

    /**
     * Ties the device's book [bookId] to its copy on [serverId], found by title or file. The
     * book then goes by the server book's id, [RelinkResult.bookId]; [bookId] no longer exists.
     */
    suspend fun relink(bookId: String, serverId: Long): RelinkResult {
        val match = bookRepository.findRelinkMatches(bookId, serverId)
            ?: return RelinkResult("No matching book found on this server", null)
        bookRepository.relinkToServerBook(bookId, match.serverBookId).onFailure {
            return RelinkResult("Couldn't link: ${it.message}", null)
        }
        val book = bookRepository.getById(match.serverBookId)
        val progressMessage = if (book != null) pullProgressFrom(book, match.serverId) else ""
        return RelinkResult("Linked to ${match.serverName}$progressMessage", match.serverBookId)
    }

    /** What [relink] tells the user, and the book's id once linked (null when it was not). */
    data class RelinkResult(val message: String, val bookId: String?)

    /**
     * Surface per-channel outcomes so the user can see *what* synced. Collapsing
     * this to a single "Pushed to server" message hides real failures
     * (e.g. Grimmory succeeded but kosync silently 401'd) and leaves the user
     * thinking they're in sync when they aren't.
     */
    private fun describePushResult(result: PushResult, percentage: Float): String {
        val pct = (percentage * 100).roundToInt()
        if (result.allSkipped) return "No sync channel available for this book"

        val kosyncLabel = channelLabel("kosync", result.kosync)
        val grimmoryLabel = channelLabel("Grimmory", result.grimmory)

        return when {
            result.anySucceeded && !result.anyFailed -> {
                // Clean success across any non-skipped channels.
                val synced = listOfNotNull(
                    if (result.kosync is SourceOutcome.Ok) "kosync" else null,
                    if (result.grimmory is SourceOutcome.Ok) "Grimmory" else null,
                ).joinToString(" + ")
                val skippedNote = listOfNotNull(
                    (result.kosync as? SourceOutcome.Skipped)?.let { "kosync ${skipReasonText(it.reason)}" },
                    (result.grimmory as? SourceOutcome.Skipped)?.let { "Grimmory ${skipReasonText(it.reason)}" },
                ).joinToString("; ")
                if (skippedNote.isBlank()) "Pushed $pct% to $synced" else "Pushed $pct% to $synced ($skippedNote)"
            }
            result.anySucceeded && result.anyFailed -> "Pushed $pct% — $kosyncLabel, $grimmoryLabel"
            result.allFailed -> "Push failed: ${errorText(result.firstActionableError())}"
            else -> "Push failed"
        }
    }

    private fun channelLabel(name: String, outcome: SourceOutcome<*>): String = when (outcome) {
        is SourceOutcome.Ok -> "$name OK"
        is SourceOutcome.Skipped -> "$name ${skipReasonText(outcome.reason)}"
        is SourceOutcome.Failure -> "$name failed (${errorText(outcome.error)})"
    }

    private fun skipReasonText(reason: SkipReason): String = when (reason) {
        SkipReason.NoLocalProgress -> "nothing to push"
        SkipReason.NoFileHash -> "skipped (not downloaded locally)"
        SkipReason.NoKosyncCreds -> "not configured"
        SkipReason.KosyncDisabled -> "disabled"
        SkipReason.NoGrimmoryBookId -> "not linked"
        SkipReason.ServerNotGrimmory -> "not available"
        SkipReason.GrimmoryNotLoggedIn -> "sign in required"
    }

    private fun errorText(error: Throwable?): String = when (error) {
        is GrimmoryAuthExpiredException -> "session expired, sign in again"
        is GrimmoryHttpException -> "server error ${error.statusCode}"
        null -> "unknown error"
        else -> error.message?.takeIf {
            it.isNotBlank()
        } ?: error::class.simpleName.orEmpty().ifBlank { "unknown error" }
    }
}
