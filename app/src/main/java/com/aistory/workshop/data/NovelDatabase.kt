package com.aistory.workshop.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkEntity::class,
        ChapterEntity::class,
        CharacterEntity::class,
        StoryMemoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class NovelDatabase : RoomDatabase() {
    abstract fun novelDao(): NovelDao

    companion object {
        @Volatile private var INSTANCE: NovelDatabase? = null

        fun getInstance(context: Context): NovelDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovelDatabase::class.java,
                    "ai_novel_workshop.db"
                ).build().also { INSTANCE = it }
            }
    }
}
