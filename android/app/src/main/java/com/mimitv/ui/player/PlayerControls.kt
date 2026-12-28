package com.mimitv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.mimitv.ui.theme.AccentPink
import com.mimitv.ui.theme.TextPrimary
import com.mimitv.ui.theme.TextSecondary
import java.util.Locale

/** 正常播放倍速 */
internal const val DEFAULT_PLAYBACK_SPEED = 1f

/** 可选播放倍速：1× 为正常速度，其余为加速档位 */
internal val PLAYBACK_SPEED_OPTIONS: List<Float> =
    listOf(DEFAULT_PLAYBACK_SPEED, 1.2f, 1.5f, 1.75f, 2f, 2.25f, 2.5f, 3f, 4f)

/** 方向：向左（快退、选中项左移、上一个视频） */
internal const val DIRECTION_LEFT = -1

/** 方向：向右（快进、选中项右移、下一个视频） */
internal const val DIRECTION_RIGHT = 1

/** 方向：向上（点击切换到上一个视频）；数值与 [DIRECTION_LEFT] 一致，可直接用于计算相邻视频 */
internal const val DIRECTION_UP = -1

/** 方向：向下（点击切换到下一个视频）；数值与 [DIRECTION_RIGHT] 一致，可直接用于计算相邻视频 */
internal const val DIRECTION_DOWN = 1

/** 快进/快退进度条的无障碍描述（同时便于自动化测试定位） */
internal const val SEEK_PROGRESS_BAR_DESCRIPTION = "快进快退进度条"

private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L

/** 控制条背景渐变：中段位置及其不透明度，用于保证时间文字在明亮画面上清晰可读 */
private const val BAR_SCRIM_MID_STOP = 0.4f
private const val BAR_SCRIM_MID_ALPHA = 0.75f

/** 控制条背景渐变底部的不透明度 */
private const val BAR_SCRIM_END_ALPHA = 0.92f

/** 无法切换（已是第一个/最后一个视频）的按钮图标透明度 */
private const val DISABLED_ICON_ALPHA = 0.35f

private val BarHorizontalPadding = 48.dp
private val BarTopPadding = 48.dp
private val BarBottomPadding = 24.dp
private val SeekBarTopPadding = 32.dp
private val BarItemSpacing = 6.dp
private val BarSectionSpacing = 16.dp
private val ControlButtonSize = 48.dp
private val ControlIconSize = 28.dp
private val VideoIndexHorizontalPadding = 4.dp
private val SpeedChipHeight = 36.dp
private val SpeedChipMinWidth = 42.dp
private val SpeedChipHorizontalPadding = 8.dp
private val ProgressBarHeight = 6.dp
private val FocusBorderWidth = 2.dp
private val TimeFontSize = 16.sp
private val LabelFontSize = 18.sp

private val ControlContainerColor = Color.White.copy(alpha = 0.12f)
private val ProgressTrackColor = Color.White.copy(alpha = 0.3f)
private val ChipShape = RoundedCornerShape(percent = 50)

/**
 * 控制条中可被遥控器选中的项
 */
internal sealed interface ControlItem {
    /** 上一个视频（仅文章含多个视频时存在） */
    data object PreviousVideo : ControlItem

    /** 播放/暂停 */
    data object PlayPause : ControlItem

    /** 下一个视频（仅文章含多个视频时存在） */
    data object NextVideo : ControlItem

    /**
     * 倍速档位
     *
     * @param value 播放倍速
     */
    data class Speed(val value: Float) : ControlItem
}

/**
 * 按视频数量生成控制条选中项，顺序即界面从左到右的顺序。
 * 只有一个视频时没有上一个/下一个按钮。
 *
 * @param videoCount 文章内的视频总数
 * @return [上一个视频]、播放/暂停、[下一个视频]，其后依次为全部倍速档位
 */
internal fun buildControlItems(videoCount: Int): List<ControlItem> = buildList {
    val hasMultipleVideos = videoCount > 1
    if (hasMultipleVideos) add(ControlItem.PreviousVideo)
    add(ControlItem.PlayPause)
    if (hasMultipleVideos) add(ControlItem.NextVideo)
    PLAYBACK_SPEED_OPTIONS.forEach { add(ControlItem.Speed(it)) }
}

/**
 * 计算相邻视频的序号，两端不循环。
 *
 * @param currentIndex 当前视频序号（从 0 开始）
 * @param videoCount 视频总数
 * @param direction 切换方向，-1 上一个，1 下一个
 * @return 目标视频序号；已是第一个（向前）或最后一个（向后）时返回 null
 */
internal fun adjacentVideoIndex(currentIndex: Int, videoCount: Int, direction: Int): Int? {
    val targetIndex = currentIndex + direction
    return if (targetIndex in 0 until videoCount) targetIndex else null
}

/**
 * 控制条的确认键动作
 */
internal sealed interface ConfirmAction {
    /** 控制条未显示：切换播放/暂停，并显示控制条 */
    data object ToggleAndShowControls : ConfirmAction

    /** 控制条已显示且选中播放/暂停按钮：切换播放/暂停 */
    data object TogglePlayPause : ConfirmAction

    /**
     * 控制条已显示且选中某个倍速档位：应用该倍速
     *
     * @param speed 选中的播放倍速
     */
    data class SelectSpeed(val speed: Float) : ConfirmAction

    /**
     * 控制条已显示且选中上一个/下一个视频按钮：切换视频
     *
     * @param direction 切换方向，[DIRECTION_LEFT] 上一个，[DIRECTION_RIGHT] 下一个
     */
    data class SwitchVideo(val direction: Int) : ConfirmAction
}

/**
 * 根据控制条状态决定确认键的动作。
 *
 * @param controlsVisible 控制条是否正在显示
 * @param items 控制条选中项列表
 * @param focusedIndex 控制条当前选中项序号
 * @return 确认键应执行的动作；选中序号越界时按播放/暂停处理
 */
internal fun resolveConfirmAction(
    controlsVisible: Boolean,
    items: List<ControlItem>,
    focusedIndex: Int
): ConfirmAction {
    if (!controlsVisible) return ConfirmAction.ToggleAndShowControls
    return when (val item = items.getOrNull(focusedIndex)) {
        ControlItem.PreviousVideo -> ConfirmAction.SwitchVideo(DIRECTION_LEFT)
        ControlItem.NextVideo -> ConfirmAction.SwitchVideo(DIRECTION_RIGHT)
        is ControlItem.Speed -> ConfirmAction.SelectSpeed(item.value)
        ControlItem.PlayPause, null -> ConfirmAction.TogglePlayPause
    }
}

/**
 * 控制条选中项向左/右移动一格，两端不循环。
 *
 * @param currentIndex 当前选中项序号
 * @param direction 移动方向，-1 向左，1 向右
 * @param itemCount 选中项总数
 * @return 移动后的选中项序号，限制在 [0, itemCount - 1]
 */
internal fun moveControlFocus(currentIndex: Int, direction: Int, itemCount: Int): Int =
    (currentIndex + direction).coerceIn(0, itemCount - 1)

/**
 * 格式化播放倍速，整数倍速不带小数位，例如 1.2×、1.75×、2×。
 *
 * @param speed 播放倍速
 */
internal fun formatPlaybackSpeed(speed: Float): String {
    val speedText = if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()
    return "$speedText×"
}

/**
 * 格式化播放时间：不足 1 小时显示 mm:ss，否则显示 h:mm:ss。
 *
 * @param timeMs 毫秒数；负数（含未知时长）按 0 处理
 */
internal fun formatPlaybackTime(timeMs: Long): String {
    val totalSeconds = (timeMs / MILLIS_PER_SECOND).coerceAtLeast(0L)
    val hours = totalSeconds / SECONDS_PER_HOUR
    val minutes = totalSeconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * 计算播放进度比例。
 *
 * @param positionMs 当前播放位置（毫秒）
 * @param durationMs 视频总时长（毫秒）；未知或为 0 时返回 0
 * @return 限制在 [0, 1] 的进度比例
 */
internal fun playbackProgress(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

/**
 * 播放器控制条状态：是否显示、当前选中项、最近一次操作计数（用于重置自动隐藏计时）。
 *
 * @param items 控制条选中项列表，必须包含播放/暂停；默认为单个视频的控制条
 */
internal class PlayerControlsState(
    val items: List<ControlItem> = buildControlItems(videoCount = 1)
) {
    /** 播放/暂停按钮在 [items] 中的序号，显示控制条时默认选中它 */
    private val playPauseIndex: Int = items.indexOf(ControlItem.PlayPause)

    init {
        require(playPauseIndex >= 0) { "控制条选中项必须包含播放/暂停按钮" }
    }

    /** 控制条是否显示 */
    var isVisible by mutableStateOf(false)
        private set

    /** 当前选中项在 [items] 中的序号 */
    var focusedIndex by mutableIntStateOf(playPauseIndex)
        private set

    /** 控制条显示期间的操作计数，每次操作加 1，用于重置自动隐藏计时 */
    var interactionCount by mutableIntStateOf(0)
        private set

    /** 左/右键是否处于长按（已触发快退/快进）；松开时据此不再移动选中项 */
    var isDirectionKeyHeld: Boolean = false

    /** 显示控制条，选中项回到播放/暂停按钮 */
    fun show() {
        focusedIndex = playPauseIndex
        isVisible = true
        registerInteraction()
    }

    /** 隐藏控制条 */
    fun hide() {
        isVisible = false
    }

    /** 记录一次操作，重置自动隐藏计时 */
    fun registerInteraction() {
        interactionCount++
    }

    /**
     * 向左/右移动选中项
     *
     * @param direction 移动方向，-1 向左，1 向右
     */
    fun moveFocus(direction: Int) {
        focusedIndex = moveControlFocus(focusedIndex, direction, items.size)
    }
}

/**
 * 快进/快退进度条状态：控制条隐藏时，每次快进/快退都会显示屏幕下方的进度条，
 * 最后一次操作后保持一小段时间再自动隐藏。
 */
internal class SeekPreviewState {
    /** 进度条是否显示 */
    var isVisible by mutableStateOf(false)
        private set

    /** 显示期间的快进/快退次数，每次加 1，用于重置自动隐藏计时 */
    var seekCount by mutableIntStateOf(0)
        private set

    /** 显示进度条并记录一次快进/快退 */
    fun show() {
        isVisible = true
        seekCount++
    }

    /** 隐藏进度条 */
    fun hide() {
        isVisible = false
    }
}

/**
 * 播放器底部控制条：进度条、上一个/下一个视频按钮、播放/暂停按钮和倍速档位。
 * 选中项由遥控器按键驱动，本组件只负责展示。
 *
 * @param isPlaying 是否处于播放状态（决定显示播放还是暂停图标）
 * @param positionMs 当前播放位置（毫秒）
 * @param durationMs 视频总时长（毫秒），未知时传入负数
 * @param selectedSpeed 当前生效的播放倍速
 * @param items 选中项列表，顺序即界面从左到右的顺序
 * @param focusedIndex 当前选中项在 [items] 中的序号
 * @param videoIndex 当前播放的视频序号（从 0 开始）
 * @param videoCount 文章内的视频总数
 * @param modifier 外部修饰符
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun PlayerControlBar(
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    selectedSpeed: Float,
    items: List<ControlItem>,
    focusedIndex: Int,
    videoIndex: Int,
    videoCount: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    BAR_SCRIM_MID_STOP to Color.Black.copy(alpha = BAR_SCRIM_MID_ALPHA),
                    1f to Color.Black.copy(alpha = BAR_SCRIM_END_ALPHA)
                )
            )
            .padding(
                start = BarHorizontalPadding,
                end = BarHorizontalPadding,
                top = BarTopPadding,
                bottom = BarBottomPadding
            ),
        verticalArrangement = Arrangement.spacedBy(BarSectionSpacing)
    ) {
        ProgressRow(positionMs = positionMs, durationMs = durationMs)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BarItemSpacing)
        ) {
            val firstSpeedItem = items.firstOrNull { it is ControlItem.Speed }
            items.forEachIndexed { index, item ->
                val isFocused = focusedIndex == index
                when (item) {
                    ControlItem.PreviousVideo -> VideoSwitchButton(
                        icon = Icons.Filled.SkipPrevious,
                        description = "上一个视频",
                        isEnabled = adjacentVideoIndex(videoIndex, videoCount, DIRECTION_LEFT) != null,
                        isFocused = isFocused
                    )

                    ControlItem.PlayPause -> PlayPauseButton(isPlaying = isPlaying, isFocused = isFocused)

                    ControlItem.NextVideo -> {
                        VideoSwitchButton(
                            icon = Icons.Filled.SkipNext,
                            description = "下一个视频",
                            isEnabled = adjacentVideoIndex(videoIndex, videoCount, DIRECTION_RIGHT) != null,
                            isFocused = isFocused
                        )
                        Text(
                            text = "${videoIndex + 1}/$videoCount",
                            color = TextPrimary,
                            fontSize = LabelFontSize,
                            modifier = Modifier.padding(horizontal = VideoIndexHorizontalPadding)
                        )
                    }

                    is ControlItem.Speed -> {
                        if (item == firstSpeedItem) {
                            Spacer(modifier = Modifier.width(BarItemSpacing))
                            Text(text = "倍速", color = TextSecondary, fontSize = LabelFontSize)
                        }
                        SpeedChip(
                            label = formatPlaybackSpeed(item.value),
                            isSelected = item.value == selectedSpeed,
                            isFocused = isFocused
                        )
                    }
                }
            }
        }
    }
}

/**
 * 快进/快退进度条：控制条隐藏时长按左/右键快进、快退，在屏幕下方实时显示当前位置占整个视频的比例。
 *
 * @param positionMs 当前播放位置（毫秒）
 * @param durationMs 视频总时长（毫秒），未知时传入负数
 * @param modifier 外部修饰符
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun SeekProgressBar(
    positionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black.copy(alpha = BAR_SCRIM_END_ALPHA)
                )
            )
            .padding(
                start = BarHorizontalPadding,
                end = BarHorizontalPadding,
                top = SeekBarTopPadding,
                bottom = BarBottomPadding
            )
            .semantics { contentDescription = SEEK_PROGRESS_BAR_DESCRIPTION }
    ) {
        ProgressRow(positionMs = positionMs, durationMs = durationMs)
    }
}

/**
 * 进度行：当前时间、进度条、总时长
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ProgressRow(positionMs: Long, durationMs: Long) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BarSectionSpacing)
    ) {
        Text(text = formatPlaybackTime(positionMs), color = TextPrimary, fontSize = TimeFontSize)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(ProgressBarHeight)
                .clip(ChipShape)
                .background(ProgressTrackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = playbackProgress(positionMs, durationMs))
                    .background(AccentPink)
            )
        }
        Text(text = formatPlaybackTime(durationMs), color = TextSecondary, fontSize = TimeFontSize)
    }
}

/**
 * 播放/暂停按钮：圆形，选中时粉色填充并带白色描边
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayPauseButton(isPlaying: Boolean, isFocused: Boolean) {
    Box(
        modifier = Modifier
            .size(ControlButtonSize)
            .clip(CircleShape)
            .background(if (isFocused) AccentPink else ControlContainerColor)
            .focusBorder(isFocused = isFocused, shape = CircleShape)
            .semantics { contentDescription = if (isPlaying) "暂停" else "播放" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(ControlIconSize)
        )
    }
}

/**
 * 上一个/下一个视频按钮：与播放/暂停按钮同样式；已是第一个/最后一个视频时图标变暗，确认键不生效
 *
 * @param icon 按钮图标
 * @param description 无障碍描述
 * @param isEnabled 是否存在可切换的目标视频
 * @param isFocused 是否为遥控器当前选中项
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun VideoSwitchButton(
    icon: ImageVector,
    description: String,
    isEnabled: Boolean,
    isFocused: Boolean
) {
    Box(
        modifier = Modifier
            .size(ControlButtonSize)
            .clip(CircleShape)
            .background(if (isFocused) AccentPink else ControlContainerColor)
            .focusBorder(isFocused = isFocused, shape = CircleShape)
            .semantics {
                contentDescription = description
                if (!isEnabled) disabled()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isEnabled) TextPrimary else TextPrimary.copy(alpha = DISABLED_ICON_ALPHA),
            modifier = Modifier.size(ControlIconSize)
        )
    }
}

/**
 * 倍速档位：胶囊形；选中项（遥控器光标）粉色填充并带白色描边，当前生效的倍速文字为粉色加粗
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SpeedChip(label: String, isSelected: Boolean, isFocused: Boolean) {
    Box(
        modifier = Modifier
            .height(SpeedChipHeight)
            .widthIn(min = SpeedChipMinWidth)
            .clip(ChipShape)
            .background(if (isFocused) AccentPink else ControlContainerColor)
            .focusBorder(isFocused = isFocused, shape = ChipShape)
            .padding(horizontal = SpeedChipHorizontalPadding)
            .semantics(mergeDescendants = true) { selected = isSelected },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isFocused) TextPrimary else if (isSelected) AccentPink else TextSecondary,
            fontSize = LabelFontSize,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/**
 * 选中项描边：选中时显示白色描边，保持各按钮选中样式一致
 *
 * @param isFocused 是否为遥控器当前选中项
 * @param shape 描边形状
 */
private fun Modifier.focusBorder(isFocused: Boolean, shape: Shape): Modifier =
    if (isFocused) border(width = FocusBorderWidth, color = TextPrimary, shape = shape) else this
