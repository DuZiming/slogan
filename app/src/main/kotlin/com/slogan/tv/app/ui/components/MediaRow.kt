package com.slogan.tv.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slogan.tv.app.ui.theme.SloganWhite

/**
 * 内容行（spec §5.3）：行标题 + 横向 LazyRow，卡片间距均匀。
 */
@Composable
fun <T> MediaRow(
    title: String,
    items: List<T>,
    itemTitle: (T) -> String,
    itemSubtitle: (T) -> String? = { null },
    onItemClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    itemPoster: (T) -> Any? = { null },
    imageLoader: coil.ImageLoader? = null,
) {
    androidx.compose.foundation.layout.Column(modifier = modifier.padding(top = 24.dp)) {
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
                MediaCard(
                    title = itemTitle(item),
                    subtitle = itemSubtitle(item),
                    on_click = { onItemClick(item) },
                    poster = itemPoster(item),
                    imageLoader = imageLoader,
                )
            }
        }
    }
}
