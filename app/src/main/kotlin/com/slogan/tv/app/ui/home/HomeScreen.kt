package com.slogan.tv.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.AppViewModel
import com.slogan.tv.library.model.LibraryEntry
import com.slogan.tv.app.ui.components.MediaRow
import com.slogan.tv.app.ui.components.TopNavBar
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganRed
import com.slogan.tv.app.ui.theme.SloganWhite

/** 首页（spec §5.3）：顶部导航 + Hero 区 + 内容行（真实数据） */
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    onEntryClick: (LibraryEntry) -> Unit,
    viewModel: AppViewModel,
) {
    var selectedTab by remember { mutableStateOf("home") }
    val snapshot by viewModel.snapshot.collectAsState()
    val scanning by viewModel.scanning.collectAsState()
    val status by viewModel.status.collectAsState()

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (scanning) {
            // 扫描中：显示进度
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(color = SloganRed, modifier = Modifier.size(48.dp))
                Text(
                    text = status,
                    color = SloganGray,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        } else if (snapshot == null || snapshot?.entries?.isEmpty() == true) {
            // 无数据
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(text = "📹", fontSize = 48.sp)
                Text(
                    text = "没有找到媒体文件",
                    color = SloganWhite,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Text(
                    text = status,
                    color = SloganGray,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else {
            // 有数据：显示海报墙
            val posterLoader = PlaybackService.imageLoader(LocalContext.current)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 48.dp),
            ) {
                // 顶部导航
                item {
                    TopNavBar(
                        selectedTab = selectedTab,
                        onTabSelect = { route ->
                            selectedTab = route
                            onNavigate(route)
                        },
                    )
                }

                // Hero 区：最近添加的第一部
                val recent = viewModel.recentlyAdded()
                if (recent.isNotEmpty()) {
                    item {
                        val hero = recent.first()
                        val heroTitle = when (hero) {
                            is LibraryEntry.Movie -> hero.parsed.title
                            is LibraryEntry.Series -> hero.title
                            is LibraryEntry.Episode -> hero.parsed.title
                        }
                        val heroYear = when (hero) {
                            is LibraryEntry.Movie -> hero.parsed.year
                            is LibraryEntry.Series -> null
                            is LibraryEntry.Episode -> hero.parsed.year
                        }
                        val badges = when (hero) {
                            is LibraryEntry.Movie -> hero.parsed.qualityTokens
                            is LibraryEntry.Series -> emptySet()
                            is LibraryEntry.Episode -> hero.parsed.qualityTokens
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(380.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF1a1a2e),
                                            Color(0xFF0d0d1a),
                                            Color(0xFF000000),
                                        )
                                    )
                                ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 48.dp, bottom = 32.dp),
                            ) {
                                Text(
                                    text = "影聚于此，一屏尽收",
                                    color = Color(0xFFF5C78A),
                                    fontSize = 14.sp,
                                    letterSpacing = 4.sp,
                                )
                                Text(
                                    text = heroTitle,
                                    color = SloganWhite,
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(
                                    modifier = Modifier.padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    heroYear?.let {
                                        Text("· $it", color = SloganGray, fontSize = 16.sp)
                                    }
                                    badges.forEach { badge ->
                                        Text(
                                            text = badge.name,
                                            color = SloganRed,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .background(
                                                    color = Color(0x22E50914),
                                                )
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 内容行：最近添加
                if (recent.isNotEmpty()) {
                    item {
                        MediaRow(
                            title = "最近添加",
                            items = recent,
                            itemTitle = { entry ->
                                when (entry) {
                                    is LibraryEntry.Movie -> entry.parsed.title
                                    is LibraryEntry.Series -> entry.title
                                    is LibraryEntry.Episode -> entry.parsed.title
                                }
                            },
                            itemSubtitle = { entry ->
                                when (entry) {
                                    is LibraryEntry.Movie -> entry.parsed.year?.toString()
                                    is LibraryEntry.Series -> "${entry.seasons.size} 季"
                                    is LibraryEntry.Episode -> entry.parsed.year?.toString()
                                }
                            },
                            itemPoster = { entry -> entryPoster(entry) },
                            imageLoader = posterLoader,
                            onItemClick = onEntryClick,
                        )
                    }
                }

                // 内容行：全部电影
                val movies = viewModel.movies()
                if (movies.isNotEmpty()) {
                    item {
                        MediaRow(
                            title = "电影 (${movies.size})",
                            items = movies,
                            itemTitle = { it.parsed.title },
                            itemSubtitle = { it.parsed.year?.toString() },
                            itemPoster = { entryPoster(it) },
                            imageLoader = posterLoader,
                            onItemClick = onEntryClick,
                        )
                    }
                }

                // 内容行：剧集
                val series = viewModel.series()
                if (series.isNotEmpty()) {
                    item {
                        MediaRow(
                            title = "剧集 (${series.size})",
                            items = series,
                            itemTitle = { it.title },
                            itemSubtitle = { "${it.seasons.size} 季" },
                            itemPoster = { entryPoster(it) },
                            imageLoader = posterLoader,
                            onItemClick = onEntryClick,
                        )
                    }
                }
            }
        }
    }
}
