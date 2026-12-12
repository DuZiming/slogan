package com.slogan.tv.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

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

    fun detail(entryId: String) = "detail/$entryId"
    fun player(url: String) = "player?url=$url"
}

@Composable
fun AppNav() {
    val navController = rememberNavController()
    val appViewModel: com.slogan.tv.app.AppViewModel = androidx.lifecycle.viewmodel.compose.viewModel()

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            com.slogan.tv.app.ui.home.HomeScreen(
                onNavigate = { route -> navController.navigate(route) },
                onEntryClick = { entry ->
                    val url = when (entry) {
                        is com.slogan.tv.library.model.LibraryEntry.Movie -> entry.file.path
                        is com.slogan.tv.library.model.LibraryEntry.Series ->
                            entry.seasons.values.firstOrNull()?.firstOrNull()?.file?.path ?: ""
                        is com.slogan.tv.library.model.LibraryEntry.Episode -> entry.file.path
                    }
                    // 测试：直接跳播放页（绕过详情页）
                    navController.navigate("player?url=$url")
                },
                viewModel = appViewModel,
            )
        }
        composable(Routes.MOVIES) {
            com.slogan.tv.app.ui.category.CategoryScreen(
                title = "电影",
                onNavigate = { route -> navController.navigate(route) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.SERIES) {
            com.slogan.tv.app.ui.category.CategoryScreen(
                title = "剧集",
                onNavigate = { route -> navController.navigate(route) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.FAVORITES) {
            com.slogan.tv.app.ui.category.CategoryScreen(
                title = "收藏",
                onNavigate = { route -> navController.navigate(route) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.SEARCH) {
            com.slogan.tv.app.ui.search.SearchScreen(
                onNavigate = { route -> navController.navigate(route) },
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
                onPlay = { entryId -> navController.navigate(Routes.player(entryId)) },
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
