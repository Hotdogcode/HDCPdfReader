package com.hotdogcode.pdfreader.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "notes", indices = [Index(value = ["documentUri"])])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val documentUri: String,
    val pageNumber: Int,
    val content: String,
    /** If linked to a highlight */
    val highlightId: Long? = null,
    /** Position on page (0..1 normalized) when not linked to text */
    val positionX: Float? = null,
    val positionY: Float? = null,
    val createdAt: Long,
    val updatedAt: Long
)
