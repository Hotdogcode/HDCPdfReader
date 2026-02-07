package com.hotdogcode.pdfreader.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "document_meta")
data class DocumentMetaEntity(
    @PrimaryKey
    val documentUri: String,
    val lastPage: Int,
    val updatedAt: Long
)
