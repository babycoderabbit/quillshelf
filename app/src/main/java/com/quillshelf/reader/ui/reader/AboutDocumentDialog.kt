package com.quillshelf.reader.ui.reader

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.domain.model.Book
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.theme.LocalGlassColors

@Composable
fun AboutDocumentDialog(
    book: Book?,
    fallbackTitle: String,
    chapterCount: Int,
    currentPage: Int,
    totalPages: Int,
    progressPercent: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current

    BackHandler(enabled = true) {
        onDismiss()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassPanel(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            tintAlpha = 0.75f,
            blurRadius = 26.dp,
            shadowElevation = 20.dp,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "About This Document",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )

                AboutRow("Title", book?.displayTitle ?: fallbackTitle)
                book?.author?.takeIf { it.isNotBlank() }?.let { AboutRow("Author", it) }
                book?.series?.takeIf { it.isNotBlank() }?.let { AboutRow("Series", it) }
                book?.format?.let { AboutRow("Format", it.name) }
                book?.fileSizeBytes?.let { bytes ->
                    AboutRow("Size", Formatter.formatShortFileSize(context, bytes))
                }
                AboutRow("Chapters", chapterCount.toString())
                AboutRow("Progress", "Page ${currentPage + 1} / $totalPages ($progressPercent%)")
                book?.filePath?.let { AboutRow("Path", it) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glassColors.primaryAccent
                        )
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    val glassColors = LocalGlassColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glassColors.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = glassColors.textPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(
            color = glassColors.textSecondary.copy(alpha = 0.12f),
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
