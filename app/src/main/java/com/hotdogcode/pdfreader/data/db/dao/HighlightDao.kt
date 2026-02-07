package com.hotdogcode.pdfreader.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.hotdogcode.pdfreader.data.db.entity.HighlightEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HighlightDao {
    @Query("SELECT * FROM highlights WHERE documentUri = :documentUri ORDER BY pageNumber ASC, id ASC")
    fun getByDocument(documentUri: String): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights WHERE documentUri = :documentUri ORDER BY pageNumber ASC, id ASC")
    suspend fun getByDocumentOnce(documentUri: String): List<HighlightEntity>

    @Insert
    suspend fun insert(highlight: HighlightEntity): Long

    @Delete
    suspend fun delete(highlight: HighlightEntity)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteById(id: Long)
}
