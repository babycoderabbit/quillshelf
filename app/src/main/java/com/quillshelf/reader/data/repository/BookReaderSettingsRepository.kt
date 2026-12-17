package com.quillshelf.reader.data.repository

import com.quillshelf.reader.domain.model.BookReaderSettings
import kotlinx.coroutines.flow.Flow

interface BookReaderSettingsRepository {
    fun observeSettings(bookId: Long): Flow<BookReaderSettings>
    suspend fun getSettingsOnce(bookId: Long): BookReaderSettings
    suspend fun saveSettings(settings: BookReaderSettings)
}
