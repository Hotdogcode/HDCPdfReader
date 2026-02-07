package com.hotdogcode.pdfreader.data.repository

import com.hotdogcode.pdfreader.data.db.dao.NoteDao
import com.hotdogcode.pdfreader.data.db.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

class NoteRepository(private val noteDao: NoteDao) {

    fun getNotes(documentUri: String): Flow<List<NoteEntity>> =
        noteDao.getByDocument(documentUri)

    suspend fun getNotesOnce(documentUri: String): List<NoteEntity> =
        noteDao.getByDocumentOnce(documentUri)

    suspend fun addNote(
        documentUri: String,
        pageNumber: Int,
        content: String,
        highlightId: Long? = null,
        positionX: Float? = null,
        positionY: Float? = null
    ): Long {
        val now = System.currentTimeMillis()
        val entity = NoteEntity(
            documentUri = documentUri,
            pageNumber = pageNumber,
            content = content,
            highlightId = highlightId,
            positionX = positionX,
            positionY = positionY,
            createdAt = now,
            updatedAt = now
        )
        return noteDao.insert(entity)
    }

    suspend fun updateNote(note: NoteEntity) {
        val updated = note.copy(updatedAt = System.currentTimeMillis())
        noteDao.update(updated)
    }

    suspend fun removeNote(note: NoteEntity) {
        noteDao.delete(note)
    }

    suspend fun removeNoteById(id: Long) {
        noteDao.deleteById(id)
    }
}
