package com.aistory.workshop.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NovelDao {
    @Query("SELECT * FROM works ORDER BY updatedAt DESC")
    fun observeWorks(): Flow<List<WorkEntity>>

    @Query("SELECT * FROM works WHERE id = :workId LIMIT 1")
    suspend fun getWork(workId: String): WorkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWork(work: WorkEntity)

    @Query("DELETE FROM works WHERE id = :workId")
    suspend fun deleteWork(workId: String)

    @Query("SELECT * FROM chapters WHERE workId = :workId ORDER BY volumeIndex, chapterIndex")
    fun observeChapters(workId: String): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE id = :chapterId LIMIT 1")
    suspend fun getChapter(chapterId: String): ChapterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapter(chapter: ChapterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapters(chapters: List<ChapterEntity>)

    @Transaction
    suspend fun insertWorkWithChapters(work: WorkEntity, chapters: List<ChapterEntity>) {
        upsertWork(work)
        upsertChapters(chapters)
    }

    @Query("DELETE FROM chapters WHERE workId = :workId")
    suspend fun deleteChaptersForWork(workId: String)

    @Query("SELECT * FROM characters WHERE workId = :workId ORDER BY name")
    fun observeCharacters(workId: String): Flow<List<CharacterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacter(character: CharacterEntity)

    @Query("SELECT * FROM story_memories WHERE workId = :workId ORDER BY confirmed DESC, updatedAt DESC")
    fun observeMemories(workId: String): Flow<List<StoryMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: StoryMemoryEntity)

    @Query("DELETE FROM story_memories WHERE id = :memoryId")
    suspend fun deleteMemory(memoryId: String)

    @Transaction
    suspend fun replaceChapters(workId: String, chapters: List<ChapterEntity>) {
        deleteChaptersForWork(workId)
        upsertChapters(chapters)
    }
}
