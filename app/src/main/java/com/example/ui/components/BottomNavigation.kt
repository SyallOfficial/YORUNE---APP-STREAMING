package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppTab
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaSecondaryBg
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass

private fun tabIcons(tab: AppTab): Pair<ImageVector, ImageVector> = when (tab) {
    AppTab.HOME -> Icons.Rounded.Home to Icons.Outlined.Home
    AppTab.EXPLORE -> Icons.Rounded.Explore to Icons.Outlined.Explore
    AppTab.LIBRARY -> Icons.Rounded.LibraryMusic to Icons.Outlined.LibraryMusic
    AppTab.LISTEN_TOGETHER -> Icons.Rounded.Groups to Icons.Outlined.Groups
    AppTab.PROFILE -> Icons.Rounded.Person to Icons.Outlined.Person
}

@Composable
fun BottomNavigation(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    highContrast: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = 26.dp, strong = true, highContrast = highContrast)
                .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val (filledIcon, outlinedIcon) = tabIcons(tab)
                val pillColor by animateColorAsState(
                    targetValue = if (selected) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                    animationSpec = spring(),
                    label = "nav_pill_color"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) SoreviaTextPrimary else SoreviaTextMuted,
                    label = "nav_icon_tint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(pillColor)
                        .glassClickable { onSelectTab(tab) }
                        .padding(horizontal = 2.dp, vertical = 6.dp)
                        .testTag("nav_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) filledIcon else outlinedIcon,
                        contentDescription = tab.label,
                        tint = contentTint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 11.sp
                        ),
                        color = contentTint,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SoreviaNavRail(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        modifier = modifier,
        containerColor = SoreviaSecondaryBg,
        header = {
            SoreviaLogoMark(
                size = 32.dp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
    ) {
        AppTab.entries.forEach { tab ->
            val selected = tab == currentTab
            val (filledIcon, outlinedIcon) = tabIcons(tab)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) filledIcon else outlinedIcon,
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = SoreviaBlack,
                    selectedTextColor = SoreviaTextPrimary,
                    indicatorColor = SoreviaAccent,
                    unselectedIconColor = SoreviaTextMuted,
                    unselectedTextColor = SoreviaTextMuted
                ),
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
            )
        }
    }
}
