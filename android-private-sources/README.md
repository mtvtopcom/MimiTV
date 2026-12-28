# android-private-sources（本地私有源扩展点）

本目录用于放置**不提交到公开仓库**的私有数据源实现。

## 目录约定

```text
android-private-sources/
└── src/main/java/
    └── com/mimitv/private_sources/PrivateSourceScraperProviderImpl.kt
```

`android/app/build.gradle.kts` 已自动将该目录加入 `main` 源集。  
文件存在时会参与编译；不存在时不影响公开仓库构建。

## 接入步骤

1. 在 `src/main/java/com/mimitv/private_sources/` 下创建 `PrivateSourceScraperProviderImpl.kt`
2. 实现 `PrivateSourceScraperProvider` 接口并返回私有 `SourceScraper` 列表
3. 使用 `ContentSource.create(...)` 定义私有源
4. 运行 `./gradlew :app:testDebugUnitTest` 验证

## 示例（可复制）

```kotlin
package com.mimitv.private_sources

import com.mimitv.data.scraper.PrivateSourceScraperProvider
import com.mimitv.data.scraper.SourceScraper
import com.mimitv.data.source.ContentSource

class PrivateSourceScraperProviderImpl : PrivateSourceScraperProvider {
    override fun provideScrapers(): List<SourceScraper> {
        val privateSource = ContentSource.create(
            id = "private_demo",
            displayName = "私有演示源",
            hasCategoryPages = true,
            relativePathTemplate = "/video/{id}",
            detailPathTemplate = "/video/{id}"
        )
        return listOf(
            // TODO: 返回你的私有 SourceScraper 实现
        )
    }
}
```

> 建议：私有模块内直接复用 `TemplateSourceScraper` 快速搭建，再逐步替换为站点专属逻辑。
