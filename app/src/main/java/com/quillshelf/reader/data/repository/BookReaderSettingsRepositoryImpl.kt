package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.BookReaderSettingsDao
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.data.mapper.toEntity
import com.quillshelf.reader.domain.model.BookReaderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookReaderSettingsRepositoryImpl @Inject constructor(
    private val dao: BookReaderSettingsDao
) : BookReaderSettingsRepository {

    override fun observeSettings(bookId: Long): Flow<BookReaderSettings> =
        dao.observeSettings(bookId).map { entity ->
            entity?.toDomain() ?: BookReaderSettings(bookId = bookId)
        }

    override suspend fun getSettingsOnce(bookId: Long): BookReaderSettings =
        dao.getSettingsOnce(bookId)?.toDomain() ?: BookReaderSettings(bookId = bookId)

    override suspend fun saveSettings(settings: BookReaderSettings) {
        dao.upsertSettings(settings.toEntity())
    }
}
