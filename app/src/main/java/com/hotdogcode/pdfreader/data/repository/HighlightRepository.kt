package com.hotdogcode.pdfreader.data.repository

import com.hotdogcode.pdfreader.data.db.dao.HighlightDao
import com.hotdogcode.pdfreader.data.db.entity.HighlightEntity
import kotlinx.coroutines.flow.Flow

class HighlightRepository(private val highlightDao: HighlightDao) {

    fun getHighlights(documentUri: String): Flow<List<HighlightEntity>> =
        highlightDao.getByDocument(documentUri)

    suspend fun getHighlightsOnce(documentUri: String): List<HighlightEntity> =
        highlightDao.getByDocumentOnce(documentUri)

    suspend fun addHighlight(
        documentUri: String,
        pageNumber: Int,
        color: Int,
        anchorData: String,
        selectedText: String? = null
    ): Long {
        val entity = HighlightEntity(
            documentUri = documentUri,
            pageNumber = pageNumber,
            color = color,
            anchorData = anchorData,
            selectedText = selectedText,
            createdAt = System.currentTimeMillis()
        )
        return highlightDao.insert(entity)
    }

    suspend fun removeHighlight(highlight: HighlightEntity) {
        highlightDao.delete(highlight)
    }

    suspend fun removeHighlightById(id: Long) {
        highlightDao.deleteById(id)
    }
}
