package com.quillshelf.reader.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors

enum class TopLevelTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    LIBRARY("library", "Library", Icons.Rounded.AutoStories),
    STATS("stats", "Stats", Icons.Rounded.BarChart),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

/**
 * Full-width edge-to-edge docked bottom navigation bar in the Warm Bronze & Honey style.
 * - Clean hairline top divider (`glassColors.divider`)
 * - Minimal icon + small label, NO pill highlight boxes
 * - Active tab in `glassColors.primaryAccent`, inactive tabs in muted `glassColors.textSecondary`
 * - Keeps the `FloatingGlassTabBar` symbol and signature backward-compatible
 */
@Composable
fun FloatingGlassTabBar(
    currentRoute: String?,
    onTabSelected: (TopLevelTab) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(glassColors.glassTint)
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = glassColors.divider
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(min = 58.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopLevelTab.entries.forEach { tab ->
                val selected = when (tab) {
                    TopLevelTab.LIBRARY -> currentRoute == tab.route ||
                        currentRoute?.startsWith("drawer/") == true
                    TopLevelTab.SETTINGS -> currentRoute == tab.route ||
                        currentRoute?.startsWith("${tab.route}?") == true
                    else -> currentRoute == tab.route
                }
                val tint = if (selected) glassColors.primaryAccent else glassColors.textSecondary

                val tabIcon = if (selected) {
                    tab.icon
                } else {
                    when (tab) {
                        TopLevelTab.LIBRARY -> Icons.Outlined.AutoStories
                        TopLevelTab.STATS -> Icons.Outlined.BarChart
                        TopLevelTab.SETTINGS -> Icons.Outlined.Settings
                    }
                }

                val tabLabel = when (tab) {
                    TopLevelTab.LIBRARY -> appStrings.tabLibrary
                    TopLevelTab.STATS -> appStrings.tabStats
                    TopLevelTab.SETTINGS -> appStrings.tabSettings
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            role = Role.Tab
                            semanticsSelected = selected
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onTabSelected(tab) }
                        )
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = tabIcon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = tabLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        role = Role.Button
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSearchClick
                    )
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = appStrings.searchLibrary,
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal,
                    color = glassColors.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
