package com.ember.reader.ui.book.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ember.reader.R
import com.ember.reader.core.model.Book
import com.ember.reader.core.model.BookFormat
import com.ember.reader.core.model.Server
import com.ember.reader.ui.organize.OrganizeFilesSheet
import com.ember.reader.ui.organize.OrganizeFilesViewModel
import java.io.File

/** An item of the book menu, in the order the menu lists them. */
enum class BookMenuItem {
    EDIT_METADATA,
    SHARE,
    ADD_TO_UP_NEXT,
    REMOVE_FROM_UP_NEXT,
    ORGANIZE,
    RELINK,
    UPLOAD,
    PULL_PROGRESS,
    PUSH_PROGRESS,
    DELETE,
}

/**
 * The items the book menu offers for [book], by the same rules on a library card and on the
 * book's page. [server] is the server the book is tied to, [servers] all servers set up.
 */
fun bookMenuItems(
    book: Book,
    server: Server?,
    servers: List<Server>,
    inUpNext: Boolean,
): List<BookMenuItem> = buildList {
    val onDevice = book.localPath != null
    add(BookMenuItem.EDIT_METADATA)
    if (book.isDownloaded && onDevice && book.format != BookFormat.AUDIOBOOK) add(BookMenuItem.SHARE)
    if (book.format == BookFormat.AUDIOBOOK) {
        add(if (inUpNext) BookMenuItem.REMOVE_FROM_UP_NEXT else BookMenuItem.ADD_TO_UP_NEXT)
    }
    if (server?.canMoveOrganizeFiles == true && book.grimmoryBookId != null) add(BookMenuItem.ORGANIZE)
    if (book.serverId == null) {
        if (onDevice && servers.isNotEmpty()) add(BookMenuItem.RELINK)
        if (onDevice && book.format != BookFormat.AUDIOBOOK && uploadServers(servers).isNotEmpty()) {
            add(BookMenuItem.UPLOAD)
        }
    } else {
        add(BookMenuItem.PULL_PROGRESS)
        add(BookMenuItem.PUSH_PROGRESS)
    }
    add(BookMenuItem.DELETE)
}

/** The servers a book on the device can be uploaded to. */
fun uploadServers(servers: List<Server>): List<Server> = servers.filter { it.isGrimmory }

/** The book menu's items, for a DropdownMenu. [onDismiss] closes the menu before the action runs. */
@Composable
fun BookActionsMenuItems(
    items: List<BookMenuItem>,
    onSelect: (BookMenuItem) -> Unit,
    onDismiss: () -> Unit,
) {
    items.forEach { item ->
        DropdownMenuItem(
            text = {
                if (item == BookMenuItem.DELETE) {
                    Text(item.label(), color = MaterialTheme.colorScheme.error)
                } else {
                    Text(item.label())
                }
            },
            onClick = {
                onDismiss()
                onSelect(item)
            },
        )
    }
}

@Composable
private fun BookMenuItem.label(): String = when (this) {
    BookMenuItem.EDIT_METADATA -> stringResource(R.string.edit_metadata)
    BookMenuItem.SHARE -> stringResource(R.string.share_book)
    BookMenuItem.ADD_TO_UP_NEXT -> stringResource(R.string.up_next_add_to)
    BookMenuItem.REMOVE_FROM_UP_NEXT -> stringResource(R.string.up_next_remove_from)
    BookMenuItem.ORGANIZE -> stringResource(R.string.organize_file)
    BookMenuItem.RELINK -> stringResource(R.string.relink_to_server)
    BookMenuItem.UPLOAD -> stringResource(R.string.upload_to_grimmory)
    BookMenuItem.PULL_PROGRESS -> stringResource(R.string.pull_progress)
    BookMenuItem.PUSH_PROGRESS -> stringResource(R.string.push_progress)
    BookMenuItem.DELETE -> stringResource(R.string.delete)
}

/** What the book menu's actions need from the screen it opens on. */
interface BookMenuHandler {
    fun editMetadata(book: Book)
    fun toggleUpNext(book: Book)
    fun pullProgress(book: Book)
    fun pushProgress(book: Book)
    fun relink(book: Book, serverId: Long)
    fun upload(book: Book, serverId: Long)
    fun delete(book: Book)
    fun organized(message: String)
}

/** The dialog or sheet the book menu has open, if any: a server to choose, a delete to confirm. */
@Stable
class BookMenuState {
    internal var relinking by mutableStateOf<Book?>(null)
    internal var uploading by mutableStateOf<Book?>(null)
    internal var deleting by mutableStateOf<Book?>(null)
    internal var organizing by mutableStateOf<Pair<Book, Server>?>(null)

    /** Runs [item] for [book]: at once, or by opening the dialog it needs first. */
    fun select(
        item: BookMenuItem,
        book: Book,
        server: Server?,
        servers: List<Server>,
        context: Context,
        handler: BookMenuHandler,
    ) {
        when (item) {
            BookMenuItem.EDIT_METADATA -> handler.editMetadata(book)
            BookMenuItem.SHARE -> shareBookFile(context, book)
            BookMenuItem.ADD_TO_UP_NEXT, BookMenuItem.REMOVE_FROM_UP_NEXT -> handler.toggleUpNext(book)
            BookMenuItem.ORGANIZE -> organizing = server?.let { book to it }
            BookMenuItem.RELINK -> servers.singleOrNull()
                ?.let { handler.relink(book, it.id) }
                ?: run { relinking = book }
            BookMenuItem.UPLOAD -> uploadServers(servers).singleOrNull()
                ?.let { handler.upload(book, it.id) }
                ?: run { uploading = book }
            BookMenuItem.PULL_PROGRESS -> handler.pullProgress(book)
            BookMenuItem.PUSH_PROGRESS -> handler.pushProgress(book)
            BookMenuItem.DELETE -> deleting = book
        }
    }
}

@Composable
fun rememberBookMenuState(): BookMenuState = remember { BookMenuState() }

/** The dialogs and sheet [state] has open. Place it once on each screen with a book menu. */
@Composable
fun BookMenuDialogs(
    state: BookMenuState,
    servers: List<Server>,
    organizeFactory: OrganizeFilesViewModel.Factory,
    handler: BookMenuHandler,
) {
    state.relinking?.let { book ->
        ServerChoiceDialog(
            title = stringResource(R.string.relink_title),
            prompt = stringResource(R.string.relink_prompt),
            servers = servers,
            onChoose = { handler.relink(book, it.id) },
            onDismiss = { state.relinking = null },
        )
    }
    state.uploading?.let { book ->
        ServerChoiceDialog(
            title = stringResource(R.string.upload_to_grimmory),
            prompt = stringResource(R.string.upload_to_grimmory_prompt),
            servers = uploadServers(servers),
            onChoose = { handler.upload(book, it.id) },
            onDismiss = { state.uploading = null },
        )
    }
    state.deleting?.let { book ->
        AlertDialog(
            onDismissRequest = { state.deleting = null },
            title = { Text(stringResource(R.string.delete_book_title)) },
            text = { Text(stringResource(R.string.delete_book_message, book.title)) },
            confirmButton = {
                TextButton(onClick = {
                    state.deleting = null
                    handler.delete(book)
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { state.deleting = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    state.organizing?.let { (book, server) ->
        val grimmoryBookId = book.grimmoryBookId
        if (grimmoryBookId == null) {
            state.organizing = null
            return@let
        }
        val organizeViewModel = remember(book.id) {
            organizeFactory.create(baseUrl = server.url, serverId = server.id, bookIds = listOf(grimmoryBookId))
        }
        OrganizeFilesSheet(
            viewModel = organizeViewModel,
            onDismiss = { state.organizing = null },
            onSuccess = { count, libraryName ->
                val plural = if (count == 1) "book" else "books"
                state.organizing = null
                handler.organized("Moved $count $plural to $libraryName")
            },
        )
    }
}

@Composable
private fun ServerChoiceDialog(
    title: String,
    prompt: String,
    servers: List<Server>,
    onChoose: (Server) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(prompt)
                Spacer(modifier = Modifier.height(12.dp))
                servers.forEach { server ->
                    TextButton(
                        onClick = {
                            onDismiss()
                            onChoose(server)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(server.name) }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Offers the book's file on the device to other apps. */
fun shareBookFile(context: Context, book: Book) {
    val file = book.localPath?.let(::File)?.takeIf { it.isFile } ?: return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val mimeType = when (book.format) {
        BookFormat.PDF -> "application/pdf"
        BookFormat.EPUB -> "application/epub+zip"
        else -> "*/*"
    }
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, book.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, null))
}
