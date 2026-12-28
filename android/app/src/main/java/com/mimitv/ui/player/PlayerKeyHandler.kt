package com.mimitv.ui.player

import android.util.Log
import androidx.media3.common.Player

private const val TAG = "PlayerKeyHandler"

/** 快进/快退步进（毫秒） */
internal const val SEEK_INCREMENT_MS = 10_000L

/**
 * 处理左/右方向键。
 * 长按左/右键在控制条显示或隐藏时都只做快退/快进，不切换视频；视频切换通过控制条按钮或点击上/下键完成。
 * - 控制条隐藏：每次按下（含长按产生的重复事件）都快退/快进
 * - 控制条显示：单击在控制条各项间移动选中项（松开时生效）；长按仍为快退/快进
 *
 * @param controls 控制条状态
 * @param direction 方向，-1 为左（快退），1 为右（快进）
 * @param isKeyDown 是否为按下事件（false 为抬起事件）
 * @param repeatCount 按键重复次数，长按期间大于 0
 * @param onSeek 执行快进/快退，参数为偏移毫秒数（负数为快退）
 */
internal fun handleDirectionKey(
    controls: PlayerControlsState,
    direction: Int,
    isKeyDown: Boolean,
    repeatCount: Int,
    onSeek: (offsetMs: Long) -> Unit
) {
    val seekOffsetMs = direction * SEEK_INCREMENT_MS
    when {
        !controls.isVisible -> if (isKeyDown) onSeek(seekOffsetMs)

        isKeyDown && repeatCount > 0 -> {
            controls.isDirectionKeyHeld = true
            onSeek(seekOffsetMs)
        }

        isKeyDown -> controls.isDirectionKeyHeld = false

        else -> {
            if (!controls.isDirectionKeyHeld) {
                controls.moveFocus(direction)
                Log.d(TAG, "控制条选中项: ${controls.focusedIndex}")
            }
            controls.isDirectionKeyHeld = false
        }
    }
}

/**
 * 处理上/下方向键：点击切换到上一个/下一个视频。
 * 按下瞬间（repeatCount 为 0）立即切换；按住不放产生的重复事件忽略，
 * 因此长按也只会切换一次，不会连环跳过多个视频。
 *
 * @param direction 切换方向，[DIRECTION_UP] 上一个视频，[DIRECTION_DOWN] 下一个视频
 * @param isKeyDown 是否为按下事件（false 为抬起事件）
 * @param repeatCount 按键重复次数，长按期间大于 0
 * @param onSwitchVideo 执行视频切换，参数为切换方向
 */
internal fun handleVideoSwitchKey(
    direction: Int,
    isKeyDown: Boolean,
    repeatCount: Int,
    onSwitchVideo: (direction: Int) -> Unit
) {
    if (isKeyDown && repeatCount == 0) onSwitchVideo(direction)
}

/**
 * 判断当前视频播放结束后是否自动播放下一个视频：
 * 仅在自然播放到结尾（播放器处于结束状态且仍希望播放）时连播；
 * 用户暂停后手动拖到结尾不触发；已是最后一个视频时不连播。
 *
 * @param playWhenReady 播放器是否处于"准备好就播放"状态
 * @param playbackState 播放器状态，取值见 [Player.STATE_ENDED] 等
 * @param currentIndex 当前视频序号（从 0 开始）
 * @param videoCount 视频总数
 */
internal fun shouldAutoPlayNext(
    playWhenReady: Boolean,
    playbackState: Int,
    currentIndex: Int,
    videoCount: Int
): Boolean =
    playWhenReady &&
        playbackState == Player.STATE_ENDED &&
        adjacentVideoIndex(currentIndex, videoCount, DIRECTION_DOWN) != null

/**
 * 处理确认键：控制条隐藏时切换播放/暂停并显示控制条；
 * 控制条显示时，按选中项切换播放/暂停、应用倍速或切换视频。
 *
 * @param controls 控制条状态
 * @param onTogglePlayPause 切换播放/暂停
 * @param onSpeedSelected 选中倍速档位后的回调
 * @param onSwitchVideo 选中上一个/下一个视频按钮后的回调，参数为切换方向
 */
internal fun handleConfirmKey(
    controls: PlayerControlsState,
    onTogglePlayPause: () -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onSwitchVideo: (direction: Int) -> Unit
) {
    when (val action = resolveConfirmAction(controls.isVisible, controls.items, controls.focusedIndex)) {
        ConfirmAction.ToggleAndShowControls -> {
            onTogglePlayPause()
            controls.show()
        }

        ConfirmAction.TogglePlayPause -> onTogglePlayPause()
        is ConfirmAction.SelectSpeed -> onSpeedSelected(action.speed)
        is ConfirmAction.SwitchVideo -> onSwitchVideo(action.direction)
    }
}

/**
 * 处理返回键：控制条显示时只关闭控制条并继续播放，不退出播放器；控制条未显示时退出播放器。
 *
 * @param controls 控制条状态
 * @param onResumePlayback 控制条关闭后继续播放
 * @param onExit 退出播放器
 */
internal fun handleBackKey(
    controls: PlayerControlsState,
    onResumePlayback: () -> Unit,
    onExit: () -> Unit
) {
    if (controls.isVisible) {
        controls.hide()
        onResumePlayback()
    } else {
        onExit()
    }
}

/**
 * 判断关闭控制条后是否需要恢复播放：处于暂停时恢复；已播放结束的视频没有可继续的内容，不恢复。
 *
 * @param playWhenReady 播放器是否处于"准备好就播放"状态
 * @param playbackState 播放器状态，取值见 [Player.STATE_ENDED] 等
 */
internal fun shouldResumePlayback(playWhenReady: Boolean, playbackState: Int): Boolean =
    !playWhenReady && playbackState != Player.STATE_ENDED
