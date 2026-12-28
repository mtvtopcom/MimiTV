package com.mimitv.data.source

import android.content.Context
import android.content.SharedPreferences

/**
 * 当前内容源偏好存储
 * 启动时读取上次选择，切换源时立即写回
 */
class SourcePreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * 读取当前内容源（默认示例源）
     */
    fun getCurrentSource(): ContentSource =
        ContentSource.fromId(prefs.getString(KEY_CURRENT_SOURCE, null))

    /**
     * 保存当前内容源
     * @param source 用户选中的源
     */
    fun setCurrentSource(source: ContentSource) {
        prefs.edit().putString(KEY_CURRENT_SOURCE, source.id).apply()
    }

    companion object {
        private const val PREFS_NAME = "mimitv_source"
        private const val KEY_CURRENT_SOURCE = "current_source"
    }
}
