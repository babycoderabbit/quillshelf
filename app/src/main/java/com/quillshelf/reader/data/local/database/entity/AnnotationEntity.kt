package com.quillshelf.reader.data.local.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.quillshelf.reader.domain.model.AnnotationColor

@Entity(
    tableName = "annotations",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapter_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["book_id"]),
        Index(value = ["chapter_id"])
    ]
)
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "book_id")
    val bookId: Long,

    @ColumnInfo(name = "chapter_id")
    val chapterId: Long? = null,

    @ColumnInfo(name = "highlighted_text")
    val highlightedText: String,

    @ColumnInfo(name = "note")
    val note: String? = null,

    @ColumnInfo(name = "position")
    val position: String,

    @ColumnInfo(name = "color")
    val color: AnnotationColor,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long
)
