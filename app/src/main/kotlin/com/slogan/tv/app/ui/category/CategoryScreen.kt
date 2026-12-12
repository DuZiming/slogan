package com.slogan.tv.app.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.components.MediaCard
import com.slogan.tv.app.ui.components.TvsFocusable
import com.slogan.tv.app.ui.components.TopNavBar
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganWhite

/** 分类子类别 */
data class SubCategory(val id: String, val label: String)

/** 分类页数据 */
data class CategoryData(
    val title: String,
    val subCategories: List<SubCategory>,
    val items: List<CategoryItem>,
)

data class CategoryItem(val id: String, val title: String, val subtitle: String? = null)

/** 分类页（spec §5.3）：无 Hero；顶部子分类条 + 统一 Tile */
@Composable
fun CategoryScreen(
    title: String,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(title.lowercase()) }
    var selectedSub by remember { mutableStateOf("all") }

    // TODO: 从 LibraryRepository 获取真实数据
    val data = remember {
        CategoryData(
            title = title,
            subCategories = listOf(
                SubCategory("all", "全部"),
                SubCategory("4k", "4K"),
                SubCategory("dolby", "杜比"),
                SubCategory("recent", "最近添加"),
            ),
            items = (1..12).map {
                CategoryItem("item-$it", "影片 $it", "${2020 + it % 5}")
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column {
            TopNavBar(
                selectedTab = selectedTab,
                onTabSelect = { route ->
                    selectedTab = route
                    onNavigate(route)
                },
            )

            // 页面标题
            Text(
                text = title,
                color = SloganWhite,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 16.dp),
            )

            // 子分类条
            Row(
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                data.subCategories.forEach { sub ->
                    TvsFocusable(
                        onClick = { selectedSub = sub.id },
                    ) { isFocused ->
                        val isSelected = sub.id == selectedSub
                        Text(
                            text = sub.label,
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

            // 海报网格
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(horizontal = 48.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(data.items) { item ->
                    MediaCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        on_click = { onNavigate("detail/${item.id}") },
                    )
                }
            }
        }
    }
}
