package com.hotdogcode.pdfreader.data.repository

import com.hotdogcode.pdfreader.data.db.dao.BookmarkDao
import com.hotdogcode.pdfreader.data.db.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

class BookmarkRepository(private val bookmarkDao: BookmarkDao) {

    fun getBookmarks(documentUri: String): Flow<List<BookmarkEntity>> =
        bookmarkDao.getByDocument(documentUri)

    suspend fun getBookmarksOnce(documentUri: String): List<BookmarkEntity> =
        bookmarkDao.getByDocumentOnce(documentUri)

    suspend fun addBookmark(documentUri: String, pageNumber: Int, label: String? = null): Long {
        val entity = BookmarkEntity(
            documentUri = documentUri,
            pageNumber = pageNumber,
            label = label,
            createdAt = System.currentTimeMillis()
        )
        return bookmarkDao.insert(entity)
    }

    suspend fun removeBookmark(bookmark: BookmarkEntity) {
        bookmarkDao.delete(bookmark)
    }

    suspend fun removeBookmarkById(id: Long) {
        bookmarkDao.deleteById(id)
    }

    suspend fun hasBookmark(documentUri: String, pageNumber: Int): Boolean =
        bookmarkDao.exists(documentUri, pageNumber)
}
