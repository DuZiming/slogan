package com.slogan.tv.app.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.AppViewModel
import com.slogan.tv.app.ui.components.TvsFocusable
import com.slogan.tv.app.ui.home.PlaybackService
import com.slogan.tv.app.ui.home.entryPoster
import com.slogan.tv.app.ui.nav.entryPlayPath
import com.slogan.tv.library.model.LibraryEntry
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganRed
import com.slogan.tv.app.ui.theme.SloganWhite
import java.util.Locale

/** 详情页（spec §5.3）：真实条目数据（评审 F4）；播放传文件路径（修复 entryId 误当 URL）。 */
@Composable
fun DetailScreen(
    entryId: String,
    viewModel: AppViewModel,
    onPlay: (String) -> Unit,
    onBack: () -> Unit,
) {
    val entry = remember(entryId) { viewModel.findEntry(entryId) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (entry == null) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(text = "条目不存在或已移除", color = SloganWhite, fontSize = 20.sp)
                TvsFocusable(
                    onClick = onBack,
                    modifier = Modifier.padding(top = 16.dp),
                ) { isFocused ->
                    Text(
                        text = "返回",
                        color = SloganWhite,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .background(
                                color = if (isFocused) Color(0xFFFF3B3B) else SloganRed,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    )
                }
            }
            return
        }

        val playPath = entryPlayPath(entry)
        val title = when (entry) {
            is LibraryEntry.Movie -> entry.parsed.title
            is LibraryEntry.Series -> entry.title
            is LibraryEntry.Episode -> entry.parsed.title
        }
        val year = when (entry) {
            is LibraryEntry.Movie -> entry.parsed.year
            is LibraryEntry.Episode -> entry.parsed.year
            else -> null
        }
        val badges = when (entry) {
            is LibraryEntry.Movie -> entry.parsed.qualityTokens.map { it.name }
            is LibraryEntry.Episode -> entry.parsed.qualityTokens.map { it.name }
            else -> emptyList()
        }
        val fileSize = when (entry) {
            is LibraryEntry.Movie -> formatSize(entry.file.sizeBytes)
            is LibraryEntry.Series ->
                entry.seasons.values.flatten().sumOf { it.file.sizeBytes }.let(::formatSize)
            is LibraryEntry.Episode -> formatSize(entry.file.sizeBytes)
        }
        val poster = entryPoster(entry)
        val posterLoader = PlaybackService.imageLoader(LocalContext.current)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // 背景区：海报（如有）+ 渐变
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF2B1A0E), Color(0xFF1A0D06), Color(0xFF000000)),
                        ),
                    ),
            ) {
                if (poster != null) {
                    coil.compose.AsyncImage(
                        model = poster,
                        contentDescription = title,
                        imageLoader = posterLoader,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xEE000000), Color.Transparent),
                                ),
                            ),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        color = SloganWhite,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    year?.let {
                        Text(text = " · $it", color = SloganGray, fontSize = 24.sp)
                    }
                }

                if (badges.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        badges.forEach { badge ->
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
                }

                Row(
                    modifier = Modifier.padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TvsFocusable(
                        onClick = { onPlay(playPath) },
                    ) { isFocused ->
                        Text(
                            text = "▶ 播放",
                            color = SloganWhite,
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

                    TvsFocusable(
                        onClick = { /* TODO: toggle favorite（v1 无收藏存储） */ },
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

                // 技术参数（扫描可得的真实字段；音频/字幕轨需播放期探测，v1 不展示假数据）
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
                    when (entry) {
                        is LibraryEntry.Series -> {
                            TechRow("季数", "${entry.seasons.size}")
                            TechRow("总集数", "${entry.seasons.values.sumOf { it.size }}")
                        }
                        else -> TechRow("文件大小", fileSize)
                    }
                    TechRow(
                        "来源路径",
                        when (entry) {
                            is LibraryEntry.Movie -> entry.file.relativePath ?: entry.file.path
                            is LibraryEntry.Episode -> entry.file.relativePath ?: entry.file.path
                            is LibraryEntry.Series ->
                                entry.seasons.values.firstOrNull()?.firstOrNull()?.file?.path ?: ""
                        },
                    )
                }

                // 剧集选集（Series）
                if (entry is LibraryEntry.Series) {
                    entry.seasons.toSortedMap().forEach { (seasonNum, episodes) ->
                        Text(
                            text = "第 $seasonNum 季",
                            color = SloganWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                        )
                        episodes.forEach { ep ->
                            TvsFocusable(
                                onClick = { onPlay(ep.file.path) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            ) { isFocused ->
                                Text(
                                    text = "第 ${ep.episode} 集 · ${ep.file.name}",
                                    color = if (isFocused) SloganWhite else SloganGray,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .background(
                                            color = if (isFocused) Color(0x22FFFFFF) else Color.Transparent,
                                            shape = RoundedCornerShape(6.dp),
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / 1073741824.0)
    bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    else -> "$bytes B"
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
        Text(text = value, color = SloganWhite, fontSize = 13.sp, maxLines = 1)
    }
}
