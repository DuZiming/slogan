package com.slogan.tv.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.theme.SloganGray
import com.slogan.tv.app.ui.theme.SloganRed
import com.slogan.tv.app.ui.theme.SloganWhite

/**
 * 海报卡片（spec §5.2）：2:3 比例、选中放大+上浮+红色边框发光、未选中缩小退后。
 * poster 为 Coil 模型（PosterRef）；加载前/失败显示渐变占位（封面链第一级）。
 */
@Composable
fun MediaCard(
    title: String,
    subtitle: String? = null,
    on_click: () -> Unit,
    modifier: Modifier = Modifier,
    poster: Any? = null,
    imageLoader: coil.ImageLoader? = null,
) {
    TvsFocusable(
        onClick = on_click,
        modifier = modifier,
    ) { isFocused ->
        val scale by animateFloatAsState(
            targetValue = if (isFocused) 1.12f else 1.0f,
            animationSpec = tween(durationMillis = 200),
            label = "cardScale",
        )

        Box(
            modifier = Modifier
                .width(140.dp)
                .height(210.dp)
                .scale(scale)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2A2A35), Color(0xFF1A1A24)),
                    ),
                    shape = RoundedCornerShape(8.dp),
                )
                .border(
                    width = if (isFocused) 3.dp else 0.dp,
                    color = if (isFocused) SloganRed else Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                ),
        ) {
            // 封面：成功则铺满卡片；加载中/失败不渲染 → 渐变占位露出
            if (poster != null && imageLoader != null) {
                coil.compose.AsyncImage(
                    model = poster,
                    contentDescription = title,
                    imageLoader = imageLoader,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = title,
                    color = SloganWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.let {
                    Text(
                        text = it,
                        color = SloganGray,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0x22E50914),
                                ),
                            ),
                            shape = RoundedCornerShape(8.dp),
                        ),
                )
            }
        }
    }
}
