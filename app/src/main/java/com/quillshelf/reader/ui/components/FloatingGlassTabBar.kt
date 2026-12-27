package com.quillshelf.reader.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.quillshelf.reader.ui.theme.LocalWindowWidthSizeClass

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
 * Apple iOS 26/27 split floating Liquid Glass tab bar:
 * - Main capsule with inner frosted selection pill around the active tab
 * - Detached circular Liquid Glass Search orb on the right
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
    val widthSizeClass = LocalWindowWidthSizeClass.current
    val isTablet = widthSizeClass != WindowWidthSizeClass.Compact

    val activePillBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.07f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        glassColors.background.copy(alpha = 0.86f),
                        glassColors.background
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = if (isTablet) 32.dp else 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (isTablet) Modifier.widthIn(max = 480.dp).fillMaxWidth()
                    else Modifier.fillMaxWidth()
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassPanel(
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                tintAlpha = if (glassColors.isDark) 0.84f else 0.86f,
                blurRadius = 24.dp,
                shadowElevation = 10.dp,
                useFrostedGlass = true,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                        val tint = if (selected) glassColors.primaryAccent else glassColors.textPrimary.copy(alpha = 0.75f)

                        val tabLabel = when (tab) {
                            TopLevelTab.LIBRARY -> appStrings.tabLibrary
                            TopLevelTab.STATS -> appStrings.tabStats
                            TopLevelTab.SETTINGS -> appStrings.tabSettings
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (selected) activePillBg else Color.Transparent)
                                .semantics {
                                    role = Role.Tab
                                    semanticsSelected = selected
                                }
                                .clickable { onTabSelected(tab) }
                                .padding(vertical = 7.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            LiquidGlassCircleButton(
                icon = Icons.Rounded.Search,
                contentDescription = appStrings.searchLibrary,
                onClick = onSearchClick,
                size = 56.dp,
                tint = glassColors.textPrimary,
                tintAlpha = if (glassColors.isDark) 0.84f else 0.90f,
                useFrostedGlass = true
            )
        }
    }
}
