package com.mimitv.data.scraper

import android.util.Log
import java.net.URI
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 图片 AES 解密器
 * 源站图片经过 AES-CBC 加密存储，下载后需解密才能显示
 *
 * 加密参数（从源站 image.min.js 提取）：
 * - 算法: AES/CBC/PKCS5Padding
 * - Key:  f5d965df75336270 (16字节)
 * - IV:   97b60394abc2fbe1 (16字节)
 */
object ImageDecryptor {

    private const val TAG = "ImageDecryptor"

    private val KEY = "f5d965df75336270".toByteArray(Charsets.UTF_8)
    private val IV = "97b60394abc2fbe1".toByteArray(Charsets.UTF_8)

    private const val ALGORITHM = "AES"
    private const val TRANSFORMATION = "AES/CBC/PKCS5Padding"

    /** 加密图片所在 CDN 的主域名（及其子域名均属于该域名） */
    private const val ENCRYPTED_IMAGE_DOMAIN = "encrypted-cdn.example.com"

    /** JPEG 文件魔数 */
    private val JPEG_MAGIC = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

    /** PNG 文件魔数 */
    private val PNG_MAGIC = byteArrayOf(0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte())

    /** GIF 文件魔数 */
    private val GIF_MAGIC = "GIF".toByteArray(Charsets.UTF_8)

    /**
     * 解密图片数据
     * @param encrypted 加密的图片字节数组
     * @return 解密后的图片字节数组，失败返回 null
     */
    fun decrypt(encrypted: ByteArray): ByteArray? {
        // 如果已经是正常图片（未加密），直接返回
        if (isValidImage(encrypted)) return encrypted

        return try {
            val keySpec = SecretKeySpec(KEY, ALGORITHM)
            val ivSpec = IvParameterSpec(IV)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
            val decrypted = cipher.doFinal(encrypted)

            if (isValidImage(decrypted)) {
                decrypted
            } else {
                Log.w(TAG, "解密后数据不是有效图片格式")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "图片解密失败", e)
            null
        }
    }

    /**
     * 判断字节数组是否为已知图片格式
     * @param data 待检测的字节数组
     * @return 是否为有效图片
     */
    fun isValidImage(data: ByteArray): Boolean {
        if (data.size < 4) return false
        return data.startsWith(JPEG_MAGIC) ||
               data.startsWith(PNG_MAGIC) ||
               data.startsWith(GIF_MAGIC)
    }

    /**
     * 判断图片 URL 是否需要解密（按 CDN 域名判断，不依赖路径，避免 /new/ 等路径的图片漏解密）
     * 已是明文图片的响应会在 [decrypt] 中原样返回，因此域名范围放宽不会损坏图片
     * @param url 图片 URL
     * @return 是否需要解密
     */
    fun needsDecrypt(url: String): Boolean {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return false
        return host == ENCRYPTED_IMAGE_DOMAIN || host.endsWith(".$ENCRYPTED_IMAGE_DOMAIN")
    }

    /**
     * ByteArray 前缀匹配
     */
    private fun ByteArray.startsWith(prefix: ByteArray): Boolean {
        if (this.size < prefix.size) return false
        for (i in prefix.indices) {
            if (this[i] != prefix[i]) return false
        }
        return true
    }
}
