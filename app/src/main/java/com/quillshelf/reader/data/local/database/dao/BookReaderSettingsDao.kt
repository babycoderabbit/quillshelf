package com.quillshelf.reader.data.local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.quillshelf.reader.data.local.database.entity.BookReaderSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookReaderSettingsDao {

    @Query("SELECT * FROM book_reader_settings WHERE book_id = :bookId LIMIT 1")
    fun observeSettings(bookId: Long): Flow<BookReaderSettingsEntity?>

    @Query("SELECT * FROM book_reader_settings WHERE book_id = :bookId LIMIT 1")
    suspend fun getSettingsOnce(bookId: Long): BookReaderSettingsEntity?

    @Upsert
    suspend fun upsertSettings(entity: BookReaderSettingsEntity)

    @Query(
        "UPDATE book_reader_settings SET page_flip_style = :pageFlipStyle, " +
            "volume_buttons_flip = :volumeButtonsFlip, " +
            "progress_indicator_mode = :progressIndicatorMode"
    )
    suspend fun applyFlippingDefaultsToAll(
        pageFlipStyle: String,
        volumeButtonsFlip: Boolean,
        progressIndicatorMode: String
    )
}
