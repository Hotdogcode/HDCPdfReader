package com.hotdogcode.pdfreader.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "highlights", indices = [Index(value = ["documentUri"])])
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val documentUri: String,
    val pageNumber: Int,
    /** ARGB color value */
    val color: Int,
    /** JSON or text anchor for restoration; e.g. bounding rects or quoted text */
    val anchorData: String,
    val selectedText: String? = null,
    val createdAt: Long
)
