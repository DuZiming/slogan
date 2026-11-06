package com.slogan.tv.app.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.components.TvsFocusable
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganRed
import com.slogan.tv.app.ui.theme.SloganWhite

/** 详情页数据 */
data class DetailData(
    val title: String,
    val year: Int?,
    val qualityBadges: List<String>,
    val fileSize: String,
    val resolution: String,
    val audioCodec: String,
    val subtitleTracks: Int,
    val isSeries: Boolean = false,
    val seasons: List<Season> = emptyList(),
)

data class Season(val number: Int, val episodes: List<Episode>)
data class Episode(val number: Int, val title: String, val durationMin: Int)

/** 详情页（spec §5.3）：大背景 + 大标题 + 画质标 + 红播放 + 技术参数 + 剧集选集 */
@Composable
fun DetailScreen(
    entryId: String,
    onPlay: (String) -> Unit,
    onBack: () -> Unit,
) {
    // TODO: 从 LibraryRepository 获取真实数据
    val data = remember {
        DetailData(
            title = "沙丘：第二部",
            year = 2024,
            qualityBadges = listOf("4K", "HDR10+", "杜比视界"),
            fileSize = "67.4 GB",
            resolution = "3840×2160",
            audioCodec = "DTS-HD MA 7.1",
            subtitleTracks = 3,
            isSeries = false,
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 背景区（渐变模拟）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF2B1A0E), Color(0xFF1A0D06), Color(0xFF000000)),
                        ),
                    ),
            )

            // 信息区
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
            ) {
                // 标题
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = data.title,
                        color = SloganWhite,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    data.year?.let {
                        Text(
                            text = " · $it",
                            color = SloganGray,
                            fontSize = 24.sp,
                        )
                    }
                }

                // 画质标
                Row(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    data.qualityBadges.forEach { badge ->
                        Text(
                            text = badge,
                            color = SloganRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .background(
                                    color = Color(0x22E50914),
                                    shape = RoundedCornerShape(4.dp),
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // 操作按钮
                Row(
                    modifier = Modifier.padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 播放按钮（红色，第一焦点）
                    TvsFocusable(
                        onClick = { onPlay(entryId) },
                    ) { isFocused ->
                        Text(
                            text = "▶ 播放",
                            color = if (isFocused) SloganWhite else Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(
                                    color = if (isFocused) Color(0xFFFF3B3B) else SloganRed,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .padding(horizontal = 32.dp, vertical = 12.dp),
                        )
                    }

                    // 收藏按钮
                    TvsFocusable(
                        onClick = { /* TODO: toggle favorite */ },
                    ) { isFocused ->
                        Text(
                            text = "☆ 收藏",
                            color = if (isFocused) SloganWhite else SloganGray,
                            fontSize = 16.sp,
                            modifier = Modifier
                                .background(
                                    color = Color(0x1AFFFFFF),
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                }

                // 技术参数面板（spec §5.4 发烧友向）
                Column(
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .background(
                            color = Color(0xFF111111),
                            shape = RoundedCornerShape(8.dp),
                        )
                        .padding(20.dp),
                ) {
                    Text(
                        text = "技术参数",
                        color = SloganGray,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    TechRow("分辨率", data.resolution)
                    TechRow("音频", data.audioCodec)
                    TechRow("字幕轨", "${data.subtitleTracks} 条")
                    TechRow("文件大小", data.fileSize)
                }
            }
        }
    }
}

@Composable
private fun TechRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = SloganGray, fontSize = 13.sp)
        Text(text = value, color = SloganWhite, fontSize = 13.sp)
    }
}
