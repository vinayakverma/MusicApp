package com.example.music001

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp


@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun AppBottomNavigationBar(
    currentScreenRoute: String,
    onItemSelected: (String) -> Unit,
    navItems: List<Screen>, // This 'Screen' type must match the one used in MusicApp.kt
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    with(sharedTransitionScope) {
        val selectedIndex = navItems.indexOfFirst { it.route == currentScreenRoute }.takeIf { it != -1 } ?: 0

        val itemMeasures = remember { mutableStateListOf<Pair<Dp, Dp>>() }
        val density = LocalDensity.current

        LaunchedEffect(navItems.size) {
            if (itemMeasures.size != navItems.size) {
                itemMeasures.clear()
                repeat(navItems.size) { itemMeasures.add(Pair(0.dp, 0.dp)) }
            }
        }

        val targetIndicatorVisualWidth = 64.dp
        val indicatorHeight = 32.dp

        val animatedIndicatorWidth by animateDpAsState(
            targetValue = if (selectedIndex < itemMeasures.size && (itemMeasures.getOrNull(selectedIndex)?.second
                    ?: 0.dp) > 0.dp
            ) targetIndicatorVisualWidth else 0.dp,
            label = "indicatorWidth"
        )

        val animatedIndicatorOffsetX by animateDpAsState(
            targetValue = if (selectedIndex < itemMeasures.size && (itemMeasures.getOrNull(selectedIndex)?.second
                    ?: 0.dp) > 0.dp
            ) {
                val itemX = itemMeasures[selectedIndex].first
                val itemWidth = itemMeasures[selectedIndex].second
                itemX + (itemWidth / 2) - (targetIndicatorVisualWidth / 2)
            } else {
                (-100).dp // Keep off-screen if not applicable
            },
            label = "indicatorOffsetX"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp) // Overall height of the navigation bar area
        ) {
            if (animatedIndicatorWidth > 0.dp) {
                Box(
                    modifier = Modifier
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = "bottom_nav_indicator"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                        .offset(x = animatedIndicatorOffsetX)
                        .width(animatedIndicatorWidth)
                        .height(indicatorHeight)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(MaterialTheme.colorScheme.primary)
                        .align(Alignment.CenterStart)
                )
            }

            NavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = 0.dp
            ) {
                navItems.forEachIndexed { index, screen ->
                    val isSelected = index == selectedIndex
                    NavigationBarItem(
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { coordinates ->
                                with(density) {
                                    if (index < itemMeasures.size) { // Bounds check
                                        itemMeasures[index] = Pair(
                                            coordinates.positionInParent().x.toDp(),
                                            coordinates.size.width.toDp()
                                        )
                                    }
                                }
                            },
                        selected = isSelected,
                        onClick = { onItemSelected(screen.route) },
                        icon = {
                            Box(modifier = Modifier) { // Wrap content in an offset Box
                                val iconModifier = Modifier.sharedElement(
                                    sharedContentState = rememberSharedContentState(key = "bottom_nav_icon_${screen.route}"),
                                    animatedVisibilityScope = animatedVisibilityScope
                                )
                                if (isSelected) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = screen.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = iconModifier
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = screen.icon,
                                        contentDescription = screen.label,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = iconModifier
                                    )
                                }
                            }
                        },
                        alwaysShowLabel = false,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimary,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = Color.Transparent
                        )
                    )
                }
            }
        }
    }
}