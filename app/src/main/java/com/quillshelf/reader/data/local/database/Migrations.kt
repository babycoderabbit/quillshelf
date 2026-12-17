package com.quillshelf.reader.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.net.URI

object Migrations {

    fun normalizeFileUriToAbsolutePath(rawPath: String): String {
        if (!rawPath.startsWith("file:", ignoreCase = true)) {
            return rawPath
        }
        return runCatching {
            URI(rawPath).path?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: rawPath.removePrefix("file://").removePrefix("file:")
    }

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `books` ADD COLUMN `is_favorite` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `books` ADD COLUMN `to_read` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `books` ADD COLUMN `have_read` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `books` ADD COLUMN `series` TEXT")
            db.execSQL("ALTER TABLE `books` ADD COLUMN `title_override` TEXT")
            db.execSQL("ALTER TABLE `books` ADD COLUMN `content_hash` TEXT")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_books_content_hash` ON `books` (`content_hash`)")

            // Migrate any legacy file: URIs in books.file_path to plain absolute paths
            val updates = mutableListOf<Pair<Long, String>>()
            db.query("SELECT `id`, `file_path` FROM `books` WHERE `file_path` LIKE 'file:%'").use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow("id")
                val pathIdx = cursor.getColumnIndexOrThrow("file_path")
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val rawPath = cursor.getString(pathIdx)
                    val normalized = normalizeFileUriToAbsolutePath(rawPath)
                    if (normalized != rawPath) {
                        updates.add(id to normalized)
                    }
                }
            }

            for ((id, normalizedPath) in updates) {
                var collisionExists = false
                db.query(
                    "SELECT `id` FROM `books` WHERE `file_path` = ? AND `id` != ? LIMIT 1",
                    arrayOf(normalizedPath, id)
                ).use { checkCursor ->
                    collisionExists = checkCursor.moveToFirst()
                }
                if (collisionExists) {
                    db.execSQL("DELETE FROM `books` WHERE `id` = ?", arrayOf<Any>(id))
                } else {
                    db.execSQL(
                        "UPDATE `books` SET `file_path` = ? WHERE `id` = ?",
                        arrayOf<Any>(normalizedPath, id)
                    )
                }
            }

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `trash_records` (
                    `book_id` INTEGER NOT NULL,
                    `original_file_path` TEXT NOT NULL,
                    `trashed_timestamp` INTEGER NOT NULL,
                    PRIMARY KEY(`book_id`),
                    FOREIGN KEY(`book_id`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `collections` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_collections_name` ON `collections` (`name`)"
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `collection_books` (
                    `collection_id` INTEGER NOT NULL,
                    `book_id` INTEGER NOT NULL,
                    `added_at` INTEGER NOT NULL,
                    PRIMARY KEY(`collection_id`, `book_id`),
                    FOREIGN KEY(`collection_id`) REFERENCES `collections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`book_id`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_collection_books_collection_id` ON `collection_books` (`collection_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_collection_books_book_id` ON `collection_books` (`book_id`)"
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `book_reader_settings` (
                    `book_id` INTEGER NOT NULL,
                    `color_mode` TEXT NOT NULL,
                    `page_flip_style` TEXT NOT NULL,
                    `volume_buttons_flip` INTEGER NOT NULL,
                    `font_size_sp` REAL NOT NULL,
                    `font_family` TEXT NOT NULL,
                    `text_direction` TEXT NOT NULL,
                    `page_margin_dp` INTEGER NOT NULL,
                    `progress_indicator_mode` TEXT NOT NULL,
                    PRIMARY KEY(`book_id`),
                    FOREIGN KEY(`book_id`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `dictionary_entries` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `word` TEXT NOT NULL,
                    `definition` TEXT,
                    `created_at` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_dictionary_entries_word` ON `dictionary_entries` (`word`)"
            )
        }
    }
}
