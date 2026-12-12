package com.slogan.tv.app.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.components.TvsFocusable
import com.slogan.tv.app.ui.components.TopNavBar
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganWhite

data class FileItem(val name: String, val isDirectory: Boolean, val sizeMB: Double? = null)

/** 文件浏览器（spec §5.3）：经典文件树，识别失败的媒体在此 */
@Composable
fun FileBrowserScreen(
    onNavigate: (String) -> Unit,
) {
    var selectedTab by remember { mutableStateOf("files") }
    var currentPath by remember { mutableStateOf("/NAS/媒体") }

    // TODO: 从 MediaSource 获取真实文件列表
    val files = remember {
        listOf(
            FileItem("电影", true),
            FileItem("剧集", true),
            FileItem("沙丘2.2024.mkv", false, 67400.0),
            FileItem("未识别的视频.mp4", false, 2200.0),
            FileItem("笔记.txt", false, 0.001),
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column {
            TopNavBar(
                selectedTab = selectedTab,
                onTabSelect = { route -> onNavigate(route) },
            )

            // 路径栏
            Row(
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = currentPath,
                    color = SloganGray,
                    fontSize = 14.sp,
                )
            }

            // 文件列表
            Column(
                modifier = Modifier.padding(horizontal = 48.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                files.forEach { file ->
                    TvsFocusable(
                        onClick = {
                            if (file.isDirectory) {
                                currentPath += "/${file.name}"
                            }
                            // TODO: 播放或导航
                        },
                    ) { isFocused ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = if (isFocused) Color(0xFF22222E) else Color.Transparent,
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (file.isDirectory) "📁" else "🎬",
                                fontSize = 18.sp,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                            Text(
                                text = file.name,
                                color = SloganWhite,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f),
                            )
                            file.sizeMB?.let { size ->
                                Text(
                                    text = if (size > 1024) "${"%.1f".format(size / 1024)} GB" else "${"%.0f".format(size)} MB",
                                    color = SloganGray,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
