package com.hotdogcode.pdfreader.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.hotdogcode.pdfreader.FocusPdfApplication
import com.hotdogcode.pdfreader.data.db.entity.BookmarkEntity
import com.hotdogcode.pdfreader.data.db.entity.HighlightEntity
import com.hotdogcode.pdfreader.data.db.entity.NoteEntity
import com.hotdogcode.pdfreader.data.repository.BookmarkRepository
import com.hotdogcode.pdfreader.data.repository.DocumentRepository
import com.hotdogcode.pdfreader.data.repository.HighlightRepository
import com.hotdogcode.pdfreader.data.repository.NoteRepository
import com.hotdogcode.pdfreader.pdf.PdfRendererWrapper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ReaderState(
    val documentUri: String = "",
    val displayName: String = "",
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val lastPageRestored: Int = 0,
    val isOpen: Boolean = false,
    val openError: String? = null,
    val pageBitmap: Bitmap? = null,
    /** Page index this [pageBitmap] belongs to; only show bitmap when pager page == this. */
    val pageBitmapPage: Int = -1,
    val isLoadingPage: Boolean = false,
    val zoomScale: Float = 1f,
    val panOffsetX: Float = 0f,
    val panOffsetY: Float = 0f,
    val fitMode: FitMode = FitMode.FIT_WIDTH,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val highlights: List<HighlightEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val showThumbnails: Boolean = false,
    val showBookmarks: Boolean = false,
    val showNotes: Boolean = false,
    val showSearch: Boolean = false,
    val searchQuery: String = "",
    val searchPageResult: Int? = null,
    /** Thumbnail bitmaps for the thumbnails panel: pageIndex -> bitmap. */
    val thumbnails: Map<Int, Bitmap> = emptyMap(),
)

enum class FitMode { FIT_WIDTH, FIT_PAGE, FREE }

class ReaderViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val app = application as FocusPdfApplication
    private val docRepo: DocumentRepository = app.documentRepository
    private val bookmarkRepo: BookmarkRepository = app.bookmarkRepository
    private val highlightRepo: HighlightRepository = app.highlightRepository
    private val noteRepo: NoteRepository = app.noteRepository

    private val uri: String = URLDecoder.decode(
        checkNotNull(savedStateHandle.get<String>("uri")) { "Reader requires uri" },
        StandardCharsets.UTF_8.toString()
    )

    private var pdfRenderer: PdfRendererWrapper? = null
    private var renderJob: Job? = null

    private val _state = MutableStateFlow(ReaderState(documentUri = uri))
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    private val bookmarksFlow = bookmarkRepo.getBookmarks(uri)
    private val highlightsFlow = highlightRepo.getHighlights(uri)
    private val notesFlow = noteRepo.getNotes(uri)

    init {
        viewModelScope.launch {
            combine(bookmarksFlow, highlightsFlow, notesFlow) { b, h, n ->
                Triple(b, h, n)
            }.collect { (b, h, n) ->
                _state.update {
                    it.copy(bookmarks = b, highlights = h, notes = n)
                }
            }
        }
    }

    /**
     * Call from UI. Uses PFD opened in document-picker callback when available;
     * otherwise uses the provided opener (Activity context) for recent files.
     */
    fun openPdfWith(openPfd: (Uri) -> android.os.ParcelFileDescriptor) {
        viewModelScope.launch { openPdf(openPfd) }
    }

    private suspend fun openPdf(openPfd: (Uri) -> android.os.ParcelFileDescriptor) {
        val wrapper = app.takePendingPfd(uri)?.let { pfd ->
            PdfRendererWrapper.fromPfd(Uri.parse(uri), pfd)
        } ?: PdfRendererWrapper.fromOpener(Uri.parse(uri), openPfd)
        wrapper.open()
            .onSuccess {
                val count = wrapper.getPageCount()
                val lastPage = docRepo.getLastPage(uri)
                pdfRenderer = wrapper
                _state.update {
                    it.copy(
                        pageCount = count,
                        isOpen = true,
                        openError = null,
                        lastPageRestored = lastPage,
                        currentPage = lastPage.coerceIn(0, (count - 1).coerceAtLeast(0))
                    )
                }
                docRepo.addOrUpdateRecent(uri, uri.substringAfterLast('/'), count)
                loadPage(lastPage.coerceIn(0, (count - 1).coerceAtLeast(0)))
            }
            .onFailure { e ->
                _state.update {
                    it.copy(openError = e.message ?: "Failed to open PDF")
                }
            }
    }

    fun loadPage(pageIndex: Int) {
        if (pageIndex < 0 || pageIndex >= _state.value.pageCount) return
        _state.update { it.copy(currentPage = pageIndex, isLoadingPage = true) }
        viewModelScope.launch { docRepo.saveLastPage(uri, pageIndex) }
        renderJob?.cancel()
        val requestedPage = pageIndex
        renderJob = viewModelScope.launch {
            val renderer = pdfRenderer ?: return@launch
            val width = (_state.value.pageBitmap?.width ?: 1080).coerceAtLeast(1)
            val height = (_state.value.pageBitmap?.height ?: 1440).coerceAtLeast(1)
            renderer.renderPage(requestedPage, width, height).onSuccess { bitmap ->
                if (_state.value.currentPage == requestedPage) {
                    _state.update {
                        it.copy(pageBitmap = bitmap, pageBitmapPage = requestedPage, isLoadingPage = false)
                    }
                }
            }.onFailure {
                if (_state.value.currentPage == requestedPage) {
                    _state.update { it.copy(isLoadingPage = false) }
                }
            }
        }
    }

    fun setPageSize(width: Int, height: Int) {
        val page = _state.value.currentPage
        if (page < 0 || page >= _state.value.pageCount) return
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            pdfRenderer?.renderPage(page, width, height)?.onSuccess { bitmap ->
                if (_state.value.currentPage == page) {
                    _state.update { it.copy(pageBitmap = bitmap, pageBitmapPage = page) }
                }
            }
        }
    }

    private val thumbnailWidth = 120
    private val thumbnailHeight = 170

    /** Load a thumbnail for the thumbnails panel. No-op if already loaded. */
    fun loadThumbnail(pageIndex: Int) {
        if (pageIndex < 0 || pageIndex >= _state.value.pageCount) return
        if (_state.value.thumbnails.containsKey(pageIndex)) return
        viewModelScope.launch {
            pdfRenderer?.renderPage(
                pageIndex,
                thumbnailWidth,
                thumbnailHeight,
                forThumbnail = true
            )?.onSuccess { bitmap ->
                if (bitmap != null) {
                    _state.update {
                        it.copy(thumbnails = it.thumbnails + (pageIndex to bitmap))
                    }
                }
            }
        }
    }

    fun nextPage() {
        val p = _state.value.currentPage
        if (p + 1 < _state.value.pageCount) loadPage(p + 1)
    }

    fun previousPage() {
        val p = _state.value.currentPage
        if (p > 0) loadPage(p - 1)
    }

    private val minZoom = 0.5f
    private val maxZoom = 5f
    private val zoomStep = 0.25f

    fun setZoom(scale: Float) {
        _state.update {
            val newScale = scale.coerceIn(minZoom, maxZoom)
            it.copy(
                zoomScale = newScale,
                fitMode = FitMode.FREE,
                panOffsetX = if (newScale == 1f) 0f else it.panOffsetX,
                panOffsetY = if (newScale == 1f) 0f else it.panOffsetY
            )
        }
    }

    fun addPan(dx: Float, dy: Float) {
        _state.update {
            it.copy(
                panOffsetX = it.panOffsetX + dx,
                panOffsetY = it.panOffsetY + dy
            )
        }
    }

    fun zoomIn() {
        _state.update {
            it.copy(
                zoomScale = (it.zoomScale + zoomStep).coerceIn(minZoom, maxZoom),
                fitMode = FitMode.FREE
            )
        }
    }

    fun zoomOut() {
        _state.update {
            it.copy(
                zoomScale = (it.zoomScale - zoomStep).coerceIn(minZoom, maxZoom),
                fitMode = FitMode.FREE
            )
        }
    }

    fun setFitMode(mode: FitMode) {
        _state.update { it.copy(fitMode = mode) }
    }

    fun toggleThumbnails() {
        _state.update { it.copy(showThumbnails = !it.showThumbnails) }
    }

    fun toggleBookmarks() {
        _state.update { it.copy(showBookmarks = !it.showBookmarks) }
    }

    fun toggleNotes() {
        _state.update { it.copy(showNotes = !it.showNotes) }
    }

    fun toggleSearch() {
        _state.update { it.copy(showSearch = !it.showSearch, searchQuery = "", searchPageResult = null) }
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun jumpToPageFromSearch(pageNumber: Int) {
        val zeroIndexed = (pageNumber - 1).coerceIn(0, _state.value.pageCount - 1)
        loadPage(zeroIndexed)
        _state.update { it.copy(showSearch = false, searchPageResult = pageNumber) }
    }

    fun addBookmark(label: String? = null) {
        viewModelScope.launch {
            bookmarkRepo.addBookmark(uri, _state.value.currentPage, label)
        }
    }

    fun removeBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { bookmarkRepo.removeBookmark(bookmark) }
    }

    fun addHighlight(color: Int, anchorData: String, selectedText: String?) {
        viewModelScope.launch {
            highlightRepo.addHighlight(uri, _state.value.currentPage, color, anchorData, selectedText)
        }
    }

    fun removeHighlight(highlight: HighlightEntity) {
        viewModelScope.launch { highlightRepo.removeHighlight(highlight) }
    }

    fun addNote(content: String, highlightId: Long? = null, positionX: Float? = null, positionY: Float? = null) {
        viewModelScope.launch {
            noteRepo.addNote(uri, _state.value.currentPage, content, highlightId, positionX, positionY)
        }
    }

    fun updateNote(note: NoteEntity) {
        viewModelScope.launch { noteRepo.updateNote(note) }
    }

    fun removeNote(note: NoteEntity) {
        viewModelScope.launch { noteRepo.removeNote(note) }
    }

    override fun onCleared() {
        super.onCleared()
        renderJob?.cancel()
        pdfRenderer?.close()
        pdfRenderer = null
    }
}
