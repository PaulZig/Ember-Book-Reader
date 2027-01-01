package com.ember.reader.ui.upload

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ember.reader.core.grimmory.BookdropClient
import com.ember.reader.core.grimmory.GrimmoryLibraryFull
import com.ember.reader.core.grimmory.GrimmoryUploadClient
import com.ember.reader.core.model.BookFormat
import com.ember.reader.core.model.Server
import com.ember.reader.core.repository.BookRepository
import com.ember.reader.core.repository.LocalBookLinker
import com.ember.reader.core.repository.ServerRepository
import com.ember.reader.navigation.Routes
import com.ember.reader.ui.common.friendlyErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

enum class UploadDestination { Library, BookDrop }

data class PickedFile(
    val uri: Uri,
    val name: String,
    val size: Long,
    val mimeType: String,
)

data class UploadBookUiState(
    val serverName: String = "",
    val destination: UploadDestination = UploadDestination.Library,
    val libraries: List<GrimmoryLibraryFull> = emptyList(),
    val librariesLoading: Boolean = false,
    val selectedLibraryId: Long? = null,
    val selectedPathId: Long? = null,
    val selectedFile: PickedFile? = null,
    /** null = idle. 0..1 = uploading. */
    val uploadProgress: Float? = null,
    val errorMessage: String? = null,
    val uploadedSuccessfully: Boolean = false,
    /** After an upload of a book from the library, what came of tying it to the uploaded copy. */
    val successMessage: String? = null,
    /** The library book [selectedFile] comes from, to link to the upload; null for a picked file. */
    val sourceBookId: String? = null,
    /** Uploaded, and waiting for Grimmory to add the book so it can be linked. */
    val linking: Boolean = false,
) {
    val isUploading: Boolean get() = uploadProgress != null || linking

    val selectedLibrary: GrimmoryLibraryFull?
        get() = libraries.firstOrNull { it.id == selectedLibraryId }

    val canUpload: Boolean
        get() = !isUploading && selectedFile != null && when (destination) {
            UploadDestination.Library -> selectedLibraryId != null && selectedPathId != null
            UploadDestination.BookDrop -> true
        }
}

@HiltViewModel
class UploadBookViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val serverRepository: ServerRepository,
    private val bookdropClient: BookdropClient,
    private val uploadClient: GrimmoryUploadClient,
    private val bookRepository: BookRepository,
    private val linker: LocalBookLinker,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val serverId: Long = savedStateHandle.get<Long>(Routes.ARG_SERVER_ID)
        ?: error("UploadBookScreen requires a serverId nav argument")

    private val _state = MutableStateFlow(UploadBookUiState())
    val state: StateFlow<UploadBookUiState> = _state.asStateFlow()

    private val sourceBookId: String? = savedStateHandle.get<String>(Routes.ARG_BOOK_ID)

    private var uploadJob: Job? = null

    init {
        sourceBookId?.let { bookId -> viewModelScope.launch { selectLibraryBook(bookId) } }
        viewModelScope.launch {
            val server = serverRepository.getById(serverId)
            if (server == null || !server.isGrimmory) {
                _state.update { it.copy(errorMessage = "Server not found") }
                return@launch
            }
            _state.update { it.copy(serverName = server.name) }
            loadLibraries(server)
        }
    }

    fun setDestination(destination: UploadDestination) {
        if (_state.value.isUploading) return
        _state.update { it.copy(destination = destination) }
    }

    fun selectLibrary(libraryId: Long) {
        if (_state.value.isUploading) return
        _state.update { it.copy(selectedLibraryId = libraryId, selectedPathId = null) }
    }

    fun selectPath(pathId: Long) {
        if (_state.value.isUploading) return
        _state.update { it.copy(selectedPathId = pathId) }
    }

    fun setFileFromUri(uri: Uri) {
        if (_state.value.isUploading) return
        val picked = readFileInfo(uri) ?: run {
            _state.update { it.copy(errorMessage = "Couldn't read the selected file") }
            return
        }
        _state.update { it.copy(selectedFile = picked, sourceBookId = null, errorMessage = null) }
    }

    /** Makes the library's book [bookId] the file to upload, named after its title and author. */
    private suspend fun selectLibraryBook(bookId: String) {
        val book = bookRepository.getById(bookId)
        val file = book?.localPath?.let(::File)?.takeIf { it.exists() }
        if (book == null || file == null) {
            _state.update { it.copy(errorMessage = "The book's file isn't on this device") }
            return
        }
        val extension = file.extension.ifBlank { "epub" }
        val name = listOfNotNull(book.title, book.author).joinToString(" - ")
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val mimeType = if (book.format == BookFormat.PDF) "application/pdf" else "application/epub+zip"
        _state.update {
            it.copy(
                selectedFile = PickedFile(Uri.fromFile(file), "$name.$extension", file.length(), mimeType),
                sourceBookId = bookId,
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun consumeSuccess() {
        _state.update { it.copy(uploadedSuccessfully = false, successMessage = null) }
    }

    fun upload() {
        val snapshot = _state.value
        if (!snapshot.canUpload) return
        val file = snapshot.selectedFile ?: return
        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            val server = serverRepository.getById(serverId)
            if (server == null) {
                _state.update { it.copy(errorMessage = "Server not found") }
                return@launch
            }
            _state.update { it.copy(uploadProgress = 0f, errorMessage = null) }

            val result = when (snapshot.destination) {
                UploadDestination.Library -> {
                    val libId = snapshot.selectedLibraryId ?: return@launch
                    val pathId = snapshot.selectedPathId ?: return@launch
                    uploadClient.uploadToLibrary(
                        baseUrl = server.url,
                        serverId = serverId,
                        libraryId = libId,
                        pathId = pathId,
                        fileUri = file.uri,
                        displayName = file.name,
                        mimeType = file.mimeType,
                        onProgress = { sent, total -> updateProgress(sent, total) },
                    )
                }
                UploadDestination.BookDrop -> uploadClient.uploadToBookdrop(
                    baseUrl = server.url,
                    serverId = serverId,
                    fileUri = file.uri,
                    displayName = file.name,
                    mimeType = file.mimeType,
                    onProgress = { sent, total -> updateProgress(sent, total) },
                )
            }

            result
                .onSuccess {
                    Timber.d("Upload: ${file.name} -> ${snapshot.destination} succeeded")
                    val bookId = snapshot.sourceBookId
                    val message = when {
                        bookId == null -> null
                        snapshot.destination == UploadDestination.BookDrop ->
                            "${file.name} sent to Book Drop. Once it's in the library, " +
                                "use Relink to Server on the book to sync it"
                        else -> {
                            _state.update { it.copy(uploadProgress = null, linking = true) }
                            val linked = linker.linkAfterUpload(bookId, serverId)
                            if (linked != null) {
                                "${file.name} uploaded and linked: its progress now syncs"
                            } else {
                                "${file.name} uploaded, but Grimmory hasn't listed it yet. " +
                                    "Use Relink to Server on the book later to sync it"
                            }
                        }
                    }
                    _state.update {
                        it.copy(
                            uploadProgress = null,
                            linking = false,
                            uploadedSuccessfully = true,
                            successMessage = message,
                        )
                    }
                }
                .onFailure { err ->
                    Timber.w(err, "Upload: ${file.name} -> ${snapshot.destination} failed")
                    _state.update {
                        it.copy(
                            uploadProgress = null,
                            errorMessage = friendlyErrorMessage(err),
                        )
                    }
                }
        }
    }

    private fun updateProgress(sent: Long, total: Long) {
        val progress = if (total > 0L) (sent.toFloat() / total).coerceIn(0f, 1f) else 0f
        _state.update { it.copy(uploadProgress = progress) }
    }

    private suspend fun loadLibraries(server: Server) {
        _state.update { it.copy(librariesLoading = true) }
        bookdropClient.getLibrariesWithPaths(server.url, server.id)
            .onSuccess { libs ->
                _state.update { it.copy(libraries = libs, librariesLoading = false) }
            }
            .onFailure { err ->
                _state.update {
                    it.copy(
                        librariesLoading = false,
                        errorMessage = friendlyErrorMessage(err),
                    )
                }
            }
    }

    private fun readFileInfo(uri: Uri): PickedFile? {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val cursor = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        ) ?: return null
        return cursor.use { c ->
            if (!c.moveToFirst()) return@use null
            val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
            val name = if (nameIdx >= 0 && !c.isNull(nameIdx)) c.getString(nameIdx) else "book"
            val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else -1L
            PickedFile(uri = uri, name = name, size = size, mimeType = mimeType)
        }
    }
}
