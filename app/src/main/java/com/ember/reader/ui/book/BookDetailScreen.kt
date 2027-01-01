package com.ember.reader.ui.book

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ember.reader.R
import com.ember.reader.core.grimmory.ReadStatus
import com.ember.reader.core.model.Book
import com.ember.reader.core.model.BookFormat
import com.ember.reader.ui.book.components.BookAboutCard
import com.ember.reader.ui.book.components.BookActionsMenuItems
import com.ember.reader.ui.book.components.BookCoverBackdrop
import com.ember.reader.ui.book.components.BookDetailActionButtons
import com.ember.reader.ui.book.components.BookDetailHero
import com.ember.reader.ui.book.components.BookInfoCard
import com.ember.reader.ui.book.components.BookMarksSection
import com.ember.reader.ui.book.components.BookMenuDialogs
import com.ember.reader.ui.book.components.BookMenuHandler
import com.ember.reader.ui.book.components.BookMenuItem
import com.ember.reader.ui.book.components.BookRatingsCard
import com.ember.reader.ui.book.components.BookReadStatusCard
import com.ember.reader.ui.book.components.BookSeriesCarousel
import com.ember.reader.ui.book.components.BookServerInfoCard
import com.ember.reader.ui.book.components.FullscreenCoverOverlay
import com.ember.reader.ui.book.components.bookMenuItems
import com.ember.reader.ui.book.components.rememberBookMenuState
import com.ember.reader.ui.book.components.shareBookFile
import com.ember.reader.ui.organize.OrganizeFilesSheet
import com.ember.reader.ui.reader.common.ReaderTarget
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    onNavigateBack: () -> Unit,
    onOpenReader: (bookId: String, format: BookFormat) -> Unit,
    onOpenStreamingReader: (bookId: String, format: BookFormat) -> Unit = { _, _ -> },
    onOpenReaderAt: (bookId: String, format: BookFormat, target: ReaderTarget) -> Unit = { _, _, _ -> },
    onOpenBookDetail: (bookId: String) -> Unit = {},
    onOpenLibrary: (serverId: Long, libraryId: Long) -> Unit = { _, _ -> },
    onEditMetadata: (bookId: String) -> Unit = {},
    /** Opens the upload screen with the book [bookId] as the file, to [serverId]. */
    onUploadBook: (bookId: String, serverId: Long) -> Unit = { _, _ -> },
    /** Shows the book [bookId] in place of this page, for a book relinked to its server copy. */
    onReplaceWith: (bookId: String) -> Unit = onOpenBookDetail,
    metadataSaved: Boolean = false,
    onMetadataSavedConsumed: () -> Unit = {},
    viewModel: BookDetailViewModel = hiltViewModel(),
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val inUpNext by viewModel.inUpNext.collectAsStateWithLifecycle()
    val server by viewModel.server.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val readStatus by viewModel.readStatus.collectAsStateWithLifecycle()
    val downloading by viewModel.downloading.collectAsStateWithLifecycle()
    val grimmoryDetail by viewModel.grimmoryDetail.collectAsStateWithLifecycle()
    val hardcoverMatch by viewModel.hardcoverMatch.collectAsStateWithLifecycle()
    val hardcoverUserEntry by viewModel.hardcoverUserEntry.collectAsStateWithLifecycle()
    val seriesBooks by viewModel.seriesBooks.collectAsStateWithLifecycle()
    val marks by viewModel.marks.collectAsStateWithLifecycle()
    val grimmoryFullBook by viewModel.grimmoryFullBook.collectAsStateWithLifecycle()
    val sourceAppearance by viewModel.sourceAppearance.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val servers by viewModel.servers.collectAsStateWithLifecycle()
    val leaveTo by viewModel.leaveTo.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val bookMenuState = rememberBookMenuState()
    val menuHandler = remember(viewModel) {
        object : BookMenuHandler {
            override fun editMetadata(book: Book) = onEditMetadata(book.id)
            override fun toggleUpNext(book: Book) = viewModel.toggleUpNext()
            override fun pullProgress(book: Book) = viewModel.pullProgress()
            override fun pushProgress(book: Book) = viewModel.pushProgress()
            override fun relink(book: Book, serverId: Long) = viewModel.relink(serverId)
            override fun upload(book: Book, serverId: Long) = onUploadBook(book.id, serverId)
            override fun delete(book: Book) = viewModel.delete()
            override fun organized(message: String) {
                viewModel.showMessage(message)
                viewModel.refreshFromServer()
            }
        }
    }
    val openMenuItem: (Book, BookMenuItem) -> Unit = { menuBook, item ->
        bookMenuState.select(item, menuBook, server, servers, context, menuHandler)
    }

    // The book was deleted, or relinked and now goes by its server copy's id.
    LaunchedEffect(leaveTo) {
        when (val target = leaveTo) {
            null -> Unit
            "" -> onNavigateBack()
            else -> onReplaceWith(target)
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    LaunchedEffect(metadataSaved) {
        if (metadataSaved) {
            viewModel.refreshFromServer()
            onMetadataSavedConsumed()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val currentBook = book
        var coverZoomed by remember { mutableStateOf(false) }
        BackHandler(enabled = coverZoomed) { coverZoomed = false }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (currentBook == null) {
                BookDetailTopRow(
                    book = null,
                    menuItems = emptyList(),
                    onNavigateBack = onNavigateBack,
                    onMenuSelect = {},
                )
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.refreshFromServer() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Box {
                            BookCoverBackdrop(book = currentBook, modifier = Modifier.matchParentSize())
                            Column {
                                BookDetailTopRow(
                                    book = currentBook,
                                    menuItems = bookMenuItems(currentBook, server, servers, inUpNext),
                                    onNavigateBack = onNavigateBack,
                                    onMenuSelect = { openMenuItem(currentBook, it) },
                                )
                                BookDetailHero(
                                    book = currentBook,
                                    hardcoverUserEntry = hardcoverUserEntry,
                                    progress = progress,
                                    sourceAppearance = sourceAppearance,
                                    onCoverClick = { coverZoomed = true },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        BookDetailActionButtons(
                            book = currentBook,
                            server = server,
                            progress = progress,
                            readStatus = readStatus,
                            downloading = downloading,
                            onOpenReader = onOpenReader,
                            onOpenStreamingReader = onOpenStreamingReader,
                            onDownload = { viewModel.downloadBook() },
                            onDownloadBlocked = {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "Your account doesn't have download permission on this server",
                                    )
                                }
                            },
                            onMarkFinished = { viewModel.updateReadStatus(ReadStatus.READ) },
                        )

                        val gd = grimmoryDetail
                        val bookDescription = currentBook.description?.takeIf { it.isNotBlank() }
                            ?: gd?.description?.takeIf { it.isNotBlank() }
                            ?: hardcoverMatch?.description?.takeIf { it.isNotBlank() }
                        val pageCount = currentBook.pageCount ?: gd?.pageCount ?: hardcoverMatch?.pages
                        val published = (
                            currentBook.publishedDate ?: gd?.publishedDate
                                ?: hardcoverMatch?.releaseYear?.toString()
                            )?.let(::formatPublishedDate)
                        val language = currentBook.language ?: gd?.language

                        Spacer(modifier = Modifier.height(12.dp))
                        if (bookDescription != null) {
                            BookAboutCard(description = bookDescription)
                        }

                        BookInfoCard(
                            format = currentBook.format.name,
                            series = currentBook.series ?: gd?.seriesName,
                            seriesIndex = currentBook.seriesIndex ?: gd?.seriesNumber,
                            pageCount = pageCount,
                            language = language,
                            published = published,
                            publisher = currentBook.publisher ?: gd?.publisher,
                            isbn = gd?.isbn13,
                        )

                        BookMarksSection(
                            marks = marks,
                            // An audiobook plays from the server, and a Grimmory EPUB or PDF
                            // can be streamed from it, as the Read button does; others need the file.
                            onOpen = if (
                                currentBook.isDownloaded ||
                                currentBook.format == BookFormat.AUDIOBOOK ||
                                currentBook.canStreamFrom(server)
                            ) {
                                { mark -> mark.target?.let { onOpenReaderAt(currentBook.id, currentBook.format, it) } }
                            } else {
                                null
                            }
                        )

                        val fullMeta = grimmoryFullBook?.metadata
                        if (gd != null) {
                            BookRatingsCard(
                                personalRating = gd.personalRating,
                                goodreadsRating = fullMeta?.goodreadsRating,
                                goodreadsReviewCount = fullMeta?.goodreadsReviewCount,
                                amazonRating = fullMeta?.amazonRating,
                                amazonReviewCount = fullMeta?.amazonReviewCount,
                                hardcoverRating = fullMeta?.hardcoverRating,
                                hardcoverReviewCount = fullMeta?.hardcoverReviewCount,
                                onRatingChange = { viewModel.setPersonalRating(it) },
                            )
                        }

                        val currentServer = server
                        if (currentServer != null) {
                            val subjectList: List<String> =
                                grimmoryFullBook?.metadata?.categoryNames?.toList()
                                    ?: gd?.categories?.toList()
                                    ?: currentBook.subjects?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                                    ?: emptyList()
                            BookServerInfoCard(
                                server = currentServer,
                                grimmoryDetail = gd,
                                metadataScore = grimmoryFullBook?.metadataMatchScore,
                                subjects = subjectList,
                                primaryFileName = grimmoryFullBook?.primaryFile?.fileName,
                                onOpenLibrary = onOpenLibrary,
                            )
                        }

                        if (currentServer?.isGrimmory == true && currentBook.grimmoryBookId != null) {
                            BookReadStatusCard(
                                currentStatus = readStatus,
                                onStatusChange = { viewModel.updateReadStatus(it) },
                            )
                        }

                        if (seriesBooks.isNotEmpty()) {
                            BookSeriesCarousel(
                                seriesBooks = seriesBooks,
                                onBookClick = { item ->
                                    item.localBookId?.let(onOpenBookDetail)
                                },
                            )
                        }

                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
            if (coverZoomed && currentBook != null) {
                FullscreenCoverOverlay(
                    book = currentBook,
                    onDismiss = { coverZoomed = false },
                )
            }
        }
    }

    BookMenuDialogs(
        state = bookMenuState,
        servers = servers,
        organizeFactory = viewModel.organizeFilesViewModelFactory,
        handler = menuHandler,
    )
}

/** Back, the book's menu and share. It scrolls with the page instead of staying pinned. */
@Composable
private fun BookDetailTopRow(
    book: Book?,
    menuItems: List<BookMenuItem>,
    onNavigateBack: () -> Unit,
    onMenuSelect: (BookMenuItem) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onNavigateBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Spacer(modifier = Modifier.weight(1f))
        if (book != null) {
            Box {
                var menuOpen by remember { mutableStateOf(false) }
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more_options))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    BookActionsMenuItems(
                        items = menuItems,
                        onSelect = onMenuSelect,
                        onDismiss = { menuOpen = false },
                    )
                }
            }
        }
        val localPath = book?.localPath
        if (book?.isDownloaded == true && localPath != null) {
            val context = LocalContext.current
            IconButton(onClick = { shareBookFile(context, book) }) {
                Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share_book))
            }
        }
    }
}
