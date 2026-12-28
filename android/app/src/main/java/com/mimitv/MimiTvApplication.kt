package com.mimitv

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.util.DebugLogger
import com.mimitv.data.db.MimiTvDatabase
import com.mimitv.data.scraper.ContentScraperHub
import com.mimitv.data.scraper.DecryptInterceptor
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * MimiTV Application
 * 配置全局 Coil ImageLoader，注入图片解密拦截器
 * 初始化本地缓存数据库、内容源偏好与各站点爬虫
 */
class MimiTvApplication : Application(), ImageLoaderFactory {

    /** 本地缓存数据库实例 */
    val database: MimiTvDatabase by lazy { MimiTvDatabase.getInstance(this) }

    override fun onCreate() {
        super.onCreate()
        ContentScraperHub.init(this)
        clearLegacyImageCache()
    }

    /**
     * 构建全局图片加载器
     * - 解密拦截器还原源站加密图片
     * - 磁盘缓存命中后不再按服务端 max-age（300 秒）重新校验，冷启动即可直接显示历史图片
     * - 磁盘缓存容量放宽到 [IMAGE_CACHE_MAX_BYTES]，足够容纳全部历史数据的图片
     * - 仅输出 WARN 及以上级别的图片加载日志，便于排查加载失败
     */
    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(DecryptInterceptor())
            .connectTimeout(IMAGE_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(IMAGE_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve(IMAGE_CACHE_DIR))
                    .maxSizeBytes(IMAGE_CACHE_MAX_BYTES)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .logger(DebugLogger(Log.WARN))
            .build()
    }

    /**
     * 清理旧版图片缓存目录
     * 旧缓存可能含有解密失败时写入的无效数据，且新版缓存目录与其不同，旧目录不会再被使用
     */
    private fun clearLegacyImageCache() {
        val legacyDir = cacheDir.resolve(LEGACY_IMAGE_CACHE_DIR)
        if (!legacyDir.exists()) return
        thread(name = "clear-legacy-image-cache") {
            val deleted = legacyDir.deleteRecursively()
            Log.i(TAG, "已清理旧版图片缓存: $deleted")
        }
    }

    companion object {
        private const val TAG = "MimiTvApplication"

        /** 图片磁盘缓存目录（新版，启用无效数据防护与更大容量） */
        private const val IMAGE_CACHE_DIR = "image_cache_v2"

        /** 旧版图片磁盘缓存目录（Coil 默认目录） */
        private const val LEGACY_IMAGE_CACHE_DIR = "image_cache"

        /** 图片磁盘缓存容量上限：512 MB */
        private const val IMAGE_CACHE_MAX_BYTES = 512L * 1024 * 1024

        /** 图片请求连接超时（秒） */
        private const val IMAGE_CONNECT_TIMEOUT_SECONDS = 15L

        /** 图片请求读取超时（秒） */
        private const val IMAGE_READ_TIMEOUT_SECONDS = 30L

        /** 获取数据库实例（通过 Application Context） */
        fun getDatabase(context: android.content.Context): MimiTvDatabase {
            return (context.applicationContext as MimiTvApplication).database
        }
    }
}
