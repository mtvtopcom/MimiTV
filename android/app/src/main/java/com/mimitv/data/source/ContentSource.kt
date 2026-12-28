package com.mimitv.data.source

/**
 * 内容数据源定义。
 *
 * 公开仓库只内置 [EXAMPLE]，私有模块可通过 [registerCustomSources] 注入更多源。
 */
class ContentSource private constructor(
    val id: String,
    val displayName: String,
    val hasCategoryPages: Boolean,
    private val relativePathTemplate: String,
    private val detailPathTemplate: String
) {

    init {
        require(id.isNotBlank()) { "source id 不能为空" }
        require(displayName.isNotBlank()) { "source displayName 不能为空" }
        require(relativePathTemplate.isNotBlank()) { "relativePathTemplate 不能为空" }
        require(detailPathTemplate.isNotBlank()) { "detailPathTemplate 不能为空" }
    }

    /**
     * 生成该源文章的相对路径（缓存主键的一部分）。
     *
     * 模板示例：`/demo/{id}`、`/archives/{id}/`。
     */
    fun relativePath(archiveId: String): String =
        renderPath(relativePathTemplate, archiveId)

    /**
     * 拼接详情页完整 URL。
     */
    fun detailUrl(baseUrl: String, archiveId: String): String =
        baseUrl.trimEnd('/') + renderPath(detailPathTemplate, archiveId)

    override fun toString(): String = "ContentSource(id=$id, displayName=$displayName)"

    override fun equals(other: Any?): Boolean =
        other is ContentSource && other.id == id

    override fun hashCode(): Int = id.hashCode()

    private fun renderPath(template: String, archiveId: String): String {
        val normalizedId = archiveId.trim().ifBlank { archiveId }
        val replaced = template.replace(TEMPLATE_ID, normalizedId)
        return when {
            replaced.startsWith("/") -> replaced
            else -> "/$replaced"
        }
    }

    companion object {
        private const val TEMPLATE_ID = "{id}"

        /** 公开仓库默认示例源。 */
        val EXAMPLE: ContentSource = create(
            id = "example",
            displayName = "示例源",
            hasCategoryPages = false,
            relativePathTemplate = "/demo/{id}",
            detailPathTemplate = "/demo/{id}"
        )

        private val builtInSources = linkedMapOf(EXAMPLE.id to EXAMPLE)
        private val customSources = linkedMapOf<String, ContentSource>()

        /**
         * 创建一个源定义（不会自动注册）。
         */
        @JvmStatic
        fun create(
            id: String,
            displayName: String,
            hasCategoryPages: Boolean = false,
            relativePathTemplate: String,
            detailPathTemplate: String = relativePathTemplate
        ): ContentSource = ContentSource(
            id = id.trim(),
            displayName = displayName.trim(),
            hasCategoryPages = hasCategoryPages,
            relativePathTemplate = relativePathTemplate.trim(),
            detailPathTemplate = detailPathTemplate.trim()
        )

        /**
         * 注册私有自定义源（按 id 去重，后写覆盖同 id）。
         */
        @Synchronized
        fun registerCustomSources(sources: List<ContentSource>) {
            customSources.clear()
            sources.forEach { source ->
                if (source.id !in builtInSources) {
                    customSources[source.id] = source
                }
            }
        }

        /**
         * 可选源列表（内置 + 私有模块注入）。
         */
        @Synchronized
        fun availableSources(): List<ContentSource> =
            (builtInSources.values + customSources.values).toList()

        /**
         * 按 id 解析数据源；未知值回退到示例源。
         */
        @Synchronized
        fun fromId(id: String?): ContentSource =
            availableSources().firstOrNull { it.id == id } ?: EXAMPLE
    }
}
