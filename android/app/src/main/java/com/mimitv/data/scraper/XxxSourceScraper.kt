package com.mimitv.data.scraper

import com.mimitv.data.model.VIDEO_TYPE_HLS
import com.mimitv.data.source.ContentSource

/**
 * 可注册的新源实例模板。
 *
 * 使用方法：
 * 1. 复制本文件并改名为你的源（例如 `FooSourceScraper`）
 * 2. 按真实站点规则替换 baseUrl/路径/正则/选择器
 * 3. 在 `BuiltInSourceScrapers.all` 中注册
 *
 * 注意：本文件默认不注册，仅作为可编译示例骨架。
 */
private val XXX_SOURCE = ContentSource.create(
    id = "xxx_source",
    displayName = "待配置源",
    hasCategoryPages = true,
    relativePathTemplate = "/detail/{id}",
    detailPathTemplate = "/detail/{id}"
)

internal object XxxSourceScraper : SourceScraper by TemplateSourceScraper(
    definition = TemplateSourceDefinition(
        source = XXX_SOURCE,
        baseUrl = "https://example.com",
        listPathBuilder = { page, categoryPath ->
            val base = categoryPath.ifBlank { "/list" }
            if (page <= 1) base else "$base?page=$page"
        },
        detailPathBuilder = { archiveId -> "/detail/$archiveId" },
        archiveIdRegex = Regex("^/detail/([A-Za-z0-9_-]+)$"),
        categoryPathRegex = Regex("^/category/[A-Za-z0-9_-]+$"),
        selectors = TemplateSourceSelectors(
            listCardSelector = ".video-list .video-card",
            listCardLinkSelector = "a[href]",
            listCardTitleSelector = ".video-title",
            listCardCoverSelector = "img",
            listCardCoverAttr = "src",
            listCardCategorySelector = ".video-tag",
            navigationLinkSelector = ".sidebar .category-item[href]",
            paginationLinkSelector = ".pagination a[href]",
            detailImageSelector = ".detail-body img[src]",
            detailImageAttr = "src",
            detailVideoSelector = "video[src], video source[src]",
            detailVideoAttr = "src",
            detailVideoTypeAttr = "type",
            detailDescriptionSelector = ".detail-description",
            detailCategorySelector = ".breadcrumbs .category"
        ),
        defaultVideoType = VIDEO_TYPE_HLS,
        isVideoUrlStale = { false }
    )
)
