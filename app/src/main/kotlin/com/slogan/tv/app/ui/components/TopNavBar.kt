package com.slogan.tv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganRed
import com.slogan.tv.app.ui.theme.SloganWhite

/** 顶部导航 Tab */
data class NavTab(val route: String, val label: String)

/** 顶部导航栏（spec §5.2）：常驻窄条、Logo→搜索→首页/电影/剧集/收藏/文件→设置 */
@Composable
fun TopNavBar(
    selectedTab: String,
    onTabSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(
        NavTab("home", "首页"),
        NavTab("movies", "电影"),
        NavTab("series", "剧集"),
        NavTab("favorites", "收藏"),
        NavTab("files", "文件"),
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xCC000000), Color(0x00000000))
                )
            )
            .padding(horizontal = 48.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Logo
        Text(
            text = "SLOGAN",
            color = SloganRed,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            modifier = Modifier.padding(end = 16.dp),
        )

        // 导航 Tab
        tabs.forEach { tab ->
            val isSelected = tab.route == selectedTab
            TvsFocusable(
                onClick = { onTabSelect(tab.route) },
            ) { isFocused ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tab.label,
                        color = if (isSelected || isFocused) SloganWhite else SloganGray,
                        fontSize = 16.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(width = 24.dp, height = 3.dp)
                            .background(if (isSelected) SloganRed else Color.Transparent)
                    )
                }
            }
        }

        // 右侧：搜索 + 设置
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvsFocusable(onClick = { onTabSelect("search") }) { isFocused ->
                Text(
                    text = "⌕ 搜索",
                    color = if (isFocused) SloganWhite else SloganGray,
                    fontSize = 16.sp,
                )
            }
            TvsFocusable(
                onClick = { onTabSelect("settings") },
                modifier = Modifier.padding(start = 24.dp),
            ) { isFocused ->
                Text(
                    text = "⚙ 设置",
                    color = if (isFocused) SloganWhite else SloganGray,
                    fontSize = 16.sp,
                )
            }
        }
    }
}
