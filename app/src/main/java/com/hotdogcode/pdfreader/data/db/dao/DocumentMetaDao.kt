package com.hotdogcode.pdfreader.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hotdogcode.pdfreader.data.db.entity.DocumentMetaEntity

@Dao
interface DocumentMetaDao {
    @Query("SELECT * FROM document_meta WHERE documentUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): DocumentMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(meta: DocumentMetaEntity)
}
