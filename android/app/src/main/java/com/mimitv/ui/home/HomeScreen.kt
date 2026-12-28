package com.mimitv.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.*
import com.mimitv.data.model.ArticleListItem
import com.mimitv.data.source.ContentSource
import com.mimitv.ui.ViewModelFactory
import com.mimitv.ui.common.RemoteImage
import com.mimitv.ui.common.rememberReplayInteractionSource
import com.mimitv.ui.common.requestFocusWhenAttached
import com.mimitv.ui.theme.*

/** 焦点落在列表末尾这么多项以内时，自动抓取下一页（约为网格的最后一行） */
private const val LOAD_MORE_TRIGGER_COUNT = 3

/** 设置按钮（圆形图标按钮）的尺寸 */
private val SettingsButtonSize = 40.dp

/** 设置按钮内齿轮图标的尺寸 */
private val SettingsIconSize = 24.dp

/**
 * 首页屏幕
 * 显示分类标签栏和文章网格列表
 * 焦点在文章列表区时按返回键，焦点直接回到分类栏当前选中的分类；焦点已在分类栏时按返回键保持系统默认行为
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    onArticleClick: (String) -> Unit,
    onSettingsClick: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(
        factory = ViewModelFactory(LocalContext.current.applicationContext as android.app.Application)
    )
) {
    val uiState by viewModel.uiState.collectAsState()
    val gridState = rememberLazyGridState()

    // 最近聚焦的卡片（随导航栈保存）：从详情页返回时据此恢复焦点，首次进入则取第一张
    var lastFocusedArchiveId by rememberSaveable { mutableStateOf<String?>(null) }
    val restoredArchiveId = remember { lastFocusedArchiveId }
    val initialFocusRequester = remember { FocusRequester() }
    // 本次进入首页是否已分配初始焦点（不随导航栈保存，每次进入首页重新分配一次）
    var hasAssignedInitialFocus by remember { mutableStateOf(false) }
    // 进入首页后用户是否按过键：未按过时，后台更新完成会把列表和焦点重置到最新内容
    var hasUserInteracted by remember { mutableStateOf(false) }
    // 进入首页时已有的刷新版本：从详情页返回等场景不属于"进入后新到的最新数据"，不重置滚动位置和焦点
    val enterRefreshVersion = remember { uiState.refreshVersion }
    // 当前选中的分类标签的焦点请求器：在列表区按返回键时把焦点移回分类栏
    val selectedCategoryFocusRequester = remember { FocusRequester() }
    // 焦点当前是否落在文章列表区（卡片获得焦点时置位，分类标签或设置按钮获得焦点时清除）
    var isArticleGridFocused by remember { mutableStateOf(false) }

    // 列表区按返回键：焦点直接回到分类栏当前选中的分类，不退出应用；
    // 焦点已在分类栏（或列表为空、没有分类栏）时不拦截，保持系统默认行为
    BackHandler(
        enabled = !uiState.showSourcePicker &&
            isArticleGridFocused &&
            uiState.categories.isNotEmpty() &&
            uiState.articles.isNotEmpty()
    ) {
        selectedCategoryFocusRequester.requestFocus()
    }

    // 切换分类后列表内容整体更换，回到顶部，避免停留在上一个分类的滚动位置
    LaunchedEffect(uiState.selectedCategory) {
        gridState.scrollToItem(0)
    }

    // 后台抓到最新数据后，新文章会插在列表最前面；用户还没操作时回到顶部并聚焦最新的第一张卡片，
    // 否则列表会停留在原来的第一张卡片上，新内容被挤到可视区域上方
    LaunchedEffect(uiState.refreshVersion) {
        val shouldShowLatest = uiState.refreshVersion > enterRefreshVersion &&
            !hasUserInteracted &&
            uiState.selectedCategory.isBlank() &&
            uiState.articles.isNotEmpty()
        if (shouldShowLatest) {
            gridState.scrollToItem(0)
            initialFocusRequester.requestFocusWhenAttached()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(start = 48.dp, end = 48.dp, top = 24.dp)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) hasUserInteracted = true
                false
            }
    ) {
        // 顶部标题栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "MimiTV",
                    color = AccentPink,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )

                // 后台更新 / 加载下一页 / 失败提示：不遮挡列表
                uiState.statusText?.let { statusText ->
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = statusText,
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = uiState.cacheCountText,
                    color = TextSecondary,
                    fontSize = 14.sp
                )
                SourceSwitchButton(
                    sourceName = uiState.currentSourceName,
                    onClick = { viewModel.openSourcePicker() },
                    onFocused = { isArticleGridFocused = false }
                )
                SettingsButton(
                    onClick = onSettingsClick,
                    onFocused = { isArticleGridFocused = false }
                )
            }
        }

        if (uiState.showSourcePicker) {
            SourcePickerDialog(
                sources = viewModel.availableSources(),
                currentSourceName = uiState.currentSourceName,
                onSelect = { viewModel.selectSource(it) },
                onDismiss = { viewModel.dismissSourcePicker() }
            )
        }

        // 分类标签栏
        if (uiState.categories.isNotEmpty()) {
            CategoryBar(
                categories = listOf("全部") + uiState.categories,
                selectedCategory = uiState.selectedCategory.ifEmpty { "全部" },
                onCategorySelected = { cat ->
                    viewModel.selectCategory(if (cat == "全部") "" else cat)
                },
                selectedChipFocusRequester = selectedCategoryFocusRequester,
                onChipFocused = { isArticleGridFocused = false }
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 文章网格列表
        when {
            uiState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("加载中...", color = TextSecondary, fontSize = 18.sp)
                }
            }

            uiState.error != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(uiState.error!!, color = Color.Red, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { viewModel.refresh() }) {
                            Text("重试")
                        }
                    }
                }
            }

            uiState.articles.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无内容", color = TextSecondary, fontSize = 18.sp)
                }
            }

            else -> {
                // 初始焦点卡片：优先恢复上次聚焦的卡片（需仍在列表中），否则取第一张
                val initialFocusArchiveId = restoredArchiveId
                    ?.takeIf { id -> uiState.articles.any { it.archiveId == id } }
                    ?: uiState.articles.first().archiveId

                // 首批内容布局完成后分配初始焦点；切换分类导致网格重建时不再抢占分类栏的焦点
                LaunchedEffect(Unit) {
                    if (!hasAssignedInitialFocus) {
                        initialFocusRequester.requestFocusWhenAttached()
                        hasAssignedInitialFocus = true
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 240.dp),
                    state = gridState,
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(uiState.articles, key = { it.archiveId }) { article ->
                        ArticleCard(
                            article = article,
                            onClick = { onArticleClick(article.archiveId) },
                            modifier = Modifier
                                .then(
                                    if (article.archiveId == initialFocusArchiveId) {
                                        Modifier.focusRequester(initialFocusRequester)
                                    } else {
                                        Modifier
                                    }
                                )
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        isArticleGridFocused = true
                                        lastFocusedArchiveId = article.archiveId
                                        // 焦点移到列表末尾时自动抓取下一页（加载中或无更多页时 ViewModel 会忽略）
                                        val isNearListEnd = uiState.articles
                                            .takeLast(LOAD_MORE_TRIGGER_COUNT)
                                            .any { it.archiveId == article.archiveId }
                                        if (isNearListEnd) viewModel.loadMore()
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 内容源切换按钮：文案为当前源名称（如「示例源」）
 *
 * @param sourceName 当前源展示名
 * @param onClick 点击回调（弹出源选择）
 * @param onFocused 获得焦点时的回调
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SourceSwitchButton(
    sourceName: String,
    onClick: () -> Unit,
    onFocused: () -> Unit = {}
) {
    Surface(
        onClick = onClick,
        interactionSource = rememberReplayInteractionSource(),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(20.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = DarkSurfaceVariant,
            contentColor = TextSecondary,
            focusedContainerColor = AccentPink,
            focusedContentColor = Color.White
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(width = 2.dp, color = Color.White),
                shape = RoundedCornerShape(20.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        modifier = Modifier
            .height(SettingsButtonSize)
            .onFocusChanged { if (it.isFocused) onFocused() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = sourceName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * 内容源选择弹窗：点一下切换按钮后弹出，选择后关闭并切换数据源
 *
 * @param sources 可选源列表
 * @param currentSourceName 当前源名称（用于高亮）
 * @param onSelect 选中某个源
 * @param onDismiss 关闭弹窗（返回键 / 取消）
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SourcePickerDialog(
    sources: List<ContentSource>,
    currentSourceName: String,
    onSelect: (ContentSource) -> Unit,
    onDismiss: () -> Unit
) {
    val firstOptionFocus = remember { FocusRequester() }

    BackHandler(onBack = onDismiss)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 420.dp)
                .background(DarkSurface, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "选择数据源",
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "切换后只展示并抓取对应源的数据",
                color = TextSecondary,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(4.dp))

            sources.forEachIndexed { index, source ->
                val selected = source.displayName == currentSourceName
                Surface(
                    onClick = { onSelect(source) },
                    interactionSource = rememberReplayInteractionSource(),
                    shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (selected) AccentPink.copy(alpha = 0.35f) else DarkSurfaceVariant,
                        focusedContainerColor = AccentPink,
                        focusedContentColor = Color.White
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(
                            border = BorderStroke(width = 2.dp, color = Color.White),
                            shape = RoundedCornerShape(12.dp)
                        )
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .then(
                            if (index == 0) Modifier.focusRequester(firstOptionFocus) else Modifier
                        )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (selected) "✓  ${source.displayName}" else source.displayName,
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        firstOptionFocus.requestFocusWhenAttached()
    }
}

/**
 * 设置入口按钮
 * Material 标准圆形图标按钮（齿轮图标）：默认深灰底，聚焦时变为主题色底、白色图标并显示白色描边
 *
 * @param onClick 点击回调
 * @param onFocused 获得焦点时的回调（用于记录焦点已离开文章列表区）
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingsButton(onClick: () -> Unit, onFocused: () -> Unit = {}) {
    Surface(
        onClick = onClick,
        interactionSource = rememberReplayInteractionSource(),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = DarkSurfaceVariant,
            contentColor = TextSecondary,
            focusedContainerColor = AccentPink,
            focusedContentColor = Color.White
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(width = 2.dp, color = Color.White),
                shape = CircleShape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.15f),
        modifier = Modifier
            .size(SettingsButtonSize)
            .onFocusChanged { if (it.isFocused) onFocused() }
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "设置",
                modifier = Modifier.size(SettingsIconSize)
            )
        }
    }
}

/**
 * 分类标签栏
 * 横向滚动的标签选择器
 *
 * @param categories 分类名称列表
 * @param selectedCategory 当前选中的分类名称
 * @param onCategorySelected 点击分类标签的回调
 * @param selectedChipFocusRequester 当前选中标签的焦点请求器，供外部（如列表区按返回键）把焦点移回分类栏
 * @param onChipFocused 任一标签获得焦点时的回调（用于记录焦点已离开文章列表区）
 */
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun CategoryBar(
    categories: List<String>,
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    selectedChipFocusRequester: FocusRequester? = null,
    onChipFocused: () -> Unit = {}
) {
    val firstChipFocusRequester = remember { FocusRequester() }

    LazyRow(
        // 焦点从列表区回到分类栏时恢复上次聚焦的标签；没有记录时落在第一个标签
        modifier = Modifier.focusRestorer { firstChipFocusRequester },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        itemsIndexed(categories) { index, category ->
            val isSelected = category == selectedCategory
            Surface(
                onClick = { onCategorySelected(category) },
                interactionSource = rememberReplayInteractionSource(),
                shape = ClickableSurfaceDefaults.shape(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
                ),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (isSelected) AccentPink else DarkSurfaceVariant,
                    focusedContainerColor = AccentPink.copy(alpha = 0.8f)
                ),
                modifier = Modifier
                    .height(36.dp)
                    .then(
                        if (index == 0) Modifier.focusRequester(firstChipFocusRequester) else Modifier
                    )
                    .then(
                        if (isSelected && selectedChipFocusRequester != null) {
                            Modifier.focusRequester(selectedChipFocusRequester)
                        } else {
                            Modifier
                        }
                    )
                    .onFocusChanged { if (it.isFocused) onChipFocused() }
            ) {
                Text(
                    text = category,
                    color = if (isSelected) Color.White else TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * 文章卡片
 * 展示封面图、标题等信息，支持D-pad焦点导航
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ArticleCard(
    article: ArticleListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        interactionSource = rememberReplayInteractionSource(),
        shape = ClickableSurfaceDefaults.shape(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = CardBackground,
            focusedContainerColor = CardBackground
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(width = 2.dp, color = FocusBorder),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 封面图
            RemoteImage(
                url = article.coverImage,
                contentDescription = article.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // 底部渐变遮罩 + 标题
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                            startY = 0f,
                            endY = 160f
                        )
                    )
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = article.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (article.hasVideo) {
                            Text(
                                text = "▶ 视频",
                                color = AccentPink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = article.categories,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
