package com.slogan.tv.app.ui.nav

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.slogan.tv.library.model.LibraryEntry

/** 全部导航路由 */
object Routes {
    const val HOME = "home"
    const val MOVIES = "movies"
    const val SERIES = "series"
    const val FAVORITES = "favorites"
    const val SEARCH = "search"
    const val FILES = "files"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{entryId}"
    const val PLAYER = "player?url={url}"

    // entryId/path 含 ':'、'/'、CJK 与特殊字符——必须 Uri 编码进路由
    fun detail(entryId: String) = "detail/${Uri.encode(entryId)}"
    fun player(url: String) = "player?url=${Uri.encode(url)}"
}

/** 条目 → 播放文件路径（剧集取第 1 集） */
fun entryPlayPath(entry: LibraryEntry): String = when (entry) {
    is LibraryEntry.Movie -> entry.file.path
    is LibraryEntry.Series ->
        entry.seasons.values.firstOrNull()?.firstOrNull()?.file?.path ?: ""
    is LibraryEntry.Episode -> entry.file.path
}

@Composable
fun AppNav() {
    val navController = rememberNavController()
    val appViewModel: com.slogan.tv.app.AppViewModel = androidx.lifecycle.viewmodel.compose.viewModel()

    val openDetail: (LibraryEntry) -> Unit = { entry ->
        navController.navigate(Routes.detail(com.slogan.tv.app.AppViewModel.entryId(entry)))
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            com.slogan.tv.app.ui.home.HomeScreen(
                onNavigate = { route -> navController.navigate(route) },
                // spec §5.2 返回键语义：播放→详情→上级（评审 F5：移除绕过详情的测试捷径）
                onEntryClick = openDetail,
                viewModel = appViewModel,
            )
        }
        composable(Routes.MOVIES) {
            com.slogan.tv.app.ui.category.CategoryScreen(
                title = "电影",
                onNavigate = { route -> navController.navigate(route) },
                viewModel = appViewModel,
                onEntryClick = openDetail,
            )
        }
        composable(Routes.SERIES) {
            com.slogan.tv.app.ui.category.CategoryScreen(
                title = "剧集",
                onNavigate = { route -> navController.navigate(route) },
                viewModel = appViewModel,
                onEntryClick = openDetail,
            )
        }
        composable(Routes.FAVORITES) {
            com.slogan.tv.app.ui.category.CategoryScreen(
                title = "收藏",
                onNavigate = { route -> navController.navigate(route) },
                viewModel = appViewModel,
                onEntryClick = openDetail,
                emptyHint = "收藏功能即将推出（需持久化存储，v1 未含）",
            )
        }
        composable(Routes.SEARCH) {
            com.slogan.tv.app.ui.search.SearchScreen(
                onNavigate = { route -> navController.navigate(route) },
                viewModel = appViewModel,
                onEntryClick = openDetail,
            )
        }
        composable(Routes.FILES) {
            com.slogan.tv.app.ui.files.FileBrowserScreen(
                onNavigate = { route -> navController.navigate(route) },
            )
        }
        composable(Routes.SETTINGS) {
            com.slogan.tv.app.ui.settings.SettingsScreen(
                onNavigate = { route -> navController.navigate(route) },
            )
        }
        composable(Routes.DETAIL) { backStackEntry ->
            com.slogan.tv.app.ui.detail.DetailScreen(
                entryId = backStackEntry.arguments?.getString("entryId") ?: "",
                viewModel = appViewModel,
                onPlay = { path -> navController.navigate(Routes.player(path)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.PLAYER) { backStackEntry ->
            // 播放页用独立经典 Activity 承载（A55/API28 Compose 内 SurfaceView 黑屏）；
            // 此 composable 只做跳板：启动后立即返回上一页
            val url = backStackEntry.arguments?.getString("url") ?: ""
            val context = androidx.compose.ui.platform.LocalContext.current
            androidx.compose.runtime.LaunchedEffect(url) {
                context.startActivity(
                    android.content.Intent(context, com.slogan.tv.app.PlayerActivity::class.java)
                        .putExtra(com.slogan.tv.app.PlayerActivity.EXTRA_URL, url),
                )
                navController.popBackStack()
            }
        }
    }
}
