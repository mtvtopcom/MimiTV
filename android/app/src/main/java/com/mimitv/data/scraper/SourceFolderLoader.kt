package com.mimitv.data.scraper

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VIDEO_TYPE_MP4
import com.mimitv.data.source.ContentSource

/**
 * 数据源文件夹加载器。
 *
 * 扫描 `assets/sources/` 下每个子文件夹中的 `source.json`，
 * 解析为 [SourceScraper] 实例列表，供 [BuiltInSourceScrapers] 合并注册。
 *
 * 文件夹结构：
 * ```
 * assets/sources/
 * ├── mysite/source.json     ← 你的站点
 * └── ...
 * ```
 *
 * 仓库中下划线开头的文件夹（如 `sources/_example`）只作模板，不会打包。
 */
internal object SourceFolderLoader {

    private const val TAG = "SourceFolderLoader"
    private const val SOURCES_DIR = "sources"
    private const val CONFIG_FILE = "source.json"

    private val gson = Gson()

    /**
     * 扫描 assets/sources/ 并加载全部有效数据源。
     *
     * @param context 任意 Context
     * @return 成功解析的 [SourceScraper] 列表（跳过无效配置）
     */
    fun loadFromAssets(context: Context): List<SourceScraper> {
        val assetManager = context.assets
        val folders = runCatching {
            assetManager.list(SOURCES_DIR)
        }.getOrNull()

        if (folders.isNullOrEmpty()) {
            Log.i(TAG, "未检测到 assets/$SOURCES_DIR 目录或目录为空")
            return emptyList()
        }

        return folders.mapNotNull { folderName ->
            loadSingleSource(context, folderName)
        }
    }

    /**
     * 加载单个源文件夹。
     *
     * @param context 任意 Context
     * @param folderName 文件夹名（如 `mysite`）
     * @return 解析成功的 [SourceScraper]；配置无效时返回 null
     */
    private fun loadSingleSource(context: Context, folderName: String): SourceScraper? {
        val configPath = "$SOURCES_DIR/$folderName/$CONFIG_FILE"
        val json = runCatching {
            context.assets.open(configPath).bufferedReader().use { it.readText() }
        }.getOrNull()

        if (json.isNullOrBlank()) {
            Log.w(TAG, "[$folderName] 未找到或无法读取 $CONFIG_FILE，跳过")
            return null
        }

        return parseSource(folderName, json)
    }

    /**
     * 将 source.json 文本解析为抓取器（不依赖 Android Context，可单测）。
     *
     * @param folderName 文件夹名，仅用于日志
     * @param json source.json 文本
     * @return 解析成功的 [SourceScraper]；配置无效时返回 null
     */
    internal fun parseSource(folderName: String, json: String): SourceScraper? {
        val config = runCatching {
            gson.fromJson(json, SourceJsonConfig::class.java)
        }.onFailure { error ->
            Log.e(TAG, "[$folderName] source.json 解析失败", error)
        }.getOrNull() ?: return null

        return buildScraper(folderName, config)
    }

    /**
     * 将 JSON 配置转换为 [SourceScraper]。
     *
     * 如果 `customScraper` 非空，优先尝试反射加载自定义类；否则构建模板抓取器。
     */
    private fun buildScraper(folderName: String, config: SourceJsonConfig): SourceScraper? {
        val id = config.id?.trim()
        if (id.isNullOrBlank()) {
            Log.w(TAG, "[$folderName] source.json 缺少 id 字段，跳过")
            return null
        }
        if (id == ContentSource.EXAMPLE.id) {
            Log.w(TAG, "[$folderName] id \"$id\" 为内置示例源保留，请改用其他 id，跳过")
            return null
        }
        val displayName = config.displayName?.trim()
        if (displayName.isNullOrBlank()) {
            Log.w(TAG, "[$folderName] source.json 缺少 displayName 字段，跳过")
            return null
        }
        val baseUrl = config.baseUrl?.trim()?.trimEnd('/')
        if (baseUrl.isNullOrBlank()) {
            Log.w(TAG, "[$folderName] source.json 缺少 baseUrl 字段，跳过")
            return null
        }

        val customClass = config.customScraper?.trim().orEmpty()
        if (customClass.isNotBlank()) {
            return loadCustomScraper(folderName, customClass)
        }

        return buildTemplateScraper(folderName, id, displayName, baseUrl, config)
    }

    /**
     * 反射加载自定义抓取器类。
     *
     * 约定自定义类必须实现 [SourceScraper] 接口，可以是 Kotlin object 或普通类。
     */
    private fun loadCustomScraper(folderName: String, className: String): SourceScraper? {
        return runCatching {
            val clazz = Class.forName(className)
            val instance = clazz.declaredFields
                .firstOrNull { it.name == "INSTANCE" }
                ?.let { field ->
                    field.isAccessible = true
                    field.get(null)
                }
                ?: clazz.getDeclaredConstructor().newInstance()
            when (instance) {
                is SourceScraper -> instance
                else -> {
                    Log.w(TAG, "[$folderName] 自定义类 $className 未实现 SourceScraper 接口")
                    null
                }
            }
        }.onFailure { error ->
            if (error is ClassNotFoundException) {
                Log.w(TAG, "[$folderName] 自定义类 $className 未找到，跳过")
            } else {
                Log.e(TAG, "[$folderName] 加载自定义抓取器失败: $className", error)
            }
        }.getOrNull()
    }

    /**
     * 根据 JSON 配置构建模板抓取器。
     */
    private fun buildTemplateScraper(
        folderName: String,
        id: String,
        displayName: String,
        baseUrl: String,
        config: SourceJsonConfig
    ): SourceScraper? {
        val paths = config.paths
        if (paths == null) {
            Log.w(TAG, "[$folderName] source.json 缺少 paths 配置，跳过")
            return null
        }

        val relativePathTemplate = paths.relativePathTemplate?.trim()
        if (relativePathTemplate.isNullOrBlank()) {
            Log.w(TAG, "[$folderName] source.json 缺少 paths.relativePathTemplate，跳过")
            return null
        }
        val listPathPattern = paths.listPathPattern?.trim()
        if (listPathPattern.isNullOrBlank()) {
            Log.w(TAG, "[$folderName] source.json 缺少 paths.listPathPattern，跳过")
            return null
        }
        val detailPathPattern = paths.detailPathPattern?.trim()
        if (detailPathPattern.isNullOrBlank()) {
            Log.w(TAG, "[$folderName] source.json 缺少 paths.detailPathPattern，跳过")
            return null
        }
        val archiveIdPattern = paths.archiveIdRegex?.trim()
        if (archiveIdPattern.isNullOrBlank()) {
            Log.w(TAG, "[$folderName] source.json 缺少 paths.archiveIdRegex，跳过")
            return null
        }

        val detailPathTemplate = paths.detailPathTemplate?.trim()?.ifBlank { null }
            ?: relativePathTemplate

        val archiveIdRegex = runCatching { Regex(archiveIdPattern) }.getOrElse {
            Log.e(TAG, "[$folderName] archiveIdRegex 不是合法正则: $archiveIdPattern")
            return null
        }
        val categoryPathRegex = paths.categoryPathRegex?.trim()?.takeIf { it.isNotBlank() }
            ?.let { pattern ->
                runCatching { Regex(pattern) }.getOrElse {
                    Log.e(TAG, "[$folderName] categoryPathRegex 不是合法正则: $pattern")
                    return null
                }
            }

        val source = ContentSource.create(
            id = id,
            displayName = displayName,
            hasCategoryPages = config.hasCategoryPages ?: false,
            relativePathTemplate = relativePathTemplate,
            detailPathTemplate = detailPathTemplate
        )

        val sels = config.selectors ?: SourceSelectorsJson()
        val opts = config.options ?: SourceOptionsJson()

        val defaultVideoType = when (opts.defaultVideoType?.trim()?.lowercase()) {
            VIDEO_TYPE_MP4 -> VIDEO_TYPE_MP4
            else -> VIDEO_TYPE_HLS
        }

        val definition = TemplateSourceDefinition(
            source = source,
            baseUrl = baseUrl,
            listPathBuilder = buildListPathBuilder(listPathPattern),
            detailPathBuilder = buildDetailPathBuilder(detailPathPattern),
            archiveIdRegex = archiveIdRegex,
            selectors = TemplateSourceSelectors(
                listCardSelector = sels.listCardSelector.orDefault(".video-list .video-card"),
                listCardLinkSelector = sels.listCardLinkSelector.orDefault("a[href]"),
                listCardTitleSelector = sels.listCardTitleSelector.orDefault(".video-title"),
                listCardCoverSelector = sels.listCardCoverSelector.orDefault("img"),
                listCardCoverAttr = sels.listCardCoverAttr.orDefault("src"),
                listCardCategorySelector = sels.listCardCategorySelector.orEmpty(),
                navigationLinkSelector = sels.navigationLinkSelector.orEmpty(),
                paginationLinkSelector = sels.paginationLinkSelector.orDefault("a[href]"),
                detailImageSelector = sels.detailImageSelector.orEmpty(),
                detailImageAttr = sels.detailImageAttr.orDefault("src"),
                detailVideoSelector = sels.detailVideoSelector.orDefault("video[src], video source[src]"),
                detailVideoAttr = sels.detailVideoAttr.orDefault("src"),
                detailVideoTypeAttr = sels.detailVideoTypeAttr.orDefault("type"),
                detailDescriptionSelector = sels.detailDescriptionSelector.orEmpty(),
                detailCategorySelector = sels.detailCategorySelector.orEmpty()
            ),
            categoryPathRegex = categoryPathRegex,
            defaultVideoType = defaultVideoType,
            connectTimeoutMs = opts.connectTimeoutMs ?: 10_000,
            userAgent = opts.userAgent?.trim()?.ifBlank { null }
                ?: "Mozilla/5.0 (Linux; Android 11; MiTV-MFTR0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        )

        Log.i(TAG, "[$folderName] 成功加载源: id=$id, displayName=$displayName")
        return TemplateSourceScraper(definition)
    }

    /**
     * 构建列表页路径生成器。
     *
     * 模板占位符：`{page}` → 页码，`{category}` → 分类路径（无前缀斜杠）。
     * 示例：`/list?page={page}` → `/list?page=2`
     * 示例：`{category}?page={page}` → `/cat/movie?page=2`
     */
    private fun buildListPathBuilder(pattern: String): (Int, String) -> String = { page, categoryPath ->
        val base = if (categoryPath.isBlank()) {
            pattern.replace("{category}", "")
        } else {
            pattern.replace("{category}", categoryPath)
        }
        base.replace("{page}", page.toString())
    }

    /**
     * 构建详情页路径生成器。
     *
     * 模板占位符：`{id}` → 文章 ID。
     * 示例：`/detail/{id}` → `/detail/abc123`
     */
    private fun buildDetailPathBuilder(pattern: String): (String) -> String = { archiveId ->
        pattern.replace("{id}", archiveId)
    }

    private fun String?.orDefault(default: String): String =
        this?.trim()?.ifBlank { null } ?: default

    private fun String?.orEmpty(): String =
        this?.trim() ?: ""
}

/**
 * source.json 顶层结构（Gson 反序列化目标）。
 */
internal data class SourceJsonConfig(
    val id: String? = null,
    val displayName: String? = null,
    val baseUrl: String? = null,
    val hasCategoryPages: Boolean? = null,
    val paths: SourcePathsJson? = null,
    val selectors: SourceSelectorsJson? = null,
    val options: SourceOptionsJson? = null,
    val customScraper: String? = null
)

/**
 * source.json 中的路径配置。
 */
internal data class SourcePathsJson(
    val relativePathTemplate: String? = null,
    val detailPathTemplate: String? = null,
    val listPathPattern: String? = null,
    val detailPathPattern: String? = null,
    val archiveIdRegex: String? = null,
    val categoryPathRegex: String? = null
)

/**
 * source.json 中的 CSS 选择器配置。
 */
internal data class SourceSelectorsJson(
    val listCardSelector: String? = null,
    val listCardLinkSelector: String? = null,
    val listCardTitleSelector: String? = null,
    val listCardCoverSelector: String? = null,
    val listCardCoverAttr: String? = null,
    val listCardCategorySelector: String? = null,
    val navigationLinkSelector: String? = null,
    val paginationLinkSelector: String? = null,
    val detailImageSelector: String? = null,
    val detailImageAttr: String? = null,
    val detailVideoSelector: String? = null,
    val detailVideoAttr: String? = null,
    val detailVideoTypeAttr: String? = null,
    val detailDescriptionSelector: String? = null,
    val detailCategorySelector: String? = null
)

/**
 * source.json 中的可选配置项。
 */
internal data class SourceOptionsJson(
    val defaultVideoType: String? = null,
    val connectTimeoutMs: Int? = null,
    val userAgent: String? = null
)
