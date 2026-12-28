package com.mimitv.data.scraper

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 图片解密器单元测试
 * 覆盖按域名判断是否需要解密、AES 解密往返、明文图片直通和解密失败
 */
class ImageDecryptorTest {

    private val jpegPrefix = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    private val pngPrefix = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

    /** 用与源站相同的参数加密，模拟 CDN 上存放的密文 */
    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec("f5d965df75336270".toByteArray(), "AES"),
            IvParameterSpec("97b60394abc2fbe1".toByteArray())
        )
        return cipher.doFinal(plain)
    }

    @Test
    fun `图片 CDN 域名下任意路径都需要解密`() {
        assertTrue(ImageDecryptor.needsDecrypt("https://pic.encrypted-cdn.example.com/upload_01/2026/12/a.jpg"))
        assertTrue(ImageDecryptor.needsDecrypt("https://pic.encrypted-cdn.example.com/new/2026/12/a.jpg"))
        assertTrue(ImageDecryptor.needsDecrypt("https://pic.encrypted-cdn.example.com/a.jpg?x=1"))
    }

    @Test
    fun `图片 CDN 主域名和其他子域名也需要解密且不区分大小写`() {
        assertTrue(ImageDecryptor.needsDecrypt("https://encrypted-cdn.example.com/a.jpg"))
        assertTrue(ImageDecryptor.needsDecrypt("https://img2.encrypted-cdn.example.com/a.jpg"))
        assertTrue(ImageDecryptor.needsDecrypt("https://PIC.ENCRYPTED-CDN.EXAMPLE.COM/a.jpg"))
    }

    @Test
    fun `其他域名不需要解密`() {
        assertFalse(ImageDecryptor.needsDecrypt("https://other-site.example.com/a.jpg"))
        assertFalse(ImageDecryptor.needsDecrypt("https://evilencrypted-cdn.example.com/a.jpg"))
        assertFalse(ImageDecryptor.needsDecrypt("https://pic.encrypted-cdn.example.com.evil.com/a.jpg"))
        assertFalse(ImageDecryptor.needsDecrypt("https://evil.com/pic.encrypted-cdn.example.com/a.jpg"))
    }

    @Test
    fun `空地址和非法地址不需要解密`() {
        assertFalse(ImageDecryptor.needsDecrypt(""))
        assertFalse(ImageDecryptor.needsDecrypt("not a url"))
        assertFalse(ImageDecryptor.needsDecrypt("https://pic encrypted-cdn.example.com/a.jpg"))
    }

    @Test
    fun `加密的图片可以还原为原始数据`() {
        val plain = jpegPrefix + ByteArray(100) { it.toByte() }

        val decrypted = ImageDecryptor.decrypt(encrypt(plain))

        assertArrayEquals(plain, decrypted)
    }

    @Test
    fun `加密的 PNG 图片同样可以还原`() {
        val plain = pngPrefix + ByteArray(37) { (it * 3).toByte() }

        assertArrayEquals(plain, ImageDecryptor.decrypt(encrypt(plain)))
    }

    @Test
    fun `已是明文图片的数据原样返回`() {
        val plain = jpegPrefix + ByteArray(20)

        assertSame(plain, ImageDecryptor.decrypt(plain))
    }

    @Test
    fun `长度不是 16 的整数倍的非图片数据解密失败返回空`() {
        assertNull(ImageDecryptor.decrypt(ByteArray(33) { 7 }))
    }

    @Test
    fun `空数据解密失败返回空`() {
        assertNull(ImageDecryptor.decrypt(ByteArray(0)))
    }

    @Test
    fun `能解密但结果不是图片时返回空`() {
        val notImage = "<html>error page</html>".toByteArray()

        assertNull(ImageDecryptor.decrypt(encrypt(notImage)))
    }

    @Test
    fun `按文件头识别 JPEG PNG GIF`() {
        assertTrue(ImageDecryptor.isValidImage(jpegPrefix))
        assertTrue(ImageDecryptor.isValidImage(pngPrefix))
        assertTrue(ImageDecryptor.isValidImage("GIF89a".toByteArray()))
    }

    @Test
    fun `过短或未知格式的数据不是有效图片`() {
        assertFalse(ImageDecryptor.isValidImage(byteArrayOf(0xFF.toByte(), 0xD8.toByte())))
        assertFalse(ImageDecryptor.isValidImage("<html>".toByteArray()))
        assertFalse(ImageDecryptor.isValidImage(ByteArray(0)))
    }
}
