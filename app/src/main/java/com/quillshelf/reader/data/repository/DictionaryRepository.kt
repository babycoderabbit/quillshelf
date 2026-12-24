package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.DictionaryEntry
import kotlinx.coroutines.flow.Flow

interface DictionaryRepository {
    fun observeAllWords(): Flow<List<DictionaryEntry>>
    suspend fun addWord(word: String, definition: String? = null)
    suspend fun updateWord(id: Long, word: String, definition: String?)
    suspend fun deleteWord(id: Long)
    fun observeWordCount(): Flow<Int>
}
