package com.quillshelf.reader.data.local.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.quillshelf.reader.domain.model.BookFormat

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["file_path"], unique = true),
        Index(value = ["content_hash"])
    ]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "author")
    val author: String? = null,

    @ColumnInfo(name = "file_path")
    val filePath: String,

    @ColumnInfo(name = "format")
    val format: BookFormat,

    @ColumnInfo(name = "cover_image_path")
    val coverImagePath: String? = null,

    @ColumnInfo(name = "date_added")
    val dateAdded: Long,

    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long = 0L,

    @ColumnInfo(name = "last_modified")
    val lastModified: Long = 0L,

    @ColumnInfo(name = "last_error")
    val lastError: String? = null,

    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,

    @ColumnInfo(name = "to_read")
    val toRead: Boolean = false,

    @ColumnInfo(name = "have_read")
    val haveRead: Boolean = false,

    @ColumnInfo(name = "series")
    val series: String? = null,

    @ColumnInfo(name = "title_override")
    val titleOverride: String? = null,

    @ColumnInfo(name = "content_hash")
    val contentHash: String? = null
)
