package com.mimitv.ui.player

import android.util.Log
import android.view.KeyEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.model.VideoSource
import com.mimitv.data.scraper.ContentScraperHub
import com.mimitv.ui.ViewModelFactory
import com.mimitv.ui.common.requestFocusWhenAttached
import com.mimitv.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "PlayerScreen"

/** 视频链接被源站拒绝后重新抓取期间的提示 */
private const val REFRESHING_VIDEOS_MESSAGE = "正在刷新视频链接..."

/** 控制条无操作后自动隐藏的时间（毫秒） */
private const val CONTROLS_AUTO_HIDE_MS = 3_000L

/** 快进/快退进度条在最后一次操作后继续显示的时间（毫秒） */
private const val SEEK_PREVIEW_HIDE_MS = 1_500L

/** 控制条或快进/快退进度条显示期间刷新播放进度的间隔（毫秒） */
private const val PROGRESS_UPDATE_INTERVAL_MS = 250L

/** 请求视频流时使用的 User-Agent */
private const val PLAYER_USER_AGENT = "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36"

/**
 * 按偏移量快进/快退，位置限制在 [0, 时长]。
 * 时长未知（直播或尚未准备好，值为 [C.TIME_UNSET]）时只限制下界。
 *
 * @param offsetMs 偏移毫秒数，负数表示快退
 */
private fun Player.seekBy(offsetMs: Long) {
    val targetPosition = (currentPosition + offsetMs).coerceAtLeast(0L)
    seekTo(if (duration == C.TIME_UNSET) targetPosition else targetPosition.coerceAtMost(duration))
}

/**
 * 切换播放/暂停；播放结束后再次触发则从头重新播放。
 */
private fun Player.togglePlayPause() {
    when {
        playbackState == Player.STATE_ENDED -> {
            seekTo(0L)
            play()
        }

        playWhenReady -> pause()
        else -> play()
    }
}

/**
 * 加载并开始播放指定视频，替换当前正在播放的视频。
 * HLS 视频带上 User-Agent 和 Referer 以通过源站 CDN 校验；其他类型按直链播放。
 *
 * @param video 要播放的视频
 * @param startPositionMs 起始播放位置（毫秒），默认从头播放
 */
@OptIn(UnstableApi::class)
private fun ExoPlayer.playVideo(video: VideoSource, startPositionMs: Long = C.TIME_UNSET) {
    val mediaItem = MediaItem.fromUri(video.url)
    if (video.type == VIDEO_TYPE_HLS) {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(
                mapOf(
                    "User-Agent" to PLAYER_USER_AGENT,
                    "Referer" to "${ContentScraperHub.currentBaseUrl()}/"
                )
            )
        setMediaSource(HlsMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem), startPositionMs)
    } else {
        setMediaItem(mediaItem, startPositionMs)
    }
    prepare()
    playWhenReady = true
}

/**
 * 视频播放器屏幕
 * 按文章读取全部视频并从 [startIndex] 开始播放，使用 ExoPlayer/Media3 播放 HLS 和 MP4 视频流
 * 支持遥控器操控：确认键播放/暂停并显示控制条（3 秒无操作自动隐藏），
 * 控制条内可切换上一个/下一个视频（仅多个视频时）、选择倍速；
 * 左右键（长按）快退/快进并在屏幕下方显示进度条；
 * 上下键点击切换上一个/下一个视频（仅多个视频时，按住不放也只切换一次）；
 * 当前视频播放完毕后自动播放下一个视频（仅多个视频时）；
 * 播放被源站以 HTTP 4xx 拒绝（视频链接过期）时自动重新抓取一次视频链接，并从中断位置继续播放；
 * 控制条显示时返回键只关闭控制条并继续播放，否则退出播放器
 *
 * @param archiveId 文章归档ID
 * @param startIndex 起始播放的视频序号（从 0 开始，越界时取最近的有效序号）
 * @param onBack 退出播放器
 */
@Composable
fun PlayerScreen(
    archiveId: String,
    startIndex: Int,
    onBack: () -> Unit,
    viewModel: PlayerViewModel = viewModel(
        factory = ViewModelFactory(LocalContext.current.applicationContext as android.app.Application)
    )
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(archiveId) {
        viewModel.load(archiveId)
    }

    when (val state = uiState) {
        is PlayerUiState.Ready -> PlayerContent(
            initialVideos = state.videos,
            startIndex = startIndex.coerceIn(0, state.videos.lastIndex),
            onRefreshVideos = { viewModel.refreshVideos(archiveId) },
            onBack = onBack
        )

        PlayerUiState.Loading -> PlayerMessage(text = "加载中...", color = TextSecondary, onBack = onBack)
        is PlayerUiState.Error -> PlayerMessage(text = state.message, color = Color.Red, onBack = onBack)
    }
}

/**
 * 播放器加载中/失败时的整屏提示，返回键直接退出
 */
@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayerMessage(text: String, color: Color, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = color, fontSize = 16.sp)
    }
}

/**
 * 播放画面中央的提示文字（半透明黑底）
 *
 * @param text 提示内容
 * @param color 文字颜色
 */
@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayerNotice(text: String, color: Color) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 16.sp,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.7f))
                .padding(16.dp)
        )
    }
}

/**
 * 播放器主体：视频画面、控制条、快进/快退进度条和遥控器按键处理
 *
 * @param initialVideos 文章内的全部视频（至少一个）；视频链接被源站拒绝后会换成刷新后的链接
 * @param startIndex 起始播放的视频序号
 * @param onRefreshVideos 重新抓取视频链接，返回最新的全部视频；抓取失败或已刷新过时返回 null
 * @param onBack 退出播放器
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayerContent(
    initialVideos: List<VideoSource>,
    startIndex: Int,
    onRefreshVideos: suspend () -> List<VideoSource>?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var videos by remember { mutableStateOf(initialVideos) }
    var currentVideoIndex by remember { mutableIntStateOf(startIndex) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isRefreshingVideos by remember { mutableStateOf(false) }
    val controls = remember { PlayerControlsState(buildControlItems(videos.size)) }
    val seekPreview = remember { SeekPreviewState() }
    var isPlaybackActive by remember { mutableStateOf(true) }
    var playbackSpeed by remember { mutableFloatStateOf(DEFAULT_PLAYBACK_SPEED) }
    var playbackPositionMs by remember { mutableLongStateOf(0L) }
    var playbackDurationMs by remember { mutableLongStateOf(C.TIME_UNSET) }

    // 播放被源站以 HTTP 4xx 拒绝（视频链接过期）：重新抓取视频链接，用新链接从中断位置继续播放；
    // 刷新不成功（含本次已刷新过）时显示原错误
    val replayWithRefreshedVideos: (ExoPlayer, PlaybackException) -> Unit = { player, error ->
        val failedVideoIndex = currentVideoIndex
        val resumePositionMs = player.currentPosition
        isRefreshingVideos = true
        scope.launch {
            val refreshedVideos = onRefreshVideos()
            isRefreshingVideos = false
            if (refreshedVideos == null) {
                errorMessage = "播放出错: ${error.localizedMessage}"
                return@launch
            }
            videos = refreshedVideos
            val videoIndex = currentVideoIndex.coerceIn(0, refreshedVideos.lastIndex)
            currentVideoIndex = videoIndex
            Log.d(TAG, "视频链接已刷新，重新播放: ${videoIndex + 1}/${refreshedVideos.size}")
            player.playVideo(
                refreshedVideos[videoIndex],
                startPositionMs = if (videoIndex == failedVideoIndex) resumePositionMs else C.TIME_UNSET
            )
            player.setPlaybackSpeed(playbackSpeed)
        }
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .build()
            .apply {
                playVideo(videos[startIndex])
                Log.d(TAG, "播放视频: ${startIndex + 1}/${videos.size}")

                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        Log.e(TAG, "播放出错: ${error.errorCodeName}", error)
                        if (isRejectedByServer(error)) {
                            replayWithRefreshedVideos(this@apply, error)
                        } else {
                            errorMessage = "播放出错: ${error.localizedMessage}"
                        }
                    }

                    override fun onEvents(player: Player, events: Player.Events) {
                        if (events.containsAny(
                                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                                Player.EVENT_PLAYBACK_STATE_CHANGED
                            )
                        ) {
                            isPlaybackActive =
                                player.playWhenReady && player.playbackState != Player.STATE_ENDED
                        }
                    }
                })
            }
    }

    // 纯视频画面，不显示任何控制条/按钮；遥控器操控完全由 Compose 层处理
    val playerView = remember {
        PlayerView(context).apply {
            player = exoPlayer
            useController = false
            isFocusable = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
        }
    }
    val containerFocusRequester = remember { FocusRequester() }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    // 应用进入后台（如按 Home 键）时暂停播放，避免后台继续出声
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) exoPlayer.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 进入页面后主动获取焦点，确保遥控器按键由本页面处理
    LaunchedEffect(Unit) {
        containerFocusRequester.requestFocusWhenAttached()
    }

    // 控制条无操作 3 秒后自动隐藏；期间每次按键都会重置计时
    LaunchedEffect(controls.isVisible, controls.interactionCount) {
        if (controls.isVisible) {
            delay(CONTROLS_AUTO_HIDE_MS)
            controls.hide()
        }
    }

    // 快进/快退进度条在最后一次操作后保持一小段时间再隐藏；期间每次快进/快退都会重置计时
    LaunchedEffect(seekPreview.isVisible, seekPreview.seekCount) {
        if (seekPreview.isVisible) {
            delay(SEEK_PREVIEW_HIDE_MS)
            seekPreview.hide()
        }
    }

    // 控制条显示时由控制条自带进度，不再同时显示快进/快退进度条
    LaunchedEffect(controls.isVisible) {
        Log.d(TAG, if (controls.isVisible) "控制条显示" else "控制条隐藏")
        if (controls.isVisible) seekPreview.hide()
    }

    LaunchedEffect(seekPreview.isVisible) {
        Log.d(TAG, if (seekPreview.isVisible) "快进进度条显示" else "快进进度条隐藏")
    }

    // 读取播放器当前位置和总时长
    val syncPlaybackProgress: () -> Unit = {
        playbackPositionMs = exoPlayer.currentPosition
        playbackDurationMs = exoPlayer.duration
    }

    // 控制条或快进/快退进度条显示期间定时刷新播放进度
    val isProgressVisible = controls.isVisible || seekPreview.isVisible
    LaunchedEffect(isProgressVisible) {
        while (isProgressVisible) {
            syncPlaybackProgress()
            delay(PROGRESS_UPDATE_INTERVAL_MS)
        }
    }

    // 返回键：控制条显示时只关闭控制条并继续播放，否则退出播放器
    BackHandler {
        handleBackKey(
            controls = controls,
            onResumePlayback = {
                if (shouldResumePlayback(exoPlayer.playWhenReady, exoPlayer.playbackState)) {
                    exoPlayer.play()
                }
            },
            onExit = onBack
        )
    }

    // 应用选中的倍速；暂停状态下选择倍速后自动继续播放
    val selectPlaybackSpeed: (Float) -> Unit = { speed ->
        exoPlayer.setPlaybackSpeed(speed)
        playbackSpeed = speed
        if (!exoPlayer.playWhenReady) exoPlayer.play()
        Log.d(TAG, "倍速播放: ${formatPlaybackSpeed(speed)}")
    }

    // 切换到上一个/下一个视频：沿用当前倍速，已到两端时不切换
    val switchVideo: (Int) -> Unit = { direction ->
        adjacentVideoIndex(currentVideoIndex, videos.size, direction)?.let { targetIndex ->
            Log.d(TAG, "切换视频: ${currentVideoIndex + 1} → ${targetIndex + 1}/${videos.size}")
            currentVideoIndex = targetIndex
            errorMessage = null
            playbackPositionMs = 0L
            playbackDurationMs = C.TIME_UNSET
            exoPlayer.playVideo(videos[targetIndex])
            exoPlayer.setPlaybackSpeed(playbackSpeed)
        }
    }

    // 当前视频自然播放完毕后自动播放下一个视频；最后一个视频播完后停留在结束状态
    DisposableEffect(exoPlayer) {
        val autoPlayNextListener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (shouldAutoPlayNext(
                        playWhenReady = exoPlayer.playWhenReady,
                        playbackState = playbackState,
                        currentIndex = currentVideoIndex,
                        videoCount = videos.size
                    )
                ) {
                    Log.d(TAG, "当前视频播放完毕，自动播放下一个视频")
                    switchVideo(DIRECTION_DOWN)
                }
            }
        }
        exoPlayer.addListener(autoPlayNextListener)
        onDispose { exoPlayer.removeListener(autoPlayNextListener) }
    }

    // 快进/快退：立即同步进度；控制条隐藏时显示屏幕下方的进度条
    val seekBy: (Long) -> Unit = { offsetMs ->
        exoPlayer.seekBy(offsetMs)
        syncPlaybackProgress()
        if (!controls.isVisible) seekPreview.show()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onKeyEvent { keyEvent ->
                val nativeEvent = keyEvent.nativeKeyEvent
                // 仅在按下时执行动作；抬起事件同样消费，避免同一次按键被处理两次
                val isKeyDown = nativeEvent.action == KeyEvent.ACTION_DOWN
                // 控制条显示期间，任意按键都重置自动隐藏计时
                if (isKeyDown && controls.isVisible) controls.registerInteraction()
                val isHandled = when (nativeEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        handleDirectionKey(
                            controls, DIRECTION_LEFT, isKeyDown, nativeEvent.repeatCount, seekBy
                        )
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        handleDirectionKey(
                            controls, DIRECTION_RIGHT, isKeyDown, nativeEvent.repeatCount, seekBy
                        )
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_UP -> {
                        handleVideoSwitchKey(
                            DIRECTION_UP, isKeyDown, nativeEvent.repeatCount, switchVideo
                        )
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        handleVideoSwitchKey(
                            DIRECTION_DOWN, isKeyDown, nativeEvent.repeatCount, switchVideo
                        )
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        // 长按产生的重复按下事件不重复触发确认动作
                        if (isKeyDown && nativeEvent.repeatCount == 0) {
                            handleConfirmKey(
                                controls = controls,
                                onTogglePlayPause = { exoPlayer.togglePlayPause() },
                                onSpeedSelected = selectPlaybackSpeed,
                                onSwitchVideo = switchVideo
                            )
                        }
                        true
                    }

                    else -> false
                }
                isHandled
            }
            .focusRequester(containerFocusRequester)
            .focusable()
    ) {
        // ExoPlayer 视频视图
        AndroidView(
            factory = { playerView },
            update = { },
            modifier = Modifier.fillMaxSize()
        )

        // 控制条：进度条、上一个/下一个视频、播放/暂停按钮、倍速档位；
        // 控制条隐藏时，快进/快退期间在屏幕下方显示进度条
        if (controls.isVisible) {
            PlayerControlBar(
                isPlaying = isPlaybackActive,
                positionMs = playbackPositionMs,
                durationMs = playbackDurationMs,
                selectedSpeed = playbackSpeed,
                items = controls.items,
                focusedIndex = controls.focusedIndex,
                videoIndex = currentVideoIndex,
                videoCount = videos.size,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        } else if (seekPreview.isVisible) {
            SeekProgressBar(
                positionMs = playbackPositionMs,
                durationMs = playbackDurationMs,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // 错误提示；视频链接重新抓取期间显示刷新提示
        errorMessage?.let { message -> PlayerNotice(text = message, color = Color.Red) }
        if (isRefreshingVideos) {
            PlayerNotice(text = REFRESHING_VIDEOS_MESSAGE, color = TextSecondary)
        }
    }
}
