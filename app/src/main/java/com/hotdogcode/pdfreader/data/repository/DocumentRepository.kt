package com.hotdogcode.pdfreader.data.repository

import com.hotdogcode.pdfreader.data.db.dao.DocumentMetaDao
import com.hotdogcode.pdfreader.data.db.dao.RecentFileDao
import com.hotdogcode.pdfreader.data.db.entity.DocumentMetaEntity
import com.hotdogcode.pdfreader.data.db.entity.RecentFileEntity
import kotlinx.coroutines.flow.Flow

class DocumentRepository(
    private val recentFileDao: RecentFileDao,
    private val documentMetaDao: DocumentMetaDao
) {
    fun getRecentFiles(): Flow<List<RecentFileEntity>> = recentFileDao.getAllRecent()

    suspend fun addOrUpdateRecent(uri: String, displayName: String, pageCount: Int) {
        val now = System.currentTimeMillis()
        recentFileDao.insertOrUpdate(
            RecentFileEntity(uri = uri, displayName = displayName, lastOpenedAt = now, pageCount = pageCount)
        )
        documentMetaDao.insertOrUpdate(
            DocumentMetaEntity(documentUri = uri, lastPage = 0, updatedAt = now)
        )
    }

    suspend fun getLastPage(uri: String): Int {
        return documentMetaDao.getByUri(uri)?.lastPage ?: 0
    }

    suspend fun saveLastPage(uri: String, page: Int) {
        documentMetaDao.insertOrUpdate(
            DocumentMetaEntity(documentUri = uri, lastPage = page, updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun removeFromRecent(uri: String) {
        recentFileDao.remove(uri)
    }
}
