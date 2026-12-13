package com.slogan.tv.app.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.AppViewModel
import com.slogan.tv.app.ui.components.MediaCard
import com.slogan.tv.app.ui.components.TopNavBar
import com.slogan.tv.app.ui.home.PlaybackService
import com.slogan.tv.app.ui.home.entryPoster
import com.slogan.tv.library.model.LibraryEntry
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganWhite

/** 分类页（spec §5.3）：无 Hero；子分类条 + 统一 Tile；数据来自 AppViewModel（评审 F4）。 */
@Composable
fun CategoryScreen(
    title: String,
    onNavigate: (String) -> Unit,
    viewModel: AppViewModel,
    onEntryClick: (LibraryEntry) -> Unit,
    emptyHint: String? = null,
) {
    var selectedTab by remember { mutableStateOf(routeFor(title)) }
    var selectedSub by remember { mutableStateOf("all") }

    val all: List<LibraryEntry> = when (title) {
        "电影" -> viewModel.movies()
        "剧集" -> viewModel.series()
        else -> emptyList() // 收藏：v1 无持久化收藏，走空态
    }
    val items = when (selectedSub) {
        "4k" -> all.filter { entry ->
            when (entry) {
                is LibraryEntry.Movie -> entry.parsed.qualityTokens.any { it.name.contains("4K", true) || it.name.contains("2160", true) }
                is LibraryEntry.Episode -> entry.parsed.qualityTokens.any { it.name.contains("4K", true) || it.name.contains("2160", true) }
                else -> false
            }
        }
        else -> all
    }
    val posterLoader = PlaybackService.imageLoader(LocalContext.current)

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column {
            TopNavBar(
                selectedTab = selectedTab,
                onTabSelect = { route ->
                    selectedTab = route
                    onNavigate(route)
                },
            )

            Text(
                text = title,
                color = SloganWhite,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 16.dp),
            )

            if (all.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "📂", fontSize = 40.sp)
                        Text(
                            text = emptyHint ?: "没有找到媒体文件",
                            color = SloganGray,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                return@Column
            }

            // 子分类条（按库内真实质量 token 提供过滤）
            Row(
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                listOf("all" to "全部", "4k" to "4K").forEach { (id, label) ->
                    com.slogan.tv.app.ui.components.TvsFocusable(
                        onClick = { selectedSub = id },
                    ) { isFocused ->
                        val isSelected = id == selectedSub
                        Text(
                            text = label,
                            color = when {
                                isSelected -> SloganWhite
                                isFocused -> SloganWhite
                                else -> SloganGray
                            },
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .background(
                                    color = if (isSelected) Color(0x33E50914) else Color(0x1AFFFFFF),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                                )
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(horizontal = 48.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { com.slogan.tv.app.AppViewModel.entryId(it) }) { entry ->
                    MediaCard(
                        title = when (entry) {
                            is LibraryEntry.Movie -> entry.parsed.title
                            is LibraryEntry.Series -> entry.title
                            is LibraryEntry.Episode -> entry.parsed.title
                        },
                        subtitle = when (entry) {
                            is LibraryEntry.Movie -> entry.parsed.year?.toString()
                            is LibraryEntry.Series -> "${entry.seasons.size} 季"
                            is LibraryEntry.Episode -> entry.parsed.year?.toString()
                        },
                        on_click = { onEntryClick(entry) },
                        poster = entryPoster(entry),
                        imageLoader = posterLoader,
                    )
                }
            }
        }
    }
}

private fun routeFor(title: String): String = when (title) {
    "电影" -> "movies"
    "剧集" -> "series"
    "收藏" -> "favorites"
    else -> "home"
}
