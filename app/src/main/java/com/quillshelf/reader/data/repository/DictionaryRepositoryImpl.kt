package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.DictionaryDao
import com.quillshelf.reader.data.local.database.entity.DictionaryEntryEntity
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.domain.model.DictionaryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DictionaryRepositoryImpl @Inject constructor(
    private val dictionaryDao: DictionaryDao
) : DictionaryRepository {

    override fun observeAllWords(): Flow<List<DictionaryEntry>> =
        dictionaryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun addWord(word: String, definition: String?) {
        val trimmedWord = word.trim()
        if (trimmedWord.isEmpty()) return
        val existing = dictionaryDao.getByWord(trimmedWord)
        val sanitizedDefinition = definition?.trim()?.takeIf { it.isNotEmpty() }
        dictionaryDao.upsert(
            DictionaryEntryEntity(
                id = existing?.id ?: 0L,
                word = existing?.word ?: trimmedWord,
                definition = sanitizedDefinition ?: existing?.definition,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
    }

    override suspend fun updateWord(id: Long, word: String, definition: String?) {
        val trimmedWord = word.trim()
        if (trimmedWord.isEmpty()) return
        val existingById = dictionaryDao.getAllOnce().firstOrNull { it.id == id } ?: return
        val conflict = dictionaryDao.getByWord(trimmedWord)
        val sanitizedDefinition = definition?.trim()?.takeIf { it.isNotEmpty() }
        if (conflict != null && conflict.id != id) {
            dictionaryDao.upsert(
                conflict.copy(
                    definition = sanitizedDefinition ?: conflict.definition ?: existingById.definition
                )
            )
            dictionaryDao.deleteById(id)
        } else {
            dictionaryDao.upsert(
                existingById.copy(
                    word = trimmedWord,
                    definition = sanitizedDefinition
                )
            )
        }
    }

    override suspend fun deleteWord(id: Long) {
        dictionaryDao.deleteById(id)
    }

    override fun observeWordCount(): Flow<Int> =
        dictionaryDao.observeAll().map { it.size }
}
