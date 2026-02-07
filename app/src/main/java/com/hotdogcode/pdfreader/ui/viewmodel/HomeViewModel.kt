package com.hotdogcode.pdfreader.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hotdogcode.pdfreader.FocusPdfApplication
import com.hotdogcode.pdfreader.data.db.entity.RecentFileEntity
import com.hotdogcode.pdfreader.data.repository.DocumentRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val docRepo: DocumentRepository =
        (application as FocusPdfApplication).documentRepository

    val recentFiles: StateFlow<List<RecentFileEntity>> = docRepo.getRecentFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun removeFromRecent(uri: String) {
        viewModelScope.launch { docRepo.removeFromRecent(uri) }
    }
}
