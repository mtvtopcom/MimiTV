package com.mimitv.ui.common

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

/** 重放缓存容量：足以覆盖组件挂载后、订阅者启动之前产生的焦点/按压事件 */
private const val INTERACTION_REPLAY_SIZE = 16

/**
 * 带重放缓存的交互源。
 *
 * 默认的 [MutableInteractionSource] 不缓存事件。焦点若在订阅者（TV Surface 内部的
 * collectIsFocusedAsState，首帧之后才开始收集）启动之前到达，Focus 事件会丢失，
 * 表现为节点已持有焦点却不显示焦点样式。缓存最近的事件后，晚订阅者可以还原当前状态。
 */
internal class ReplayInteractionSource : MutableInteractionSource {

    override val interactions = MutableSharedFlow<Interaction>(
        replay = INTERACTION_REPLAY_SIZE,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    override suspend fun emit(interaction: Interaction) {
        interactions.emit(interaction)
    }

    override fun tryEmit(interaction: Interaction): Boolean = interactions.tryEmit(interaction)
}

/**
 * 创建并记住带重放缓存的交互源，传给 TV Surface 的 interactionSource 参数
 *
 * @return 带重放缓存的 [MutableInteractionSource]
 */
@Composable
fun rememberReplayInteractionSource(): MutableInteractionSource = remember { ReplayInteractionSource() }
