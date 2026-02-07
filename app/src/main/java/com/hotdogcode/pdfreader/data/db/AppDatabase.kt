package com.hotdogcode.pdfreader.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.hotdogcode.pdfreader.data.db.dao.BookmarkDao
import com.hotdogcode.pdfreader.data.db.dao.DocumentMetaDao
import com.hotdogcode.pdfreader.data.db.dao.HighlightDao
import com.hotdogcode.pdfreader.data.db.dao.NoteDao
import com.hotdogcode.pdfreader.data.db.dao.RecentFileDao
import com.hotdogcode.pdfreader.data.db.entity.BookmarkEntity
import com.hotdogcode.pdfreader.data.db.entity.DocumentMetaEntity
import com.hotdogcode.pdfreader.data.db.entity.HighlightEntity
import com.hotdogcode.pdfreader.data.db.entity.NoteEntity
import com.hotdogcode.pdfreader.data.db.entity.RecentFileEntity

@Database(
    entities = [
        RecentFileEntity::class,
        DocumentMetaEntity::class,
        BookmarkEntity::class,
        HighlightEntity::class,
        NoteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recentFileDao(): RecentFileDao
    abstract fun documentMetaDao(): DocumentMetaDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun highlightDao(): HighlightDao
    abstract fun noteDao(): NoteDao

    companion object {
        private const val DB_NAME = "focuspdf.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                ).build().also { instance = it }
            }
        }
    }
}
