package com.slogan.tv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.slogan.tv.app.ui.nav.AppNav
import com.slogan.tv.app.ui.theme.SloganTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A55（Android 9）实测配方：强制窗口背景 → 首帧可绘制 → splash 退出 →
        // TextureView surface 可创建（DebugPlayerActivity 同款修复）
        window.setBackgroundDrawableResource(android.R.color.black)
        setContent {
            SloganTheme {
                AppNav()
            }
        }
    }
}
