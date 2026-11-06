package com.slogan.tv.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.components.TopNavBar
import com.slogan.tv.app.ui.theme.SloganWhite

/** 首页行数据 */
data class HomeRow(
    val title: String,
    val items: List<String>, // TODO: 改为 LibraryEntry
)

/** 首页 ViewModel（TODO: 接 LibraryRepository） */
class HomeViewModel {
    val rows = listOf(
        HomeRow("继续观看", listOf("沙丘 2", "三体 S1", "流浪地球 2", "奥本海默")),
        HomeRow("最近添加", listOf("星际穿越", "功夫", "芭比", "让子弹飞")),
        HomeRow("4K", listOf("沙丘 2", "流浪地球 2", "银翼杀手 2049")),
    )
}

/** 首页（spec §5.3）：顶部导航 + Hero 区 + 内容行 */
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    viewModel: HomeViewModel = HomeViewModel(),
) {
    var selectedTab by remember { mutableStateOf("home") }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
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

            // Hero 区（TODO: 接 LibraryRepository 的精选数据）
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp)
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
                            text = "Slogan",
                            color = SloganWhite,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // 内容行
            items(viewModel.rows) { row ->
                com.slogan.tv.app.ui.components.MediaRow(
                    title = row.title,
                    items = row.items,
                    itemTitle = { it },
                    onItemClick = { /* TODO: navigate to detail */ },
                )
            }
        }
    }
}

@Composable
private fun HomeRowItem(title: String, items: List<String>) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        Text(
            text = title,
            color = SloganWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 48.dp, vertical = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(items) { item ->
                // TODO: 换成 MediaCard + CoverImage
                Box(
                    modifier = Modifier
                        .size(width = 140.dp, height = 210.dp)
                        .background(Color(0xFF1C1C24)),
                ) {
                    Text(
                        text = item,
                        color = SloganWhite,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}
