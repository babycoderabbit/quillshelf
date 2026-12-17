package com.quillshelf.reader.data.repository

import com.quillshelf.reader.data.local.database.dao.BookReaderSettingsDao
import com.quillshelf.reader.data.mapper.toDomain
import com.quillshelf.reader.data.mapper.toEntity
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.domain.model.BookReaderSettings
import com.quillshelf.reader.domain.model.PageFlipStyle
import com.quillshelf.reader.domain.model.ReaderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookReaderSettingsRepositoryImpl @Inject constructor(
    private val dao: BookReaderSettingsDao,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore
) : BookReaderSettingsRepository {

    override fun observeSettings(bookId: Long): Flow<BookReaderSettings> =
        combine(dao.observeSettings(bookId), readerPreferencesDataStore.settings) { entity, global ->
            entity?.toDomain() ?: defaultBookSettings(bookId, global)
        }

    override suspend fun getSettingsOnce(bookId: Long): BookReaderSettings =
        dao.getSettingsOnce(bookId)?.toDomain()
            ?: defaultBookSettings(bookId, readerPreferencesDataStore.settings.first())

    override suspend fun saveSettings(settings: BookReaderSettings) {
        dao.upsertSettings(settings.toEntity())
    }

    private fun defaultBookSettings(bookId: Long, global: ReaderSettings): BookReaderSettings =
        BookReaderSettings(
            bookId = bookId,
            pageFlipStyle = if (global.defaultVerticalFlip) {
                PageFlipStyle.VERTICAL
            } else {
                PageFlipStyle.HORIZONTAL
            },
            volumeButtonsFlip = global.defaultVolumeButtonsFlip,
            fontSizeSp = global.fontSizeSp,
            fontFamily = global.fontFamily,
            progressIndicatorMode = global.defaultProgressIndicatorMode
        )
}
