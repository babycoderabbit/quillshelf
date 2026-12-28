package com.quillshelf.reader.ui.components

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quillshelf.reader.domain.model.BookFormat
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.ui.library.BookWithProgress
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

/**
 * Circular Liquid Glass button that toggles between Grid and List layout modes.
 */
@Composable
fun LayoutModeToggleButton(
    layoutMode: LibraryLayoutMode,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val isGrid = layoutMode == LibraryLayoutMode.GRID
    LiquidGlassCircleButton(
        icon = if (isGrid) Icons.Rounded.ViewList else Icons.Rounded.GridView,
        contentDescription = if (isGrid) "Switch to List view" else "Switch to Grid view",
        onClick = onToggle,
        size = 44.dp,
        tint = glassColors.primaryAccent,
        modifier = modifier
    )
}

/**
 * Shared, reusable book collection view supporting responsive Grid and List layouts,
 * cover/title/format-size/progress rendering, and an expandable long-press action row
 * slot (consumed by Phase 3 and all Phase 2b library screens).
 */
@Composable
fun BookCollectionView(
    books: List<BookWithProgress>,
    layoutMode: LibraryLayoutMode,
    onBookClick: (BookWithProgress) -> Unit,
    modifier: Modifier = Modifier,
    onBookLongPress: (BookWithProgress) -> Unit = {},
    expandedActionBookId: Long? = null,
    selectedBookIds: Set<Long> = emptySet(),
    actionRowContent: (@Composable (BookWithProgress) -> Unit)? = null,
    headerContent: (@Composable () -> Unit)? = null,
    emptyContent: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues? = null
) {
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val resolvedPadding = contentPadding ?: PaddingValues(
        start = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
        end = if (widthSizeClass == WindowWidthSizeClass.Compact) 16.dp else 28.dp,
        top = 16.dp + statusBarTop,
        bottom = 112.dp + navBarBottom
    )

    when (layoutMode) {
        LibraryLayoutMode.GRID -> {
            val columnCount = when (widthSizeClass) {
                WindowWidthSizeClass.Compact -> 3
                WindowWidthSizeClass.Medium -> 4
                else -> 5
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(columnCount),
                contentPadding = resolvedPadding,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = modifier.fillMaxSize()
            ) {
                if (headerContent != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        headerContent()
                    }
                }
                if (books.isEmpty()) {
                    if (emptyContent != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            emptyContent()
                        }
                    }
                } else {
                    items(
                        items = books,
                        key = { it.book.id }
                    ) { item ->
                        BookCoverCard(
                            item = item,
                            onClick = { onBookClick(item) },
                            onLongPress = { onBookLongPress(item) },
                            isSelected = item.book.id in selectedBookIds,
                            isActionRowExpanded = expandedActionBookId == item.book.id,
                            actionRowContent = actionRowContent
                        )
                    }
                }
            }
        }

        LibraryLayoutMode.LIST -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    contentPadding = resolvedPadding,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                ) {
                    if (headerContent != null) {
                        item {
                            headerContent()
                        }
                    }
                    if (books.isEmpty()) {
                        if (emptyContent != null) {
                            item {
                                emptyContent()
                            }
                        }
                    } else {
                        items(
                            items = books,
                            key = { it.book.id }
                        ) { item ->
                            BookListRow(
                                item = item,
                                onClick = { onBookClick(item) },
                                onLongPress = { onBookLongPress(item) },
                                isSelected = item.book.id in selectedBookIds,
                                isActionRowExpanded = expandedActionBookId == item.book.id,
                                actionRowContent = actionRowContent
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookCoverCard(
    item: BookWithProgress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: () -> Unit = {},
    isSelected: Boolean = false,
    isActionRowExpanded: Boolean = false,
    actionRowContent: (@Composable (BookWithProgress) -> Unit)? = null
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val book = item.book
    val formattedSize = Formatter.formatShortFileSize(context, book.fileSizeBytes)
    val cardShape = RoundedCornerShape(14.dp)

    LiquidGlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, glassColors.primaryAccent, cardShape)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            ),
        shape = cardShape,
        contentPadding = PaddingValues(8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val coverBitmap = rememberBookCoverBitmap(book)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        coverGradientForFormat(
                            format = book.format,
                            primary = glassColors.primaryAccent,
                            secondary = glassColors.secondaryTint,
                            isDark = glassColors.isDark
                        )
                    )
            ) {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap,
                        contentDescription = book.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                val topLeftPill = when {
                    book.lastError != null -> null
                    book.haveRead || item.progressPercent >= 100 -> "READ" to glassColors.primaryAccent.copy(alpha = 0.92f)
                    item.progressPercent <= 0 -> "NEW" to Color.Black.copy(alpha = 0.72f)
                    else -> null
                }
                if (topLeftPill != null) {
                    val (pillText, pillBackground) = topLeftPill
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBackground)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = pillText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = glassColors.primaryAccent,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (glassColors.isDark) glassColors.background.copy(alpha = 0.92f)
                                    else Color.White.copy(alpha = 0.92f)
                                )
                        )
                    }
                    if (book.lastError != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.92f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Error",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onError,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = book.format.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (coverBitmap == null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = book.displayTitle,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                lineBreak = LineBreak.Heading
                            ),
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            softWrap = true,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        book.author?.let { author ->
                            Text(
                                text = author,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = book.displayTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (book.lastError != null) {
                        Text(
                            text = book.lastError,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = book.author?.takeIf { it.isNotBlank() } ?: formattedSize,
                            style = MaterialTheme.typography.labelSmall,
                            color = glassColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onLongPress,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Book actions for ${book.displayTitle}",
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (book.lastError == null && item.progressPercent in 1..99 && !book.haveRead) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { item.progressFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = glassColors.secondaryTint,
                        trackColor = glassColors.textSecondary.copy(alpha = 0.16f),
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "${item.progressPercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.secondaryTint,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookListRow(
    item: BookWithProgress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: () -> Unit = {},
    isSelected: Boolean = false,
    isActionRowExpanded: Boolean = false,
    actionRowContent: (@Composable (BookWithProgress) -> Unit)? = null
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val book = item.book
    val formattedSize = Formatter.formatShortFileSize(context, book.fileSizeBytes)
    val rowShape = RoundedCornerShape(20.dp)

    LiquidGlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, glassColors.primaryAccent, rowShape)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            ),
        shape = rowShape,
        tintAlpha = 0.66f,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val listCoverBitmap = rememberBookCoverBitmap(book)
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .aspectRatio(0.70f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            coverGradientForFormat(
                                format = book.format,
                                primary = glassColors.primaryAccent,
                                secondary = glassColors.secondaryTint,
                                isDark = glassColors.isDark
                            )
                        )
                ) {
                    if (listCoverBitmap != null) {
                        Image(
                            bitmap = listCoverBitmap,
                            contentDescription = book.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = book.format.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(5.dp)
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = glassColors.primaryAccent,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(3.dp)
                                .size(18.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (glassColors.isDark) glassColors.background.copy(alpha = 0.92f)
                                    else Color.White.copy(alpha = 0.92f)
                                )
                        )
                    }
                    if (book.lastError != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.error)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = book.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val subtitleParts = listOfNotNull(
                        book.author?.takeIf { it.isNotBlank() },
                        book.series?.takeIf { it.isNotBlank() }
                    )
                    if (subtitleParts.isNotEmpty()) {
                        Text(
                            text = subtitleParts.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = glassColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (book.lastError != null) {
                        Text(
                            text = book.lastError,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (item.progressPercent in 1..99 && !book.haveRead) {
                        LinearProgressIndicator(
                            progress = { item.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = glassColors.secondaryTint,
                            trackColor = glassColors.textSecondary.copy(alpha = 0.22f),
                            strokeCap = StrokeCap.Round
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${book.format.name} · $formattedSize",
                            style = MaterialTheme.typography.labelSmall,
                            color = glassColors.textSecondary
                        )
                        Text(
                            text = "${item.progressPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (item.progressPercent >= 100) glassColors.secondaryTint else glassColors.primaryAccent
                        )
                    }
                }

                IconButton(
                    onClick = onLongPress,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Book actions for ${book.displayTitle}",
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = isActionRowExpanded && actionRowContent != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(
                        color = glassColors.textSecondary.copy(alpha = 0.14f)
                    )
                    actionRowContent?.invoke(item)
                }
            }
        }
    }
}

private fun coverGradientForFormat(
    format: BookFormat,
    primary: Color,
    secondary: Color,
    isDark: Boolean
): Brush {
    val (start, end) = when (format) {
        BookFormat.PDF -> (if (isDark) Color(0xFF2B4C7E) else primary) to Color(0xFF1F3659)
        BookFormat.EPUB -> (if (isDark) Color(0xFF3E6B56) else secondary) to Color(0xFF335746)
        BookFormat.MOBI -> Color(0xFF5D6A8A) to Color(0xFF2E384D)
        BookFormat.MD -> Color(0xFF4F6D7A) to Color(0xFF293B45)
        BookFormat.TXT -> Color(0xFF6B7280) to Color(0xFF374151)
        BookFormat.DOCX -> Color(0xFF3B669C) to Color(0xFF223C5E)
    }
    return Brush.linearGradient(listOf(start, end))
}
