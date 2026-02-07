package com.hotdogcode.pdfreader.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey
    val uri: String,
    val displayName: String,
    val lastOpenedAt: Long,
    val pageCount: Int = 0
)
