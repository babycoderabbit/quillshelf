package com.quillshelf.reader.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.quillshelf.reader.ui.theme.LocalAppStrings
import com.quillshelf.reader.ui.theme.LocalGlassColors

/**
 * Left-side Liquid Glass navigation drawer sliding in over a dimmed, blurred
 * version of the current screen (matching TocOverlay's glass treatment).
 */
@Composable
fun LibraryNavigationDrawer(
    visible: Boolean,
    selectedDestination: LibraryDrawerDestination?,
    onSelectDestination: (LibraryDrawerDestination) -> Unit,
    onDismiss: () -> Unit,
    counts: Map<LibraryDrawerDestination, Int> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val appStrings = LocalAppStrings.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val slideSign = if (isRtl) 1 else -1
    val nestedGroupBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color.Black.copy(alpha = 0.04f)
    }

    BackHandler(enabled = visible) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInHorizontally(initialOffsetX = { slideSign * it }),
                exit = slideOutHorizontally(targetOffsetX = { slideSign * it })
            ) {
                LiquidGlassPanel(
                    modifier = Modifier
                        .widthIn(min = 280.dp, max = 320.dp)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(topEnd = 34.dp, bottomEnd = 34.dp),
                    tintAlpha = 0.74f,
                    blurRadius = 26.dp,
                    shadowElevation = 20.dp,
                    useFrostedGlass = true,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 14.dp, start = 4.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = appStrings.libraryTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = glassColors.textPrimary
                            )
                            LiquidGlassCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close navigation drawer",
                                onClick = onDismiss,
                                size = 44.dp,
                                tint = glassColors.textPrimary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 16.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(nestedGroupBg)
                        ) {
                            val entries = LibraryDrawerDestination.entries
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                itemsIndexed(
                                    items = entries,
                                    key = { _, item -> item.route }
                                ) { index, destination ->
                                    val isSelected = destination == selectedDestination
                                    val count = counts[destination]

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (isSelected) {
                                                    glassColors.primaryAccent.copy(alpha = 0.14f)
                                                } else {
                                                    Color.Transparent
                                                }
                                            )
                                            .clickable { onSelectDestination(destination) }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = destination.icon,
                                            contentDescription = null,
                                            tint = if (isSelected) {
                                                glassColors.primaryAccent
                                            } else {
                                                glassColors.textSecondary
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.size(12.dp))
                                        Text(
                                            text = appStrings.drawerLabel(destination),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isSelected) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = if (isSelected) {
                                                glassColors.primaryAccent
                                            } else {
                                                glassColors.textPrimary
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (count != null) {
                                            Text(
                                                text = count.toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSelected) {
                                                    glassColors.primaryAccent
                                                } else {
                                                    glassColors.textSecondary
                                                }
                                            )
                                        }
                                    }

                                    if (index < entries.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            color = glassColors.textSecondary.copy(alpha = 0.12f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
