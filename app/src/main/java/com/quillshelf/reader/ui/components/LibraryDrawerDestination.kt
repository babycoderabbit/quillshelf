package com.quillshelf.reader.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Top-level destinations in the left-side Liquid Glass navigation drawer,
 * ordered per specification.
 */
enum class LibraryDrawerDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    READING_NOW("drawer/reading_now", "Reading Now", Icons.Rounded.AutoStories),
    BOOKS_AND_DOCUMENTS("drawer/books_and_documents", "Books & Documents", Icons.Rounded.MenuBook),
    FAVORITES("drawer/favorites", "Favorites", Icons.Rounded.Favorite),
    TO_READ("drawer/to_read", "To Read", Icons.Rounded.BookmarkBorder),
    HAVE_READ("drawer/have_read", "Have Read", Icons.Rounded.CheckCircleOutline),
    COLLECTIONS("drawer/collections", "Collections", Icons.Rounded.CollectionsBookmark),
    FORMATS("drawer/formats", "Formats", Icons.Rounded.Category),
    FOLDERS("drawer/folders", "Folders", Icons.Rounded.Folder),
    DOWNLOADS("drawer/downloads", "Downloads", Icons.Rounded.Download),
    TRASH("drawer/trash", "Trash", Icons.Rounded.DeleteOutline)
}
