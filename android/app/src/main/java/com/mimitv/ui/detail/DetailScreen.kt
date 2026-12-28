package com.mimitv.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.*
import com.mimitv.ui.ViewModelFactory
import com.mimitv.ui.common.RemoteImage
import com.mimitv.ui.common.rememberReplayInteractionSource
import com.mimitv.ui.common.requestFocusWhenAttached
import com.mimitv.ui.theme.*

/** 右侧面板内每行的视频播放按钮数（面板宽 200dp，每行 3 个） */
private const val PANEL_VIDEO_BUTTON_COLUMNS = 3

/** 无图片纵向布局内每行的视频播放按钮数 */
private const val FULL_WIDTH_VIDEO_BUTTON_COLUMNS = 5

/**
 * 视频播放按钮的外观
 * @property height 按钮高度
 * @property fontSize 文字大小
 * @property cornerRadius 圆角半径
 * @property focusedScale 聚焦时的放大倍数
 * @property spacing 按钮之间的间距
 */
private data class VideoButtonStyle(
    val height: Dp,
    val fontSize: TextUnit,
    val cornerRadius: Dp,
    val focusedScale: Float,
    val spacing: Dp
)

/** 右侧缩略图面板内的播放按钮外观 */
private val PanelVideoButtonStyle = VideoButtonStyle(
    height = 44.dp,
    fontSize = 13.sp,
    cornerRadius = 6.dp,
    focusedScale = 1.08f,
    spacing = 6.dp
)

/** 无图片纵向布局内的播放按钮外观 */
private val FullWidthVideoButtonStyle = VideoButtonStyle(
    height = 56.dp,
    fontSize = 18.sp,
    cornerRadius = 12.dp,
    focusedScale = 1.05f,
    spacing = 8.dp
)

/**
 * 详情页屏幕
 * 左侧：全屏大图预览
 * 右侧：缩略图纵向列表 + 播放按钮（多个视频时为"播放1、播放2…"）
 *
 * @param archiveId 文章归档ID
 * @param onPlayVideo 点击播放时回调，参数为要播放的视频序号（从 0 开始）
 */
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun DetailScreen(
    archiveId: String,
    onPlayVideo: (Int) -> Unit,
    onBack: () -> Unit,
    viewModel: DetailViewModel = viewModel(
        factory = ViewModelFactory(LocalContext.current.applicationContext as android.app.Application)
    )
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(archiveId) {
        viewModel.loadDetailIfNeeded(archiveId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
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
                        Button(onClick = { viewModel.loadDetail(archiveId) }) {
                            Text("重试")
                        }
                    }
                }
            }

            uiState.article != null -> {
                val article = uiState.article!!
                val videoCount = article.videos.size
                val hasVideo = videoCount > 0
                val hasImages = article.images.isNotEmpty()
                val playButtonFocusRequester = remember { FocusRequester() }
                val firstThumbnailFocusRequester = remember { FocusRequester() }

                LaunchedEffect(Unit) {
                    (if (hasVideo) playButtonFocusRequester else firstThumbnailFocusRequester)
                        .requestFocusWhenAttached()
                }

                if (hasImages) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // ========== 左侧：大图预览 / 描述文本 ==========
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.selectedImageIndex < article.images.size) {
                                RemoteImage(
                                    url = article.images[uiState.selectedImageIndex],
                                    contentDescription = "大图预览",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DarkSurface)
                                        .padding(24.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        Text(
                                            text = article.description,
                                            color = TextPrimary,
                                            fontSize = 18.sp,
                                            lineHeight = 28.sp
                                        )
                                    }
                                }
                            }
                        }

                        // ========== 右侧面板：标题 + 播放按钮 + 缩略图列表 ==========
                        Column(
                            modifier = Modifier
                                .width(200.dp)
                                .fillMaxHeight()
                                .background(DarkSurface)
                                .padding(12.dp)
                        ) {
                            // 标题
                            Text(
                                text = article.title,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 20.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            // 分类 + 图片计数
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = article.categories,
                                    color = AccentPink,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${article.images.size}张",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // 播放按钮
                            if (hasVideo) {
                                Surface(
                                    onClick = { onPlayVideo(0) },
                                    interactionSource = rememberReplayInteractionSource(),
                                    shape = ClickableSurfaceDefaults.shape(
                                        shape = RoundedCornerShape(8.dp)
                                    ),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = AccentPink,
                                        focusedContainerColor = AccentPinkDark
                                    ),
                                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                                    modifier = Modifier
                                        .focusRequester(playButtonFocusRequester)
                                        .fillMaxWidth()
                                        .height(40.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "▶ 播放",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            val descIndex = article.images.size
                            val hasDesc = article.description.isNotEmpty()

                            // 缩略图纵向列表（末尾追加描述项）
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .focusRestorer { firstThumbnailFocusRequester },
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(article.images) { index, imageUrl ->
                                    ThumbnailItem(
                                        isSelected = index == uiState.selectedImageIndex,
                                        focusRequester = if (index == 0) firstThumbnailFocusRequester else null,
                                        onFocused = { viewModel.selectImage(index) }
                                    ) {
                                        RemoteImage(
                                            url = imageUrl,
                                            contentDescription = "图片 ${index + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                if (hasDesc) {
                                    item {
                                        ThumbnailItem(
                                            isSelected = uiState.selectedImageIndex == descIndex,
                                            focusRequester = if (article.images.isEmpty()) firstThumbnailFocusRequester else null,
                                            onFocused = { viewModel.selectImage(descIndex) }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(DarkSurfaceVariant)
                                                    .padding(6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "📝 详情",
                                                    color = TextSecondary,
                                                    fontSize = 12.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                // 底部播放按钮（多个视频时为"播放1、播放2…"）
                                if (hasVideo) {
                                    item {
                                        VideoPlayButtons(
                                            videoCount = videoCount,
                                            columns = PANEL_VIDEO_BUTTON_COLUMNS,
                                            style = PanelVideoButtonStyle,
                                            onPlayVideo = onPlayVideo
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // 无图片时使用纵向布局
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 48.dp, vertical = 24.dp)
                    ) {
                        Text(
                            text = article.title,
                            color = TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 32.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(text = article.author, color = TextSecondary, fontSize = 14.sp)
                            Text(text = article.categories, color = AccentPink, fontSize = 14.sp)
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (hasVideo) {
                            VideoPlayButtons(
                                videoCount = videoCount,
                                columns = FULL_WIDTH_VIDEO_BUTTON_COLUMNS,
                                style = FullWidthVideoButtonStyle,
                                onPlayVideo = onPlayVideo,
                                firstButtonFocusRequester = playButtonFocusRequester
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        if (article.description.isNotEmpty()) {
                            Text(
                                text = article.description,
                                color = TextSecondary,
                                fontSize = 15.sp,
                                lineHeight = 24.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}

/**
 * 缩略图/描述项统一样式
 * 聚焦时高亮边框，选中时粉色边框，聚焦即回调
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ThumbnailItem(
    isSelected: Boolean,
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = { },
        interactionSource = rememberReplayInteractionSource(),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(6.dp)),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(width = 2.dp, color = FocusBorder),
                shape = RoundedCornerShape(6.dp)
            ),
            border = if (isSelected) {
                Border(
                    border = BorderStroke(width = 2.dp, color = AccentPink),
                    shape = RoundedCornerShape(6.dp)
                )
            } else {
                Border.None
            }
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { state -> if (state.isFocused) onFocused() }
    ) {
        content()
    }
}

/**
 * 视频播放按钮的文字
 * @param videoIndex 视频序号（从 0 开始）
 * @param videoCount 文章内的视频总数
 * @return 只有一个视频时为"▶ 播放视频"，多个视频时为"播放N"（N 从 1 开始）
 */
internal fun videoPlayLabel(videoIndex: Int, videoCount: Int): String =
    if (videoCount == 1) "▶ 播放视频" else "播放${videoIndex + 1}"

/**
 * 视频播放按钮区
 * 只有一个视频时显示一个通栏按钮；多个视频时显示"播放1、播放2…"按钮网格，每行 [columns] 个
 *
 * @param videoCount 视频总数（至少为 1）
 * @param columns 多个视频时每行的按钮数
 * @param style 按钮外观
 * @param onPlayVideo 点击回调，参数为视频序号（从 0 开始）
 * @param firstButtonFocusRequester 绑定到第一个按钮的焦点请求器，用于进入页面时默认聚焦
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun VideoPlayButtons(
    videoCount: Int,
    columns: Int,
    style: VideoButtonStyle,
    onPlayVideo: (Int) -> Unit,
    firstButtonFocusRequester: FocusRequester? = null
) {
    val effectiveColumns = if (videoCount == 1) 1 else columns
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(style.spacing)
    ) {
        (0 until videoCount).chunked(effectiveColumns).forEach { rowVideoIndexes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(style.spacing)
            ) {
                rowVideoIndexes.forEach { videoIndex ->
                    VideoPlayButton(
                        label = videoPlayLabel(videoIndex, videoCount),
                        style = style,
                        onClick = { onPlayVideo(videoIndex) },
                        focusRequester = if (videoIndex == 0) firstButtonFocusRequester else null,
                        modifier = Modifier.weight(1f)
                    )
                }
                // 最后一行不足一行时用空白占位，保持按钮宽度一致
                repeat(effectiveColumns - rowVideoIndexes.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 单个视频播放按钮（粉色底，聚焦时加深并放大）
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun VideoPlayButton(
    label: String,
    style: VideoButtonStyle,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        interactionSource = rememberReplayInteractionSource(),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(style.cornerRadius)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = AccentPink,
            focusedContainerColor = AccentPinkDark
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = style.focusedScale),
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .height(style.height)
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = Color.White,
                fontSize = style.fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
