package com.slogan.tv.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.components.MediaCard
import com.slogan.tv.app.ui.components.TvsFocusable
import com.slogan.tv.app.ui.components.TopNavBar
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganWhite

/** 搜索页（spec §5.3）：虚拟键盘 + 实时联想 + 结果卡片 */
@Composable
fun SearchScreen(
    onNavigate: (String) -> Unit,
    viewModel: com.slogan.tv.app.AppViewModel,
    onEntryClick: (com.slogan.tv.library.model.LibraryEntry) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("search") }

    // 虚拟键盘布局（遥控器 D-pad 导航）
    val keyboardRows = listOf(
        listOf("A", "B", "C", "D", "E", "F"),
        listOf("G", "H", "I", "J", "K", "L"),
        listOf("M", "N", "O", "P", "Q", "R"),
        listOf("S", "T", "U", "V", "W", "X"),
        listOf("Y", "Z", "0", "1", "2", "3"),
        listOf("4", "5", "6", "7", "8", "9"),
        listOf("删除", "空格", "清除"),
    )

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column {
            TopNavBar(
                selectedTab = selectedTab,
                onTabSelect = { route -> onNavigate(route) },
            )

            Row(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                // 左侧：搜索框 + 虚拟键盘
                Column(
                    modifier = Modifier.weight(0.4f).padding(end = 24.dp),
                ) {
                    // 搜索输入框
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1A1A24))
                            .padding(16.dp),
                    ) {
                        if (query.isEmpty()) {
                            Text("输入影片名搜索...", color = SloganGray, fontSize = 16.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            textStyle = TextStyle(color = SloganWhite, fontSize = 16.sp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // 虚拟键盘
                    Column(
                        modifier = Modifier.padding(top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        keyboardRows.forEach { rowKeys ->
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                rowKeys.forEach { key ->
                                    TvsFocusable(
                                        onClick = {
                                            when (key) {
                                                "删除" -> if (query.isNotEmpty()) query = query.dropLast(1)
                                                "空格" -> query += " "
                                                "清除" -> query = ""
                                                else -> query += key
                                            }
                                        },
                                    ) { isFocused ->
                                        Text(
                                            text = key,
                                            color = when {
                                                isFocused -> SloganWhite
                                                key.length > 1 -> SloganGray
                                                else -> SloganWhite
                                            },
                                            fontSize = if (key.length > 1) 12.sp else 16.sp,
                                            modifier = Modifier
                                                .background(
                                                    color = when {
                                                        isFocused -> Color(0xFFE50914)
                                                        else -> Color(0xFF22222A)
                                                    },
                                                )
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 右侧：搜索结果
                Column(
                    modifier = Modifier.weight(0.6f),
                ) {
                    Text(
                        text = if (query.isEmpty()) "热门搜索" else "搜索「$query」",
                        color = SloganWhite,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                    // 实时联想（评审 F3）：query 每变即搜，结果走真实卡片+海报
                    val results = viewModel.search(query)
                    val posterLoader = com.slogan.tv.app.ui.home.PlaybackService.imageLoader(
                        androidx.compose.ui.platform.LocalContext.current
                    )
                    if (results.isEmpty()) {
                        Text(
                            text = if (query.isEmpty()) "输入关键词开始搜索" else "没有匹配的结果",
                            color = SloganGray,
                            fontSize = 14.sp,
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(results, key = { com.slogan.tv.app.AppViewModel.entryId(it) }) { entry ->
                                MediaCard(
                                    title = when (entry) {
                                        is com.slogan.tv.library.model.LibraryEntry.Movie -> entry.parsed.title
                                        is com.slogan.tv.library.model.LibraryEntry.Series -> entry.title
                                        is com.slogan.tv.library.model.LibraryEntry.Episode -> entry.parsed.title
                                    },
                                    subtitle = when (entry) {
                                        is com.slogan.tv.library.model.LibraryEntry.Movie -> entry.parsed.year?.toString()
                                        is com.slogan.tv.library.model.LibraryEntry.Series -> "${entry.seasons.size} 季"
                                        is com.slogan.tv.library.model.LibraryEntry.Episode -> entry.parsed.year?.toString()
                                    },
                                    on_click = { onEntryClick(entry) },
                                    poster = com.slogan.tv.app.ui.home.entryPoster(entry),
                                    imageLoader = posterLoader,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
