package com.slogan.tv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.slogan.tv.app.ui.nav.AppNav
import com.slogan.tv.app.ui.theme.SloganTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SloganTheme {
                AppNav()
            }
        }
    }
}
