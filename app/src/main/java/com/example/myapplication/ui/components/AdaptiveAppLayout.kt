package com.example.myapplication.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.core.model.MainTab

/** Use the actual app window, including split-screen, rather than the physical display size. */
@Composable
fun AdaptiveAppLayout(
    selectedTab: MainTab,
    unreadCount: Int,
    showNavigation: Boolean,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(
        modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        val useRail = maxWidth >= 600.dp
        Row(Modifier.fillMaxSize()) {
            if (showNavigation && useRail) {
                Column(
                    modifier = Modifier.width(88.dp).fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                        .testTag("navigation_rail"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MainTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = selectedTab == tab,
                            onClick = { onTabSelected(tab) },
                            icon = {
                              BadgedBox(badge = {
                                  if (tab == MainTab.INBOX && unreadCount > 0) {
                                      Badge { Text(if (unreadCount > 99) "99+" else unreadCount.toString()) }
                                  }
                              }) {
                                Icon(
                                    tab.icon(),
                                    contentDescription = if (tab == MainTab.INBOX && unreadCount > 0) {
                                        "${tab.label} 탭, 읽지 않은 항목 ${if (unreadCount > 99) "99개 이상" else "${unreadCount}개"}"
                                    } else "${tab.label} 탭",
                                )
                              }
                            },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MelodyBubbleColors.OnPrimary,
                                selectedTextColor = MelodyBubbleColors.Primary,
                                indicatorColor = MelodyBubbleColors.Primary,
                                unselectedIconColor = MelodyBubbleColors.TextMuted,
                                unselectedTextColor = MelodyBubbleColors.TextMuted,
                            ),
                        )
                    }
                }
            }
            // Keep one content call site so resizing does not recreate navigation or drafts.
            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = MelodyBubbleColors.Background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showNavigation && !useRail) {
                        MelodyBottomNavigationBar(
                            selectedTab, unreadCount, onTabSelected,
                            modifier = Modifier.testTag("bottom_navigation"),
                        )
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding), content = content)
            }
        }
    }
}

/** Keep forms readable on tablets while leaving the surrounding surface full size. */
@Composable
fun BoundedContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 840.dp,
    content: @Composable (Modifier) -> Unit,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        content(Modifier.widthIn(max = maxWidth).fillMaxSize())
    }
}
