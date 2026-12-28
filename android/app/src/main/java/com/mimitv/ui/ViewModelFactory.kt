package com.mimitv.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mimitv.MimiTvApplication
import com.mimitv.data.repository.ArticleRepository
import com.mimitv.ui.detail.DetailViewModel
import com.mimitv.ui.home.HomeViewModel
import com.mimitv.ui.player.PlayerViewModel

/**
 * ViewModel 工厂
 * 为需要数据库依赖的 ViewModel 注入共享的 ArticleRepository 单例
 */
class ViewModelFactory(application: Application) : ViewModelProvider.Factory {

    private val repository: ArticleRepository = ArticleRepository.getInstance(application)

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) ->
                HomeViewModel(repository) as T
            modelClass.isAssignableFrom(DetailViewModel::class.java) ->
                DetailViewModel(repository) as T
            modelClass.isAssignableFrom(PlayerViewModel::class.java) ->
                PlayerViewModel(repository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
