package com.quillshelf.reader.data.local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.quillshelf.reader.data.local.database.entity.DictionaryEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DictionaryDao {

    @Query("SELECT * FROM dictionary_entries ORDER BY created_at DESC, word COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<DictionaryEntryEntity>>

    @Query("SELECT * FROM dictionary_entries ORDER BY created_at DESC, word COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<DictionaryEntryEntity>

    @Query("SELECT * FROM dictionary_entries WHERE LOWER(word) = LOWER(:word) LIMIT 1")
    suspend fun getByWord(word: String): DictionaryEntryEntity?

    @Upsert
    suspend fun upsert(entity: DictionaryEntryEntity)

    @Query("DELETE FROM dictionary_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM dictionary_entries")
    suspend fun deleteAll()
}
