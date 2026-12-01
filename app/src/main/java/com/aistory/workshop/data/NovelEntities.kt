package com.aistory.workshop.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "works", indices = [Index("updatedAt")])
data class WorkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String = "",
    val description: String = "",
    val genre: String = "",
    val coverUri: String? = null,
    val sourceType: String = "original",
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "chapters",
    indices = [Index(value = ["workId", "chapterIndex"], unique = true)]
)
data class ChapterEntity(
    @PrimaryKey val id: String,
    val workId: String,
    val volumeIndex: Int = 1,
    val chapterIndex: Int,
    val title: String,
    val content: String,
    val sourceType: String = "original",
    val wordCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "characters", indices = [Index(value = ["workId", "name"])])
data class CharacterEntity(
    @PrimaryKey val id: String,
    val workId: String,
    val name: String,
    val aliasesJson: String = "[]",
    val profile: String = "",
    val currentState: String = "",
    val confirmed: Boolean = false,
    val updatedAt: Long
)

@Entity(tableName = "story_memories", indices = [Index(value = ["workId", "memoryType"])])
data class StoryMemoryEntity(
    @PrimaryKey val id: String,
    val workId: String,
    val memoryType: String,
    val content: String,
    val sourceChapterId: String? = null,
    val evidence: String = "",
    val confidence: Float = 0.0f,
    val confirmed: Boolean = false,
    val updatedAt: Long
)
