package com.mimitv.ui

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mimitv.ui.detail.DetailScreen
import com.mimitv.ui.home.HomeScreen
import com.mimitv.ui.player.PlayerScreen
import com.mimitv.ui.settings.PasswordLockScreen
import com.mimitv.ui.settings.SettingsScreen
import com.mimitv.ui.settings.isPasswordEnabled
import com.mimitv.ui.theme.MimiTvTheme

/**
 * 导航路由常量
 */
object Routes {
    const val HOME = "home"
    const val DETAIL = "detail/{archiveId}"
    const val PLAYER = "player/{archiveId}/{startIndex}"
    const val SETTINGS = "settings"

    fun detail(archiveId: String) = "detail/$archiveId"

    /**
     * 播放器路由
     * @param archiveId 文章归档ID（播放器据此读取该文章的全部视频）
     * @param startIndex 起始播放的视频序号（从 0 开始）
     */
    fun player(archiveId: String, startIndex: Int) = "player/$archiveId/$startIndex"
}

/**
 * MimiTV 应用主入口
 * 管理导航、页面跳转和密码锁屏
 */
@Composable
fun MimiTvApp() {
    MimiTvTheme {
        val context = LocalContext.current
        var isUnlocked by remember { mutableStateOf(!isPasswordEnabled(context)) }

        if (!isUnlocked) {
            PasswordLockScreen(onUnlocked = { isUnlocked = true })
        } else {
            MainNavigation()
        }
    }
}

/**
 * 主导航图
 */
@Composable
private fun MainNavigation() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        // 首页：文章列表
        composable(Routes.HOME) {
            HomeScreen(
                onArticleClick = { archiveId ->
                    navController.navigate(Routes.detail(archiveId))
                },
                onSettingsClick = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        // 详情页：图片和视频
        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("archiveId") { type = NavType.StringType })
        ) { backStackEntry ->
            val archiveId = backStackEntry.arguments?.getString("archiveId") ?: return@composable

            DetailScreen(
                archiveId = archiveId,
                onPlayVideo = { videoIndex ->
                    navController.navigate(Routes.player(archiveId, videoIndex))
                },
                onBack = { navController.popBackStack() }
            )
        }

        // 播放器页面
        composable(
            route = Routes.PLAYER,
            arguments = listOf(
                navArgument("archiveId") { type = NavType.StringType },
                navArgument("startIndex") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val archiveId = backStackEntry.arguments?.getString("archiveId") ?: return@composable
            val startIndex = backStackEntry.arguments?.getInt("startIndex") ?: 0

            PlayerScreen(
                archiveId = archiveId,
                startIndex = startIndex,
                onBack = { navController.popBackStack() }
            )
        }

        // 设置页面
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
