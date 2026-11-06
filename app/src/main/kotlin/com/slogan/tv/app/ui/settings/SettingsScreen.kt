package com.slogan.tv.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.slogan.tv.app.ui.theme.SloganRed
import com.slogan.tv.app.ui.theme.SloganWhite

/** 设置页（spec §5.3）：媒体源管理、音频直通、字幕、关于 */
@Composable
fun SettingsScreen(
    onNavigate: (String) -> Unit,
) {
    var selectedTab by remember { mutableStateOf("settings") }
    var passthroughMode by remember { mutableStateOf("auto") }
    var hwDecode by remember { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column {
            TopNavBar(
                selectedTab = selectedTab,
                onTabSelect = { route -> onNavigate(route) },
            )

            Text(
                text = "设置",
                color = SloganWhite,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 16.dp),
            )

            Column(
                modifier = Modifier.padding(horizontal = 48.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 媒体源管理
                SettingSection("媒体源") {
                    TvsFocusable(
                        onClick = { /* TODO: SourceManagerScreen */ },
                    ) { isFocused ->
                        SettingItem(
                            title = "管理媒体源",
                            subtitle = "添加、编辑 SMB/NFS/本地源",
                            isFocused = isFocused,
                        )
                    }
                }

                // 音频直通
                SettingSection("音频") {
                    Text(
                        text = "音频直通",
                        color = SloganGray,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        listOf("auto" to "自动", "force" to "强制直通", "pcm" to "PCM").forEach { (id, label) ->
                            TvsFocusable(
                                onClick = { passthroughMode = id },
                            ) { isFocused ->
                                val isSelected = passthroughMode == id
                                Text(
                                    text = label,
                                    color = when {
                                        isSelected -> SloganWhite
                                        isFocused -> SloganWhite
                                        else -> SloganGray
                                    },
                                    fontSize = 14.sp,
                                    modifier = Modifier
                                        .background(
                                            color = when {
                                                isSelected -> Color(0x33E50914)
                                                isFocused -> Color(0x22FFFFFF)
                                                else -> Color(0xFF1A1A24)
                                            },
                                        )
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "设备支持: AC3, EAC3 (探测结果)",
                        color = Color(0xFF666666),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                // 硬件解码
                SettingSection("播放") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("硬件解码", color = SloganWhite, fontSize = 15.sp)
                            Text("使用 MediaCodec 加速（推荐）", color = SloganGray, fontSize = 12.sp)
                        }
                        Switch(
                            checked = hwDecode,
                            onCheckedChange = { hwDecode = it },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = SloganRed,
                            ),
                        )
                    }
                }

                // 关于
                SettingSection("关于") {
                    SettingInfo("版本", "0.1.0")
                    SettingInfo("内核", "mpv LGPL")
                    SettingInfo("协议", "影聚于此，一屏尽收")
                }
            }
        }
    }
}

@Composable
private fun SettingSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Text(
            text = title,
            color = SloganRed,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        content()
    }
}

@Composable
private fun SettingItem(title: String, subtitle: String, isFocused: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isFocused) Color(0xFF22222E) else Color(0xFF1A1A24))
            .padding(16.dp),
    ) {
        Column {
            Text(text = title, color = SloganWhite, fontSize = 15.sp)
            Text(text = subtitle, color = SloganGray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingInfo(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = SloganGray, fontSize = 13.sp)
        Text(text = value, color = SloganWhite, fontSize = 13.sp)
    }
}
