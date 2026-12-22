package com.quillshelf.reader.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

@Composable
fun StatsScreen(
    onOpenBook: (Long) -> Unit,
    viewModel: StatsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isTablet = widthSizeClass != WindowWidthSizeClass.Compact
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LiquidGlassBackdrop {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (isTablet) 28.dp else 16.dp,
                end = if (isTablet) 28.dp else 16.dp,
                top = 16.dp + statusBarTop,
                bottom = 112.dp + navBarBottom
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = appStrings.statsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary
                )
            }

            item {
                val hours = uiState.readingStats.weeklyReadingMinutes / 60
                val mins = uiState.readingStats.weeklyReadingMinutes % 60
                val weekTimeLabel = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
                val dayHours = uiState.readingStats.dailyReadingMinutes / 60
                val dayMins = uiState.readingStats.dailyReadingMinutes % 60
                val dailyTimeLabel = if (dayHours > 0) "${dayHours}h ${dayMins}m" else "${dayMins}m"

                if (isTablet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StatMetricTile(
                            value = "${uiState.readingStats.streakDays}",
                            label = appStrings.dayStreak,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricTile(
                            value = dailyTimeLabel,
                            label = "Today",
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricTile(
                            value = weekTimeLabel,
                            label = appStrings.timeThisWeek,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricTile(
                            value = "${uiState.booksStarted}/${uiState.totalBooks}",
                            label = "Books Started",
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricTile(
                            value = "${uiState.booksCompleted}",
                            label = appStrings.booksCompleted,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatMetricTile(
                                value = "${uiState.readingStats.streakDays}",
                                label = appStrings.dayStreak,
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricTile(
                                value = dailyTimeLabel,
                                label = "Today",
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricTile(
                                value = weekTimeLabel,
                                label = "This Week",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatMetricTile(
                                value = "${uiState.booksStarted}/${uiState.totalBooks}",
                                label = "Books Started",
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricTile(
                                value = "${uiState.booksCompleted}",
                                label = "Completed",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (uiState.formatCounts.isNotEmpty()) {
                item {
                    LiquidGlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Library Formats",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = glassColors.textPrimary
                            )
                            uiState.formatCounts.entries.sortedByDescending { it.value }.forEach { (format, count) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = format.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glassColors.textPrimary
                                    )
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.primaryAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.recentlyRead.isNotEmpty()) {
                item {
                    Text(
                        text = "Recently Read",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary
                    )
                }

                items(
                    items = uiState.recentlyRead,
                    key = { it.book.id }
                ) { item ->
                    val rowShape = RoundedCornerShape(20.dp)
                    LiquidGlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .clickable { onOpenBook(item.book.id) },
                        shape = rowShape,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.book.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = glassColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${item.progressPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (item.progressPercent >= 100) glassColors.secondaryTint else glassColors.primaryAccent
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (item.progress?.percentageComplete ?: 0f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = glassColors.primaryAccent,
                                trackColor = glassColors.primaryAccent.copy(alpha = 0.14f)
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun StatMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    LiquidGlassPanel(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = glassColors.primaryAccent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = glassColors.textSecondary
            )
        }
    }
}
