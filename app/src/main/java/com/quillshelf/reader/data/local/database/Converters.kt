package com.quillshelf.reader.data.local.database

import androidx.room.TypeConverter
import com.quillshelf.reader.domain.model.AnnotationColor
import com.quillshelf.reader.domain.model.BookFormat

class Converters {

    @TypeConverter
    fun fromBookFormat(format: BookFormat): String = format.name

    @TypeConverter
    fun toBookFormat(value: String): BookFormat = BookFormat.valueOf(value)

    @TypeConverter
    fun fromAnnotationColor(color: AnnotationColor): String = color.name

    @TypeConverter
    fun toAnnotationColor(value: String): AnnotationColor = AnnotationColor.valueOf(value)
}
