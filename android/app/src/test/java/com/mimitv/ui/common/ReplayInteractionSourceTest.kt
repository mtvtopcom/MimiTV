package com.mimitv.ui.common

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [ReplayInteractionSource] 单元测试
 * 覆盖“订阅者晚于焦点事件启动”这一导致焦点样式丢失的场景
 */
class ReplayInteractionSourceTest {

    private companion object {
        /** 判定“没有事件到达”的等待时间（毫秒） */
        const val NO_EVENT_TIMEOUT_MS = 200L

        /** 判定“事件已到达”的最长等待时间（毫秒） */
        const val EVENT_TIMEOUT_MS = 2_000L

        /** 与 [ReplayInteractionSource] 的重放容量保持一致 */
        const val REPLAY_CAPACITY = 16
    }

    @Test
    fun `默认交互源不缓存事件，晚订阅者收不到先前的焦点事件`() {
        runBlocking {
            val source = MutableInteractionSource()
            source.tryEmit(FocusInteraction.Focus())

            val received = withTimeoutOrNull(NO_EVENT_TIMEOUT_MS) { source.interactions.first() }

            assertNull(received)
        }
    }

    @Test
    fun `带重放缓存的交互源让晚订阅者收到先前的焦点事件`() {
        runBlocking {
            val source = ReplayInteractionSource()
            val focus = FocusInteraction.Focus()
            source.tryEmit(focus)

            val received = withTimeout(EVENT_TIMEOUT_MS) { source.interactions.first() }

            assertSame(focus, received)
        }
    }

    @Test
    fun `晚订阅者按发生顺序收到焦点与失焦事件`() {
        runBlocking {
            val source = ReplayInteractionSource()
            val focus = FocusInteraction.Focus()
            val unfocus = FocusInteraction.Unfocus(focus)
            source.emit(focus)
            source.emit(unfocus)

            val received = withTimeout(EVENT_TIMEOUT_MS) { source.interactions.take(2).toList() }

            assertEquals(listOf<Interaction>(focus, unfocus), received)
        }
    }

    @Test
    fun `缓存只保留最近的事件且发送始终成功`() {
        runBlocking {
            val source = ReplayInteractionSource()
            val emitted = List(REPLAY_CAPACITY + 4) { FocusInteraction.Focus() }

            val allAccepted = emitted.all { source.tryEmit(it) }
            val received = withTimeout(EVENT_TIMEOUT_MS) {
                source.interactions.take(REPLAY_CAPACITY).toList()
            }

            assertTrue(allAccepted)
            assertEquals(emitted.takeLast(REPLAY_CAPACITY), received)
        }
    }

    @Test
    fun `已订阅的收集器实时收到新事件`() {
        runBlocking {
            val source = ReplayInteractionSource()
            val focus = FocusInteraction.Focus()
            // UNDISPATCHED 保证收集器在发送事件之前已完成订阅
            val pending = async(start = CoroutineStart.UNDISPATCHED) { source.interactions.first() }

            source.emit(focus)

            assertSame(focus, withTimeout(EVENT_TIMEOUT_MS) { pending.await() })
        }
    }
}
