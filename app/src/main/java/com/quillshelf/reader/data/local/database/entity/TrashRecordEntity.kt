package com.quillshelf.reader.data.local.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "trash_records",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TrashRecordEntity(
    @PrimaryKey
    @ColumnInfo(name = "book_id")
    val bookId: Long,

    @ColumnInfo(name = "original_file_path")
    val originalFilePath: String,

    @ColumnInfo(name = "trashed_timestamp")
    val trashedTimestamp: Long
)
