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
    const val PLAYER = "player/{entryId}"

    fun detail(entryId: String) = "detail/$entryId"
    fun player(entryId: String) = "player/$entryId"
}

@Composable
fun AppNav() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            com.slogan.tv.app.ui.home.HomeScreen(
                onNavigate = { route -> navController.navigate(route) },
            )
        }
        composable(Routes.MOVIES) {
            // TODO: CategoryScreen
        }
        composable(Routes.SERIES) {
            // TODO: CategoryScreen
        }
        composable(Routes.FAVORITES) {
            // TODO: CategoryScreen
        }
        composable(Routes.SEARCH) {
            // TODO: SearchScreen
        }
        composable(Routes.FILES) {
            // TODO: FileBrowserScreen
        }
        composable(Routes.SETTINGS) {
            // TODO: SettingsScreen
        }
        composable(Routes.DETAIL) { backStackEntry ->
            // TODO: DetailScreen(entryId = backStackEntry.arguments?.getString("entryId"))
        }
        composable(Routes.PLAYER) { backStackEntry ->
            // TODO: PlayerScreen(entryId = backStackEntry.arguments?.getString("entryId"))
        }
    }
}
