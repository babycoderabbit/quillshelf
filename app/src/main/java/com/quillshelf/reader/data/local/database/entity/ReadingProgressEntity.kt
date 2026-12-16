package com.quillshelf.reader.data.local.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "reading_progress",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReadingProgressEntity(
    @PrimaryKey
    @ColumnInfo(name = "book_id")
    val bookId: Long,

    @ColumnInfo(name = "text_position")
    val textPosition: String,

    @ColumnInfo(name = "character_offset")
    val characterOffset: Long,

    @ColumnInfo(name = "percentage_complete")
    val percentageComplete: Float,

    @ColumnInfo(name = "last_read_timestamp")
    val lastReadTimestamp: Long
)
