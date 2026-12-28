package com.mimitv.ui.common

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

/** 请求焦点时最多等待的帧数（焦点节点需等待布局完成后才会附着） */
private const val FOCUS_REQUEST_MAX_FRAMES = 20

/**
 * 等待焦点节点附着后请求焦点。
 *
 * 页面内容和列表项在布局完成后才会附着焦点节点，过早调用 [FocusRequester.requestFocus] 会抛出异常，
 * 这里按帧重试，直到请求成功或达到最大帧数。
 *
 * @return 是否成功请求到焦点
 */
suspend fun FocusRequester.requestFocusWhenAttached(): Boolean {
    repeat(FOCUS_REQUEST_MAX_FRAMES) {
        withFrameNanos { }
        if (runCatching { requestFocus() }.isSuccess) return true
    }
    return false
}
