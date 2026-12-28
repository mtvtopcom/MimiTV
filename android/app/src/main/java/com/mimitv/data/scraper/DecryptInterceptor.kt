package com.mimitv.data.scraper

import android.util.Log
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

/**
 * OkHttp 拦截器 — 自动解密源站加密图片
 *
 * 工作流程：
 * 1. 拦截对源站 CDN 的图片请求
 * 2. 下载加密数据
 * 3. AES-CBC 解密（已是明文图片则原样使用）
 * 4. 返回带正确 Content-Type 的图片响应体
 *
 * 解密失败时抛出 [IOException]，使图片加载器按失败处理（可重试），
 * 不会把无效数据写入磁盘缓存而导致该图片永久无法显示。
 *
 * 配合 Coil（图片加载库）使用，对 UI 层完全透明
 */
class DecryptInterceptor : Interceptor {

    companion object {
        private const val TAG = "DecryptInterceptor"
        private val IMAGE_JPEG = "image/jpeg".toMediaType()
        private val IMAGE_PNG = "image/png".toMediaType()
        private val IMAGE_GIF = "image/gif".toMediaType()
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url.toString()

        // 只处理需要解密的源站图片
        if (!ImageDecryptor.needsDecrypt(url)) {
            return chain.proceed(request)
        }

        val response = chain.proceed(request)
        if (!response.isSuccessful) return response

        val body = response.body ?: return response
        val encrypted = body.bytes()

        val imageBytes = ImageDecryptor.decrypt(encrypted)
        if (imageBytes == null) {
            Log.w(TAG, "解密失败（${encrypted.size} bytes，HTTP ${response.code}）: $url")
            throw IOException("图片解密失败: $url")
        }
        if (imageBytes !== encrypted) {
            Log.d(TAG, "图片解密成功: ${encrypted.size} → ${imageBytes.size} bytes")
        }

        val mediaType = detectMediaType(imageBytes)
        return response.newBuilder()
            .removeHeader("Content-Length")
            .header("Content-Type", mediaType.toString())
            .body(imageBytes.toResponseBody(mediaType))
            .build()
    }

    /**
     * 根据文件头检测 MIME 类型
     * @param data 图片字节数组
     * @return PNG / GIF 之外一律按 JPEG 处理
     */
    private fun detectMediaType(data: ByteArray): MediaType {
        return when {
            data.size >= 4 && data[0] == 0x89.toByte() && data[1] == 0x50.toByte() -> IMAGE_PNG
            data.size >= 3 && data[0] == 0x47.toByte() && data[1] == 0x49.toByte() -> IMAGE_GIF
            else -> IMAGE_JPEG
        }
    }
}
