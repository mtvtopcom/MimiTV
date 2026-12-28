package com.mimitv.data.scraper

import android.util.Log

/**
 * 私有数据源提供器接口。
 *
 * 私有模块实现该接口并在类路径中提供
 * `com.mimitv.private_sources.PrivateSourceScraperProviderImpl` 即可被自动加载。
 */
interface PrivateSourceScraperProvider {
    /** 返回私有源抓取器列表。 */
    fun provideScrapers(): List<SourceScraper>
}

/**
 * 私有数据源集成入口（反射加载）。
 */
internal object PrivateSourceIntegration {

    private const val TAG = "PrivateSourceIntegration"
    private const val PROVIDER_CLASS_NAME = "com.mimitv.private_sources.PrivateSourceScraperProviderImpl"

    @Volatile
    private var cachedScrapers: List<SourceScraper>? = null

    /**
     * 加载私有源抓取器。
     *
     * - 未提供私有模块时返回空列表
     * - 提供器异常时返回空列表并记录日志
     */
    fun loadScrapers(): List<SourceScraper> {
        cachedScrapers?.let { return it }
        val loaded = runCatching {
            val providerClass = Class.forName(PROVIDER_CLASS_NAME)
            val provider = providerClass.declaredFields
                .firstOrNull { field -> field.name == "INSTANCE" }
                ?.let { field ->
                    field.isAccessible = true
                    field.get(null)
                }
                ?: providerClass.getDeclaredConstructor().newInstance()
            when (provider) {
                is PrivateSourceScraperProvider -> provider.provideScrapers()
                else -> {
                    Log.w(TAG, "私有源提供器未实现接口: $PROVIDER_CLASS_NAME")
                    emptyList()
                }
            }
        }.onFailure { error ->
            if (error is ClassNotFoundException) {
                Log.i(TAG, "未检测到私有源模块，使用公开示例源")
            } else {
                Log.e(TAG, "加载私有源模块失败", error)
            }
        }.getOrDefault(emptyList())

        cachedScrapers = loaded
        return loaded
    }
}
