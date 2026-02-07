package com.hotdogcode.pdfreader

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.hotdogcode.pdfreader.data.db.AppDatabase
import com.hotdogcode.pdfreader.data.repository.BookmarkRepository
import com.hotdogcode.pdfreader.data.repository.DocumentRepository
import com.hotdogcode.pdfreader.data.repository.HighlightRepository
import com.hotdogcode.pdfreader.data.repository.NoteRepository

class FocusPdfApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    val documentRepository: DocumentRepository by lazy {
        DocumentRepository(
            recentFileDao = database.recentFileDao(),
            documentMetaDao = database.documentMetaDao()
        )
    }

    val bookmarkRepository: BookmarkRepository by lazy {
        BookmarkRepository(database.bookmarkDao())
    }

    val highlightRepository: HighlightRepository by lazy {
        HighlightRepository(database.highlightDao())
    }

    val noteRepository: NoteRepository by lazy {
        NoteRepository(database.noteDao())
    }

    /**
     * PFD opened in the document-picker callback (Activity has permission).
     * Reader takes it and clears so we never open from a context without permission.
     */
    @Volatile
    private var pendingPfdUri: String? = null

    @Volatile
    private var pendingPfd: ParcelFileDescriptor? = null

    fun setPendingPfd(uri: String, pfd: ParcelFileDescriptor) {
        pendingPfdUri?.let { takePendingPfd(it)?.close() }
        pendingPfdUri = uri
        pendingPfd = pfd
    }

    /** Returns and clears the stored PFD if the URI matches. */
    fun takePendingPfd(uri: String): ParcelFileDescriptor? {
        if (pendingPfdUri != uri) return null
        val pfd = pendingPfd
        pendingPfd = null
        pendingPfdUri = null
        return pfd
    }

    /** URI to navigate to after picker returns (used when picker is launched from MainActivity). */
    private val _pendingUriToNavigate = MutableStateFlow<String?>(null)
    val pendingUriToNavigate: StateFlow<String?> = _pendingUriToNavigate.asStateFlow()

    fun setPendingUriToNavigate(uri: String) {
        _pendingUriToNavigate.value = uri
    }

    fun clearPendingUriToNavigate() {
        _pendingUriToNavigate.value = null
    }

    private val prefs: SharedPreferences by lazy {
        getSharedPreferences("focus_pdf_prefs", Context.MODE_PRIVATE)
    }

    private val DARK_MODE_KEY = "dark_mode"

    fun getDarkMode(): Boolean = prefs.getBoolean(DARK_MODE_KEY, false)

    fun setDarkMode(dark: Boolean) {
        prefs.edit().putBoolean(DARK_MODE_KEY, dark).apply()
    }
}
