package com.hotdogcode.pdfreader.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.hotdogcode.pdfreader.data.db.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE documentUri = :documentUri ORDER BY pageNumber ASC, id ASC")
    fun getByDocument(documentUri: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE documentUri = :documentUri ORDER BY pageNumber ASC, id ASC")
    suspend fun getByDocumentOnce(documentUri: String): List<NoteEntity>

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}
