package com.slogan.tv.app.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.components.TopNavBar
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganWhite

/**
 * 文件浏览器（spec §5.3）：v1 诚实空态。
 * 真实文件树需要 MediaSource 目录浏览接线（评审 F4 裁定推迟，ledger 有记录）；
 * 不展示任何伪造的文件列表。
 */
@Composable
fun FileBrowserScreen(
    onNavigate: (String) -> Unit,
) {
    var selectedTab by remember { mutableStateOf("files") }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column {
            TopNavBar(
                selectedTab = selectedTab,
                onTabSelect = { route -> onNavigate(route) },
            )

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "📁", fontSize = 40.sp)
                    Text(
                        text = "文件浏览器即将推出",
                        color = SloganWhite,
                        fontSize = 20.sp,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Text(
                        text = "请从首页/分类页进入媒体（v1 全部影片已入库）",
                        color = SloganGray,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}
