package com.mimitv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mimitv.data.model.ArticleListItem
import com.mimitv.data.repository.ArticleRepository
import com.mimitv.data.source.ContentSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.TreeMap

/**
 * 首页列表 UI 状态
 */
data class HomeUiState(
    val articles: List<ArticleListItem> = emptyList(),
    val categories: List<String> = emptyList(),
    val selectedCategory: String = "",
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    /** 没有任何可展示的数据时，整页显示"加载中" */
    val isLoading: Boolean = false,
    /** 列表已有本地数据时，后台正在抓取最新数据 */
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    /** 不影响列表展示的失败提示（更新失败 / 加载下一页失败） */
    val statusError: String? = null,
    /** 最新数据（第 1 页）每成功抓取并合并一次递增 */
    val refreshVersion: Int = 0,
    val error: String? = null,
    /** 当前内容源展示名（切换按钮文案） */
    val currentSourceName: String = ContentSource.EXAMPLE.displayName,
    /** 当前源本地缓存条数 */
    val cacheCount: Int = 0,
    /** 是否显示源切换弹窗 */
    val showSourcePicker: Boolean = false
) {
    /** 顶部非阻塞状态提示：优先显示进行中的任务，其次显示最近一次失败 */
    val statusText: String?
        get() = when {
            isRefreshing -> "正在更新…"
            isLoadingMore -> "正在加载下一页…"
            else -> statusError
        }

    /** 缓存条数文案，如「缓存 128条」 */
    val cacheCountText: String
        get() = "缓存 ${cacheCount}条"
}

/**
 * 合并首页列表：源站已抓取的页按页码顺序排在前面，
 * 本地历史数据中未出现在这些页里的文章接在后面；按文章 ID 去重
 */
internal fun mergeFetchedWithHistory(
    fetchedPages: Collection<List<ArticleListItem>>,
    history: List<ArticleListItem>
): List<ArticleListItem> = (fetchedPages.flatten() + history).distinctBy { it.archiveId }

/**
 * 首页 ViewModel
 * 管理文章列表、二级分类、当前源缓存条数与源切换
 *
 * 二级分类有两种工作方式（见 [ArticleRepository.hasCategoryPages]）：
 * - 源站提供分类列表页：选择分类后与「全部」一样先展示该分类的本地历史，再向源站抓取该分类并支持翻页
 * - 其他源：只在本地缓存中筛选，不翻页
 */
class HomeViewModel(private val repository: ArticleRepository) : ViewModel() {

    private companion object {
        const val MAX_PAGES_PER_LOAD_MORE = 5
        const val MSG_REFRESH_FAILED = "更新失败，当前显示本地数据"
        const val MSG_LOAD_MORE_FAILED = "加载下一页失败，请稍后重试"
    }

    private val _uiState = MutableStateFlow(
        HomeUiState(currentSourceName = repository.currentSource().displayName)
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    /** 本地数据库中的历史列表项 */
    private var historyItems: List<ArticleListItem> = emptyList()

    /** 本次已从源站抓取的列表页 */
    private val fetchedPages = TreeMap<Int, List<ArticleListItem>>()

    /** 源站总页数 */
    private var sourceTotalPages: Int = 1

    /** 串行化源站列表请求 */
    private val fetchMutex = Mutex()

    /** 列表代次：重新加载（切换分类或内容源）时递增，进行中的旧请求据此丢弃自己的结果，避免串到新列表里 */
    private var listingGeneration = 0

    init {
        observeCacheChanges()
        loadArticles()
    }

    /** 监听本地缓存变化：详情入库后刷新分类与缓存条数 */
    private fun observeCacheChanges() {
        viewModelScope.launch {
            repository.cacheRevision.collect {
                loadCategories()
                refreshCacheCount()
            }
        }
    }

    /**
     * 加载文章列表（缓存优先）：
     * 1. 先读取当前源本地历史并立即展示（指定分类时只取该分类的历史）
     * 2. 后台抓取源站最新第 1 页（指定分类时抓取该分类），完成后合并刷新
     *
     * @param category 二级分类名称，空串表示「全部」
     */
    fun loadArticles(category: String = _uiState.value.selectedCategory) {
        val generation = ++listingGeneration
        viewModelScope.launch {
            fetchedPages.clear()
            sourceTotalPages = 1
            _uiState.update {
                it.copy(
                    selectedCategory = category,
                    error = null,
                    isLoading = it.articles.isEmpty(),
                    currentSourceName = repository.currentSource().displayName
                )
            }

            historyItems = runCatching { repository.getCachedArticles(category) }.getOrDefault(emptyList())
            if (generation != listingGeneration) return@launch
            refreshCacheCount()
            val localArticles = mergedArticles()
            _uiState.update {
                it.copy(
                    articles = localArticles,
                    isLoading = localArticles.isEmpty(),
                    isRefreshing = true,
                    statusError = null
                )
            }

            refreshLatest(generation)
        }
    }

    /**
     * 抓取源站最新第 1 页并合并进列表；期间已重新加载（[listingGeneration] 变化）时丢弃结果
     * @param generation 发起时的列表代次
     */
    private suspend fun refreshLatest(generation: Int) {
        fetchMutex.withLock {
            if (generation != listingGeneration) return
            repository.getArticles(page = 1, category = _uiState.value.selectedCategory, forceRefresh = true)
                .onSuccess { response ->
                    if (generation != listingGeneration) return@onSuccess
                    fetchedPages[response.page] = response.items
                    sourceTotalPages = response.totalPages
                    _uiState.update {
                        it.withFetchedData().copy(
                            isRefreshing = false,
                            statusError = null,
                            refreshVersion = it.refreshVersion + 1
                        )
                    }
                    loadCategories()
                    refreshCacheCount()
                }
                .onFailure { e ->
                    if (generation != listingGeneration) return@onFailure
                    val hasLocalData = mergedArticles().isNotEmpty()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = if (hasLocalData) null else "加载失败: ${e.localizedMessage}",
                            statusError = if (hasLocalData) MSG_REFRESH_FAILED else null
                        )
                    }
                }
        }
    }

    /** 从已加载的列表数据中提取二级分类 */
    private fun loadCategories() {
        viewModelScope.launch {
            repository.getCategories().onSuccess { cats ->
                _uiState.update { it.copy(categories = cats) }
            }
        }
    }

    /** 刷新当前源缓存条数 */
    private fun refreshCacheCount() {
        viewModelScope.launch {
            val count = runCatching { repository.getCacheCount() }.getOrDefault(0)
            _uiState.update { it.copy(cacheCount = count) }
        }
    }

    /**
     * 加载下一页：焦点移到列表末尾时自动调用
     * 只在本地筛选分类的源选中分类时不翻页（本地缓存已是该分类的全部数据）
     */
    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore) return
        if (state.selectedCategory.isNotBlank() && !repository.hasCategoryPages()) return

        val generation = listingGeneration
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            try {
                fetchMutex.withLock { fetchNextPages(generation) }
            } finally {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    /**
     * 依次抓取当前列表（全部 / 当前分类）的后续页，直到列表出现新内容、失败、末页或达到单次上限；
     * 期间已重新加载（[listingGeneration] 变化）时立即停止并丢弃结果
     * @param generation 发起时的列表代次
     */
    private suspend fun fetchNextPages(generation: Int) {
        repeat(MAX_PAGES_PER_LOAD_MORE) {
            if (generation != listingGeneration) return
            val nextPage = (if (fetchedPages.isEmpty()) 0 else fetchedPages.lastKey()) + 1
            if (nextPage > sourceTotalPages) return

            val result = repository.getArticles(page = nextPage, category = _uiState.value.selectedCategory)
            if (generation != listingGeneration) return
            val response = result.getOrElse { _ ->
                _uiState.update { state -> state.copy(statusError = MSG_LOAD_MORE_FAILED) }
                return
            }

            val sizeBefore = mergedArticles().size
            fetchedPages[response.page] = response.items
            sourceTotalPages = response.totalPages
            _uiState.update { state -> state.withFetchedData().copy(statusError = null) }

            if (mergedArticles().size > sizeBefore) return
        }
    }

    /** 切换分类：源站有分类列表页的源按分类重新加载（缓存优先），其他源只在本地缓存中筛选 */
    fun selectCategory(category: String) {
        if (category == _uiState.value.selectedCategory) return
        when {
            repository.hasCategoryPages() -> loadArticles(category)
            category.isBlank() -> showAllArticles()
            else -> loadCategoryFromCache(category)
        }
    }

    /** 切回「全部」 */
    private fun showAllArticles() {
        if (fetchedPages.isEmpty() && historyItems.isEmpty()) {
            loadArticles(category = "")
            return
        }
        _uiState.update {
            it.copy(selectedCategory = "", error = null).withFetchedData()
        }
    }

    /**
     * 从本地缓存加载指定分类
     */
    private fun loadCategoryFromCache(category: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, error = null, selectedCategory = category)
            }
            try {
                val items = repository.getArticlesByCategory(category)
                _uiState.update {
                    it.copy(
                        articles = items,
                        currentPage = 1,
                        totalPages = 1,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "加载分类失败: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    /** 重新加载列表：源站有分类列表页的源保持当前分类，其他源回到「全部」 */
    fun refresh() {
        loadArticles(category = if (repository.hasCategoryPages()) _uiState.value.selectedCategory else "")
    }

    /** 打开源切换弹窗 */
    fun openSourcePicker() {
        _uiState.update { it.copy(showSourcePicker = true) }
    }

    /** 关闭源切换弹窗 */
    fun dismissSourcePicker() {
        _uiState.update { it.copy(showSourcePicker = false) }
    }

    /**
     * 选择内容源：若与当前相同则只关弹窗；否则切换并重新加载
     * @param source 目标源
     */
    fun selectSource(source: ContentSource) {
        if (source == repository.currentSource()) {
            dismissSourcePicker()
            return
        }
        viewModelScope.launch {
            repository.switchSource(source)
            historyItems = emptyList()
            fetchedPages.clear()
            sourceTotalPages = 1
            _uiState.update {
                it.copy(
                    showSourcePicker = false,
                    articles = emptyList(),
                    categories = emptyList(),
                    selectedCategory = "",
                    currentSourceName = source.displayName,
                    cacheCount = 0,
                    error = null,
                    statusError = null,
                    isLoading = true,
                    isRefreshing = false,
                    isLoadingMore = false
                )
            }
            loadArticles(category = "")
        }
    }

    /** 可供选择的全部内容源 */
    fun availableSources(): List<ContentSource> = repository.availableSources()

    private fun mergedArticles(): List<ArticleListItem> =
        mergeFetchedWithHistory(fetchedPages.values, historyItems)

    private fun HomeUiState.withFetchedData(): HomeUiState {
        if (selectedCategory.isNotBlank() && !repository.hasCategoryPages()) return this
        return copy(
            articles = mergedArticles(),
            currentPage = if (fetchedPages.isEmpty()) 1 else fetchedPages.lastKey(),
            totalPages = sourceTotalPages,
            isLoading = false
        )
    }
}
