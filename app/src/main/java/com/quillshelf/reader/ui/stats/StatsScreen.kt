package com.quillshelf.reader.ui.stats

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quillshelf.reader.ui.components.LiquidGlassBackdrop
import com.quillshelf.reader.ui.components.LiquidGlassPanel
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalExtraBottomBarPadding
import com.quillshelf.reader.ui.theme.LocalGlassColors
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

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
                bottom = 112.dp + navBarBottom + LocalExtraBottomBarPadding.current
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = appStrings.statsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = glassColors.textPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Daily goal & weekly momentum",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary
                    )
                }
            }

            item {
                val hours = uiState.readingStats.weeklyReadingMinutes / 60
                val mins = uiState.readingStats.weeklyReadingMinutes % 60
                val weekTimeLabel = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
                val dayHours = uiState.readingStats.dailyReadingMinutes / 60
                val dayMins = uiState.readingStats.dailyReadingMinutes % 60
                val dailyTimeLabel = if (dayHours > 0) "${dayHours}h ${dayMins}m" else "${dayMins}m"
                val goalProgress = (uiState.readingStats.dailyReadingMinutes / 30f).coerceIn(0f, 1f)

                LiquidGlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val density = LocalDensity.current
                        Box(
                            modifier = Modifier.size(96.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(92.dp)) {
                                val strokePx = 7.dp.toPx()
                                drawArc(
                                    color = glassColors.textSecondary.copy(alpha = 0.16f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = glassColors.secondaryTint,
                                    startAngle = -90f,
                                    sweepAngle = 360f * goalProgress,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                            CompositionLocalProvider(
                                LocalDensity provides Density(
                                    density = density.density,
                                    fontScale = density.fontScale.coerceAtMost(1.25f)
                                )
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = dailyTimeLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = glassColors.textPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "of 30m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glassColors.textSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = appStrings.dailyGoalTitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = glassColors.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (uiState.readingStats.streakDays == 1) {
                                            "1 day"
                                        } else {
                                            "${uiState.readingStats.streakDays} days"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = glassColors.primaryAccent
                                    )
                                    Text(
                                        text = appStrings.dayStreak,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glassColors.textSecondary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = weekTimeLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = glassColors.secondaryTint
                                    )
                                    Text(
                                        text = appStrings.timeThisWeek,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glassColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                val history = uiState.readingStats.dailyHistory
                val todayMinutes = uiState.readingStats.dailyReadingMinutes.coerceAtLeast(0)
                val locale = remember { Locale.getDefault() }
                val shortFmt = remember(locale) { DateTimeFormatter.ofPattern("EEEEE", locale) }
                val medFmt = remember(locale) { DateTimeFormatter.ofPattern("EEE", locale) }
                val fallbackMeta = remember(locale, todayMinutes) {
                    val today = LocalDate.now()
                    (6 downTo 0).map { daysAgo ->
                        val date = today.minusDays(daysAgo.toLong())
                        val narrow = date.format(shortFmt)
                        val med = date.format(medFmt)
                        Triple(
                            narrow.ifEmpty { med.take(1) },
                            if (daysAgo == 0) "Today" else med,
                            if (daysAgo == 0) todayMinutes else 0
                        )
                    }
                }
                val dayLabels = if (history.size == 7) {
                    history.map { it.dayLabel }
                } else {
                    fallbackMeta.map { it.first }
                }
                val dayFullNames = if (history.size == 7) {
                    history.map { point ->
                        if (point.isToday) {
                            "Today"
                        } else {
                            LocalDate.ofEpochDay(point.epochDay).format(medFmt)
                        }
                    }
                } else {
                    fallbackMeta.map { it.second }
                }
                val dayMinutes = if (history.size == 7) {
                    history.map { it.minutes.coerceAtLeast(0) }
                } else {
                    fallbackMeta.map { it.third }
                }
                val avgMinutes = (dayMinutes.sum() / 7).coerceAtLeast(0)
                val maxDayMinutes = dayMinutes.maxOrNull()?.coerceAtLeast(45) ?: 45
                val barFractions = dayMinutes.map { mins ->
                    if (mins <= 0) 0.06f else (mins.toFloat() / maxDayMinutes.toFloat()).coerceIn(0.14f, 1f)
                }
                var selectedDayIndex by rememberSaveable { mutableIntStateOf(6) }
                val safeSelectedIndex = selectedDayIndex.coerceIn(0, (dayMinutes.size - 1).coerceAtLeast(0))
                val selectedMinutes = dayMinutes[safeSelectedIndex]
                val selectedTimeText = if (selectedMinutes >= 60) {
                    "${selectedMinutes / 60}h ${selectedMinutes % 60}m"
                } else {
                    "${selectedMinutes}m"
                }
                LiquidGlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = appStrings.lastSevenDays,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = glassColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${dayFullNames[safeSelectedIndex]} · $selectedTimeText (Avg ${avgMinutes}m)",
                                style = MaterialTheme.typography.labelSmall,
                                color = glassColors.primaryAccent,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            dayLabels.forEachIndexed { idx, label ->
                                val isSelected = idx == safeSelectedIndex
                                val isToday = idx == dayLabels.lastIndex
                                val minutes = dayMinutes.getOrElse(idx) { 0 }
                                val fullDayName = if (history.size == 7) {
                                    val point = history[idx]
                                    if (point.isToday) {
                                        "Today"
                                    } else {
                                        LocalDate.ofEpochDay(point.epochDay)
                                            .dayOfWeek
                                            .getDisplayName(TextStyle.FULL, locale)
                                    }
                                } else {
                                    if (isToday) {
                                        "Today"
                                    } else {
                                        LocalDate.now()
                                            .minusDays((6 - idx).toLong())
                                            .dayOfWeek
                                            .getDisplayName(TextStyle.FULL, locale)
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedDayIndex = idx }
                                        .semantics {
                                            role = Role.Tab
                                            selected = isSelected
                                            contentDescription = "$fullDayName: $minutes minutes read"
                                        }
                                        .padding(vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(60.dp),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.65f)
                                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                .height((60f * barFractions[idx]).dp)
                                                .background(
                                                    when {
                                                        isSelected && isToday -> glassColors.secondaryTint
                                                        isSelected -> glassColors.primaryAccent
                                                        isToday -> glassColors.secondaryTint.copy(alpha = 0.55f)
                                                        else -> glassColors.primaryAccent.copy(alpha = 0.35f)
                                                    }
                                                )
                                        )
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) glassColors.textPrimary else glassColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatMetricTile(
                        value = "${uiState.booksStarted}/${uiState.totalBooks}",
                        label = appStrings.booksStarted,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricTile(
                        value = "${uiState.booksCompleted}",
                        label = appStrings.booksCompleted,
                        modifier = Modifier.weight(1f)
                    )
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
                                text = appStrings.libraryFormats,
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
                        text = appStrings.recentlyRead,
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.book.displayTitle,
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
                                    color = if (item.progressPercent >= 100) glassColors.secondaryTint else glassColors.primaryAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            LinearProgressIndicator(
                                progress = { item.progressFraction },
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
