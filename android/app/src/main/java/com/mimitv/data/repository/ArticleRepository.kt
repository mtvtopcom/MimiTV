package com.mimitv.data.repository

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.mimitv.MimiTvApplication
import com.mimitv.data.db.CachedArticleDao
import com.mimitv.data.db.CachedArticleEntity
import com.mimitv.data.db.SourceCategoryDao
import com.mimitv.data.db.SourceCategoryEntity
import com.mimitv.data.model.ArticleDetail
import com.mimitv.data.model.ArticleListItem
import com.mimitv.data.model.PaginatedResponse
import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VideoSource
import com.mimitv.data.model.VideoSourceCodec
import com.mimitv.data.scraper.ContentScraperHub
import com.mimitv.data.scraper.ScrapedArticle
import com.mimitv.data.scraper.ScrapedCategory
import com.mimitv.data.scraper.ScrapedDetail
import com.mimitv.data.scraper.ScrapedPage
import com.mimitv.data.source.ContentSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 文章数据仓库 — 纯爬虫模式 + 本地 SQLite 缓存（按内容源隔离）
 *
 * 核心逻辑：
 * 1. 进入 App 先读取当前源本地缓存中的历史列表数据立即展示（[getCachedArticles]）
 * 2. 后台爬取当前源列表页，列表页抓取完成即返回，不等待详情缓存
 * 3. 将相对路径与本地缓存对比，未缓存的在后台爬取详情页并写入缓存
 * 4. 二级分类：源站提供分类列表页的源（[ContentSource.hasCategoryPages]）使用缓存的源站导航，
 *    每次进入某个分类才向源站抓取该分类（列表与新文章详情），不会一次抓取全部分类；其他源直接从当前源缓存数据库查询
 *
 * @param cachedArticleDao 文章缓存
 * @param sourceCategoryDao 二级分类导航缓存
 * @param fetchListPage 抓取当前源列表页（页码，分类列表页路径；空串为「全部」）
 * @param fetchDetail 抓取当前源详情页（文章 ID）
 * @param fetchVideoSources 重新抓取当前源文章的全部视频链接（文章 ID）；失败或页面没有视频时为 null
 */
class ArticleRepository(
    private val cachedArticleDao: CachedArticleDao,
    private val sourceCategoryDao: SourceCategoryDao,
    private val fetchListPage: suspend (page: Int, categoryPath: String) -> ScrapedPage? =
        { page, categoryPath -> ContentScraperHub.fetchListPage(page, categoryPath) },
    private val fetchDetail: suspend (archiveId: String) -> ScrapedDetail? =
        { archiveId -> ContentScraperHub.fetchDetail(archiveId) },
    private val fetchVideoSources: suspend (archiveId: String) -> List<VideoSource>? =
        { archiveId -> ContentScraperHub.refreshVideoSources(archiveId) }
) {

    companion object {
        private const val TAG = "ArticleRepository"

        /** 进入首页时先展示的本地历史文章最大条数 */
        private const val HISTORY_LIMIT = 100

        @Volatile
        private var INSTANCE: ArticleRepository? = null

        /**
         * 获取 Repository 单例（HomeViewModel / DetailViewModel 共享同一实例，
         * 保证内存中的 articleBaseCache 一致）
         */
        fun getInstance(context: Context): ArticleRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val database = MimiTvApplication.getDatabase(context)
                    ArticleRepository(database.cachedArticleDao(), database.sourceCategoryDao())
                        .also { INSTANCE = it }
                }
            }
        }
    }

    private val gson = Gson()

    /** 各列表的源站总页数（键为分类名，空串表示「全部」；仅当前源） */
    private val totalPagesByCategory = mutableMapOf<String, Int>()

    /** 列表页缓存（键见 [pageCacheKey]），切换源时清空 */
    private val pageCache = mutableMapOf<String, List<ArticleListItem>>()

    /** 列表页基础信息缓存（archiveId → ScrapedArticle），切换源时清空 */
    private val articleBaseCache = mutableMapOf<String, ScrapedArticle>()

    /** 后台缓存详情使用的协程作用域；切换列表（分类）或内容源时整体取消并重建 */
    private var cacheScope = newCacheScope()

    /** 当前后台缓存任务所属的列表（分类名，空串表示「全部」） */
    private var cacheListKey = ""

    /** 串行化后台详情缓存任务 */
    private val cacheMutex = Mutex()

    private val _cacheRevision = MutableStateFlow(0)

    /** 本地缓存写入版本号：每写入一篇文章递增一次 */
    val cacheRevision: StateFlow<Int> = _cacheRevision.asStateFlow()

    /** 当前内容源 */
    fun currentSource(): ContentSource = ContentScraperHub.currentSource()

    /** 当前可选内容源列表（公开源 + 私有扩展源） */
    fun availableSources(): List<ContentSource> = ContentScraperHub.availableSources()

    /**
     * 切换内容源：持久化选择、清空内存页缓存，并递增 cacheRevision 促使 UI 刷新分类/条数
     * @param source 目标源
     */
    fun switchSource(source: ContentSource) {
        if (source == currentSource()) return
        ContentScraperHub.setSource(source)
        clearMemoryCaches()
        resetCacheScope(listKey = "")
        _cacheRevision.update { it + 1 }
        Log.i(TAG, "已切换内容源: ${source.displayName}")
    }

    /** 清空仅属于当前会话的内存缓存（不删数据库） */
    private fun clearMemoryCaches() {
        pageCache.clear()
        articleBaseCache.clear()
        totalPagesByCategory.clear()
    }

    /** 当前源的二级分类是否直接向源站按分类抓取（见 [ContentSource.hasCategoryPages]） */
    fun hasCategoryPages(): Boolean = currentSource().hasCategoryPages

    /**
     * 当前源本地缓存条数
     */
    suspend fun getCacheCount(): Int =
        cachedArticleDao.getCacheCount(currentSource().id)

    /**
     * 读取当前源本地缓存中的历史文章
     * @param category 二级分类名称，空串表示不限分类（取最近缓存的文章）
     * @return 历史文章列表项，无缓存时为空列表
     */
    suspend fun getCachedArticles(category: String = ""): List<ArticleListItem> {
        val sourceId = currentSource().id
        val entities = if (category.isBlank()) {
            cachedArticleDao.findRecent(sourceId, HISTORY_LIMIT)
        } else {
            cachedArticleDao.findByCategory(sourceId, category).take(HISTORY_LIMIT)
        }
        return entities.mapIndexed { index, entity ->
            entityToListItem(entity, seqId = index + 1)
        }
    }

    /**
     * 获取文章分页列表（实时爬取 + 本地缓存加速）
     *
     * 源站提供分类列表页的源（[ContentSource.hasCategoryPages]）按 [category] 向源站抓取对应分类的列表页；
     * 其他源抓取同一份列表，再按 [category] 在结果中筛选
     *
     * @param page 页码（1 起始）
     * @param pageSize 每页数量
     * @param category 二级分类名称，空串表示「全部」
     * @param keyword 搜索关键词（暂不支持）
     * @param forceRefresh 为 true 时忽略内存中的列表页缓存
     */
    suspend fun getArticles(
        page: Int = 1,
        pageSize: Int = 20,
        category: String = "",
        keyword: String = "",
        forceRefresh: Boolean = false
    ): Result<PaginatedResponse> {
        val source = currentSource()
        val cacheKey = pageCacheKey(category, page)
        if (!forceRefresh) {
            pageCache[cacheKey]?.let { cached ->
                val filtered = filterByCategory(source, cached, category)
                return Result.success(buildResponse(page, pageSize, filtered, totalPagesOf(category)))
            }
        }

        return try {
            // 进入另一个分类：先取消上一个分类尚未完成的详情缓存，避免与新分类的列表请求争抢请求通道
            val listKey = cacheListKeyOf(source, category)
            if (listKey != cacheListKey) resetCacheScope(listKey)

            val categoryPath = resolveCategoryPath(source, category)
                ?: return Result.failure(Exception("暂未获取到「$category」的分类入口，请稍后重试"))
            val scrapedPage = fetchListPage(page, categoryPath)
                ?: return Result.failure(Exception("网络请求失败，请检查网络后重试"))
            if (currentSource() != source) {
                return Result.failure(Exception("内容源已切换，丢弃${source.displayName}的列表结果"))
            }

            saveNavigation(source, scrapedPage.categories)
            totalPagesByCategory[category] = scrapedPage.totalPages

            val seqBase = (page - 1) * scrapedPage.articles.size
            val items = scrapedPage.articles.mapIndexed { index, article ->
                articleBaseCache[article.archiveId] = article
                article.toListItem(seqId = seqBase + index + 1)
            }

            pageCache[cacheKey] = items
            scheduleDetailCaching(scrapedPage.articles)

            val filtered = filterByCategory(source, items, category)
            Result.success(buildResponse(page, pageSize, filtered, scrapedPage.totalPages))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 解析二级分类对应的源站列表页路径
     * @param source 内容源
     * @param category 二级分类名称，空串表示「全部」
     * @return 「全部」或源站没有分类列表页时为空串；分类名称不在已缓存的导航里时为 null
     */
    private suspend fun resolveCategoryPath(source: ContentSource, category: String): String? {
        if (category.isBlank() || !source.hasCategoryPages) return ""
        return sourceCategoryDao.findPathByName(source.id, category)
    }

    /**
     * 保存源站导航里的二级分类；与已缓存的一致时不写库，变化时整体替换并通知界面刷新分类栏
     * 抓取不到导航（空列表）时保留已缓存的导航
     * @param source 内容源
     * @param categories 本次列表页解析出的导航
     */
    private suspend fun saveNavigation(source: ContentSource, categories: List<ScrapedCategory>) {
        if (categories.isEmpty()) return
        val cached = sourceCategoryDao.findBySource(source.id).map { it.path to it.name }
        if (cached == categories.map { it.path to it.name }) return

        val now = System.currentTimeMillis()
        sourceCategoryDao.replaceAll(
            source.id,
            categories.mapIndexed { index, category ->
                SourceCategoryEntity(
                    source = source.id,
                    path = category.path,
                    name = category.name,
                    sortOrder = index,
                    cachedAt = now
                )
            }
        )
        _cacheRevision.update { it + 1 }
        Log.i(TAG, "已更新 ${source.id} 二级分类导航: ${categories.size} 个")
    }

    /**
     * 在后台缓存当前列表中尚未入库的文章详情（任务归属 [cacheListKey] 对应的作用域，切换列表时被取消）
     * @param articles 列表页解析出的文章
     */
    private fun scheduleDetailCaching(articles: List<ScrapedArticle>) {
        val sourceId = currentSource().id
        cacheScope.launch {
            cacheMutex.withLock { cacheNewArticleDetails(sourceId, articles) }
        }
    }

    /**
     * 后台详情缓存任务所属列表的键
     * 源站按分类提供列表页时每个分类是独立列表；其他源只有一份列表，不随分类变化
     * @param source 内容源
     * @param category 二级分类名称，空串表示「全部」
     */
    private fun cacheListKeyOf(source: ContentSource, category: String): String =
        if (source.hasCategoryPages) category else ""

    /**
     * 取消现有后台缓存任务并重建作用域
     * @param listKey 新作用域所属的列表
     */
    private fun resetCacheScope(listKey: String) {
        cacheScope.cancel()
        cacheScope = newCacheScope()
        cacheListKey = listKey
    }

    private fun newCacheScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 批量缓存新文章的详情数据（写入时校验源未切换，避免串源）
     * @param sourceId 调度任务时的源标识
     * @param articles 列表页文章
     */
    private suspend fun cacheNewArticleDetails(sourceId: String, articles: List<ScrapedArticle>) {
        if (articles.isEmpty()) return
        if (currentSource().id != sourceId) {
            Log.d(TAG, "内容源已切换，取消旧源详情缓存任务: $sourceId")
            return
        }

        val source = ContentSource.fromId(sourceId)
        val pathMap = articles.associateBy { source.relativePath(it.archiveId) }
        val allPaths = pathMap.keys.toList()
        val completePaths = cachedArticleDao.findPathsWithVideos(sourceId, allPaths).toSet()
        val newPaths = allPaths.filter { it !in completePaths }

        if (newPaths.isEmpty()) {
            Log.d(TAG, "所有 ${articles.size} 篇文章均已缓存 ($sourceId)")
            return
        }

        Log.d(TAG, "需缓存 ${newPaths.size}/${articles.size} 篇新文章 ($sourceId)")

        var cachedCount = 0
        for (path in newPaths) {
            if (currentSource().id != sourceId) {
                Log.d(TAG, "内容源已切换，中断详情缓存: $sourceId")
                break
            }
            val article = pathMap[path] ?: continue
            try {
                val detail = fetchDetail(article.archiveId)
                if (detail != null) {
                    cachedArticleDao.insertOrUpdate(buildCachedEntity(sourceId, path, article, detail))
                    cachedCount++
                    _cacheRevision.update { it + 1 }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "缓存文章失败: $path", e)
            }
        }

        if (cachedCount > 0) {
            Log.d(TAG, "成功缓存 $cachedCount 篇新文章 ($sourceId)")
        }
    }

    /**
     * 获取文章详情（优先当前源本地缓存）
     * @param archiveId 归档 ID
     * @param refreshStaleVideos 为 true 时，缓存里的视频链接已过期（如带时效签名的链接）就重新抓取详情页并写回缓存，
     * 抓取失败时退回缓存里的旧数据；播放前使用，详情页展示不需要
     */
    suspend fun getArticleDetail(archiveId: String, refreshStaleVideos: Boolean = false): Result<ArticleDetail> {
        val source = currentSource()
        val relativePath = source.relativePath(archiveId)
        val base = articleBaseCache[archiveId] ?: buildFallbackBase(source, archiveId)

        val cached = cachedArticleDao.findByPath(source.id, relativePath)
        if (cached != null && cached.videos.isNotBlank() && !(refreshStaleVideos && hasStaleVideo(cached))) {
            Log.d(TAG, "详情缓存命中: ${source.id} $relativePath")
            return Result.success(cachedEntityToDetail(cached, base))
        }

        return try {
            Log.d(
                TAG,
                when {
                    cached == null -> "详情缓存未命中，爬取: ${source.id} $relativePath"
                    cached.videos.isBlank() -> "详情缓存缺少多视频数据，重新爬取: ${source.id} $relativePath"
                    else -> "详情缓存里的视频链接已过期，重新爬取: ${source.id} $relativePath"
                }
            )
            val scrapedDetail = fetchDetail(archiveId)
            if (scrapedDetail == null) {
                if (cached != null) {
                    Result.success(cachedEntityToDetail(cached, base))
                } else {
                    Result.failure(Exception("详情加载失败，请稍后重试"))
                }
            } else {
                val entity = buildCachedEntity(source.id, relativePath, base, scrapedDetail, existing = cached)
                cachedArticleDao.insertOrUpdate(entity)
                Result.success(cachedEntityToDetail(entity, base))
            }
        } catch (e: Exception) {
            if (cached != null) Result.success(cachedEntityToDetail(cached, base)) else Result.failure(e)
        }
    }

    /**
     * 缓存里是否有已过期的视频链接（按当前源规则判断）
     * @param entity 缓存实体
     */
    private fun hasStaleVideo(entity: CachedArticleEntity): Boolean =
        VideoSourceCodec.decode(entity.videos, entity.videoUrl, entity.videoType)
            .any { video -> isVideoUrlStale(video.url) }

    /**
     * 获取当前源分类列表
     * 源站提供分类列表页的源优先使用缓存的源站导航（保持站点顺序，包含尚未缓存过文章的分类）；
     * 其他情况取本地缓存文章里出现过的分类
     */
    suspend fun getCategories(): Result<List<String>> {
        val source = currentSource()
        if (source.hasCategoryPages) {
            val navigation = sourceCategoryDao.findBySource(source.id)
            if (navigation.isNotEmpty()) {
                return Result.success(navigation.map { it.name })
            }
        }

        val dbCategories = cachedArticleDao.getAllCategories(source.id)
        if (dbCategories.isNotEmpty()) {
            return Result.success(dbCategories)
        }

        val cats = pageCache.values.flatten()
            .flatMap { it.categories.split(",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        return Result.success(cats)
    }

    /**
     * 刷新视频链接，并同步更新当前源本地缓存
     * @param archiveId 归档 ID
     */
    suspend fun refreshVideoSources(archiveId: String): List<VideoSource>? {
        val videos = fetchVideoSources(archiveId) ?: return null

        val source = currentSource()
        val relativePath = source.relativePath(archiveId)
        val cached = cachedArticleDao.findByPath(source.id, relativePath)
        if (cached != null) {
            val firstVideo = videos.first()
            cachedArticleDao.insertOrUpdate(
                cached.copy(
                    videoUrl = firstVideo.url,
                    videoType = firstVideo.type,
                    videos = VideoSourceCodec.encode(videos)
                )
            )
        }

        return videos
    }

    /** 判断视频链接是否需要刷新 */
    fun isVideoUrlStale(videoUrl: String): Boolean = ContentScraperHub.isVideoUrlStale(videoUrl)

    /** 当前源站根地址（播放 Referer 等） */
    fun currentBaseUrl(): String = ContentScraperHub.currentBaseUrl()

    /**
     * 按分类从当前源本地缓存查询文章列表
     * @param category 二级分类名称
     */
    suspend fun getArticlesByCategory(category: String): List<ArticleListItem> {
        val entities = cachedArticleDao.findByCategory(currentSource().id, category)
        return entities.mapIndexed { index, entity ->
            entityToListItem(entity, seqId = index + 1)
        }
    }

    /**
     * 将缓存实体转换为列表项
     */
    private fun entityToListItem(entity: CachedArticleEntity, seqId: Int): ArticleListItem {
        return ArticleListItem(
            id = seqId,
            archiveId = extractArchiveId(entity.relativePath),
            title = entity.title,
            coverImage = entity.coverImage.ifBlank {
                parseFirstImage(entity.images)
            },
            author = entity.author,
            publishDate = entity.publishDate,
            categories = entity.category,
            hasVideo = entity.videoUrl.isNotBlank()
        )
    }

    /**
     * 从相对路径提取文章 ID
     * `/archives/286700/` → `286700`；`/v/OMWDOe` → `OMWDOe`
     */
    private fun extractArchiveId(relativePath: String): String {
        Regex("""/(?:archives|v)/([^/]+)""").find(relativePath)?.groupValues?.get(1)?.let { return it }
        return relativePath.trim('/').substringAfterLast('/')
    }

    /**
     * 从 JSON 图片数组中取第一张作为封面
     */
    private fun parseFirstImage(imagesJson: String): String {
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            val list: List<String> = gson.fromJson(imagesJson, type) ?: emptyList()
            list.firstOrNull() ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * 提取主分类
     */
    private fun extractPrimaryCategory(listCategories: String, detailCategories: String): String {
        val listCats = listCategories.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "今日吃瓜" }
        if (listCats.isNotEmpty()) return listCats.first()

        val detailCats = detailCategories.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "今日吃瓜" }
        return detailCats.firstOrNull() ?: ""
    }

    /**
     * 将缓存实体转换为 ArticleDetail
     */
    private fun cachedEntityToDetail(entity: CachedArticleEntity, base: ScrapedArticle): ArticleDetail {
        val imageListType = object : TypeToken<List<String>>() {}.type
        val images: List<String> = try {
            gson.fromJson(entity.images, imageListType) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }

        return ArticleDetail(
            id = 0,
            archiveId = base.archiveId,
            title = base.title.ifBlank { entity.title },
            coverImage = if (images.isNotEmpty()) images.first() else base.coverImage.ifBlank { entity.coverImage },
            author = base.author.ifBlank { entity.author },
            publishDate = base.publishDate.ifBlank { entity.publishDate },
            categories = entity.category,
            description = entity.description,
            images = images,
            videos = VideoSourceCodec.decode(
                json = entity.videos,
                legacyUrl = entity.videoUrl,
                legacyType = entity.videoType
            )
        )
    }

    /**
     * 由列表页基础信息和详情页抓取结果构建缓存实体
     */
    private fun buildCachedEntity(
        sourceId: String,
        relativePath: String,
        base: ScrapedArticle,
        detail: ScrapedDetail,
        existing: CachedArticleEntity? = null
    ): CachedArticleEntity {
        val firstVideo = detail.videos.firstOrNull()
        val primaryCategory = extractPrimaryCategory(
            listCategories = base.categories,
            detailCategories = detail.categories
        )
        return CachedArticleEntity(
            source = sourceId,
            relativePath = relativePath,
            title = base.title.ifBlank { existing?.title.orEmpty() },
            coverImage = base.coverImage.ifBlank { existing?.coverImage.orEmpty() },
            author = base.author.ifBlank { existing?.author.orEmpty() },
            publishDate = base.publishDate.ifBlank { existing?.publishDate.orEmpty() },
            category = primaryCategory.ifBlank { existing?.category.orEmpty() },
            description = detail.description,
            images = gson.toJson(detail.images),
            videoUrl = firstVideo?.url.orEmpty(),
            videoType = firstVideo?.type ?: VIDEO_TYPE_HLS,
            videos = VideoSourceCodec.encode(detail.videos)
        )
    }

    /**
     * 构建降级的基础文章信息
     */
    private fun buildFallbackBase(source: ContentSource, archiveId: String): ScrapedArticle {
        return ScrapedArticle(
            archiveId = archiveId,
            title = "",
            url = source.detailUrl(ContentScraperHub.currentBaseUrl(), archiveId),
            coverImage = "",
            author = "",
            publishDate = ""
        )
    }

    /**
     * 按分类过滤列表项
     * 源站提供分类列表页的源，列表本身已是该分类的内容，无需再过滤
     */
    private fun filterByCategory(
        source: ContentSource,
        items: List<ArticleListItem>,
        category: String
    ): List<ArticleListItem> {
        if (category.isBlank() || source.hasCategoryPages) return items
        return items.filter { item ->
            item.categories.split(",").any { it.trim() == category }
        }
    }

    /**
     * 列表页缓存的键：分类 + 页码（不同分类的同一页码内容不同）
     * @param category 二级分类名称，空串表示「全部」
     * @param page 页码
     */
    private fun pageCacheKey(category: String, page: Int): String = "$category|$page"

    /** 已抓取到的指定列表的源站总页数，尚未抓取过时为 1 */
    private fun totalPagesOf(category: String): Int = totalPagesByCategory[category] ?: 1

    /**
     * 构造分页响应
     * @param totalPages 源站总页数，小于 1 时按 1 处理
     */
    private fun buildResponse(
        page: Int,
        pageSize: Int,
        items: List<ArticleListItem>,
        totalPages: Int
    ): PaginatedResponse {
        val tp = if (totalPages > 0) totalPages else 1
        return PaginatedResponse(
            total = tp * pageSize,
            page = page,
            pageSize = pageSize,
            totalPages = tp,
            items = items
        )
    }
}
