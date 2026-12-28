package com.mimitv.data.scraper

import android.content.Context

/**
 * 数据源抓取器注册表（文件夹源 + 代码内置源 + 私有扩展源）。
 *
 * 加载优先级（同 id 后加载覆盖先加载）：
 * 1. [ExampleSourceScraper] — 硬编码示例源
 * 2. [SourceFolderLoader] — assets/sources/ 下的 JSON 配置源
 * 3. [PrivateSourceIntegration] — 反射加载的私有代码源
 */
internal object BuiltInSourceScrapers {

    private val codeScrapers: List<SourceScraper> = listOf(ExampleSourceScraper)

    @Volatile
    private var folderScrapers: List<SourceScraper> = emptyList()

    /**
     * 初始化文件夹源加载（需在 Application.onCreate 中调用）。
     *
     * @param context 任意 Context
     */
    fun initFolderSources(context: Context) {
        folderScrapers = SourceFolderLoader.loadFromAssets(context)
    }

    /**
     * 获取全部抓取器。
     *
     * 同 id 的抓取器后者覆盖前者，便于私有模块替换公开默认实现。
     */
    fun all(): List<SourceScraper> =
        (codeScrapers + folderScrapers + PrivateSourceIntegration.loadScrapers())
            .associateBy { it.source.id }
            .values
            .toList()
}
