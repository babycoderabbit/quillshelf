package com.quillshelf.reader.data.local.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "book_reader_settings",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class BookReaderSettingsEntity(
    @PrimaryKey
    @ColumnInfo(name = "book_id")
    val bookId: Long,

    @ColumnInfo(name = "color_mode")
    val colorMode: String,

    @ColumnInfo(name = "page_flip_style")
    val pageFlipStyle: String,

    @ColumnInfo(name = "volume_buttons_flip")
    val volumeButtonsFlip: Boolean,

    @ColumnInfo(name = "font_size_sp")
    val fontSizeSp: Float,

    @ColumnInfo(name = "font_family")
    val fontFamily: String,

    @ColumnInfo(name = "text_direction")
    val textDirection: String,

    @ColumnInfo(name = "page_margin_dp")
    val pageMarginDp: Int,

    @ColumnInfo(name = "progress_indicator_mode")
    val progressIndicatorMode: String
)
