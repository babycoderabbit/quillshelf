package com.quillshelf.reader.data.engine

import com.quillshelf.reader.domain.model.BookFormat
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentEngineRegistry @Inject constructor(
    engines: Set<@JvmSuppressWildcards DocumentEngine>
) {
    private val engineByFormat: Map<BookFormat, DocumentEngine> = buildMap {
        for (engine in engines) {
            for (format in engine.supportedFormats) {
                put(format, engine)
            }
        }
    }

    fun getEngine(format: BookFormat): DocumentEngine {
        return engineByFormat[format]
            ?: error("No DocumentEngine registered for format: $format")
    }
}
