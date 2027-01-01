package com.ember.reader.core.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.ember.reader.core.model.Book
import com.ember.reader.core.model.BookFormat
import com.ember.reader.core.sync.PartialMd5
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/** A file brought into Ember, and whether it ended up tied to Grimmory. */
data class ImportResult(
    /** The book's id, after any linking. */
    val bookId: String,
    val title: String,
    val format: BookFormat,
    /** The same file was already on the device: nothing was added, [bookId] is that book. */
    val alreadyInLibrary: Boolean,
    /** Null when the book was already tied to a server before this import. */
    val link: LinkOutcome?,
)

/**
 * Copies an EPUB or PDF the user picked, or opened in Ember from another app, into Ember's
 * books, then ties it to Grimmory when a signed-in server has the same book.
 */
@Singleton
class LocalBookImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookRepository: BookRepository,
    private val linker: LocalBookLinker,
) {

    suspend fun import(uri: Uri): Result<ImportResult> = runCatching {
        val format = formatOf(uri)
        val id = UUID.randomUUID().toString()
        val extension = if (format == BookFormat.PDF) "pdf" else "epub"
        val booksDir = File(context.filesDir, "books").also { it.mkdirs() }
        val destFile = File(booksDir, "$id.$extension")

        val hash = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Cannot open file")
            PartialMd5.compute(destFile)
        }

        val existing = bookRepository.findByFileHash(hash)
        if (existing != null && existing.localPath != null && File(existing.localPath).exists()) {
            destFile.delete()
            Timber.d("Import: '${existing.title}' is already on the device")
            val link = if (existing.serverId == null) linker.link(existing.id) else null
            return@runCatching ImportResult(
                bookId = (link as? LinkOutcome.Linked)?.bookId ?: existing.id,
                title = existing.title,
                format = existing.format,
                alreadyInLibrary = true,
                link = link,
            )
        }

        val metadata = bookRepository.extractMetadata(destFile)
        val book = Book(
            id = id,
            title = metadata.title.takeIf { it != destFile.nameWithoutExtension } ?: displayNameOf(uri)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Untitled",
            author = metadata.author,
            description = metadata.description,
            coverUrl = metadata.coverUrl,
            format = format,
            localPath = destFile.absolutePath,
            fileHash = hash,
            publisher = metadata.publisher,
            language = metadata.language,
            subjects = metadata.subjects,
            pageCount = metadata.pageCount,
            publishedDate = metadata.publishedDate,
            addedAt = Instant.now(),
            downloadedAt = Instant.now(),
        )
        bookRepository.addLocalBook(book)
        val added = bookRepository.getById(id) ?: book
        val link = linker.link(id)
        ImportResult(
            bookId = (link as? LinkOutcome.Linked)?.bookId ?: id,
            title = added.title,
            format = format,
            alreadyInLibrary = false,
            link = link,
        )
    }.onFailure { Timber.e(it, "Import failed for $uri") }

    private fun formatOf(uri: Uri): BookFormat {
        val mimeType = context.contentResolver.getType(uri)
        val name = displayNameOf(uri) ?: uri.path.orEmpty()
        return when {
            mimeType?.contains("epub") == true -> BookFormat.EPUB
            mimeType?.contains("pdf") == true -> BookFormat.PDF
            name.endsWith(".epub", ignoreCase = true) -> BookFormat.EPUB
            name.endsWith(".pdf", ignoreCase = true) -> BookFormat.PDF
            else -> BookFormat.EPUB
        }
    }

    /** The file's name, as the app that holds it reports it. */
    private fun displayNameOf(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
            }
    }.getOrNull()
}
