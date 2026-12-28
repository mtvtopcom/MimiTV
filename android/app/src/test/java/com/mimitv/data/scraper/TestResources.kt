package com.mimitv.data.scraper

/**
 * 读取 test/resources 下的夹具文件
 *
 * @param path 相对 resources 根目录的路径，如 template/template_list_page.html
 * @return 文件文本
 */
internal fun readTestResource(path: String): String {
    val stream = requireNotNull(Thread.currentThread().contextClassLoader?.getResourceAsStream(path)) {
        "missing test resource: $path"
    }
    return stream.bufferedReader().use { it.readText() }
}
