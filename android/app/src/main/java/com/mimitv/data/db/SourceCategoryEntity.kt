package com.mimitv.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * 内容源的二级分类导航缓存
 *
 * 以 (source, path) 联合主键去重；按 [sortOrder] 还原源站导航里的顺序，各内容源互相隔离
 */
@Entity(
    tableName = "source_categories",
    primaryKeys = ["source", "path"]
)
data class SourceCategoryEntity(
    /** 内容源标识（如 example） */
    @ColumnInfo(name = "source")
    val source: String,

    /** 分类列表页的站内路径，如 /category/demo */
    @ColumnInfo(name = "path")
    val path: String,

    /** 分类名称 */
    @ColumnInfo(name = "name")
    val name: String,

    /** 在源站导航中的顺序（从 0 开始） */
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,

    /** 缓存时间戳（毫秒） */
    @ColumnInfo(name = "cached_at")
    val cachedAt: Long = System.currentTimeMillis()
)
