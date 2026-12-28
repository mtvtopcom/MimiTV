# MimiTV 数据源接入规范（公开版）

## 1. 目标

该规范用于统一 MimiTV 的数据源接入方式，保证新增源在遵循同一接口后，可以直接进入现有播放链路：

```text
SourceScraper -> SourceScraperContract -> ContentScraperHub -> ArticleRepository -> Player
```

---

## 2. 接入方式概览

MimiTV 支持三种数据源接入方式（同 id 时的覆盖顺序见第 8 节）：

| 方式 | 适用场景 | 配置复杂度 | 需要编程 |
|------|---------|----------|---------|
| **sources/ 文件夹**（推荐） | 大多数常规 HTML 站点 | 只需 JSON 配置 | ❌ |
| **代码内置** | 需要特殊防护逻辑的站点 | 中等 | ✅ |
| **私有模块反射加载** | 不想暴露代码的私有源 | 中等 | ✅ |

---

## 3. sources/ 文件夹方式（推荐）

### 3.1 目录结构

```text
mimitv/
├── sources/                   ← 数据源文件夹（项目根目录）
│   ├── AGENT_PROMPT.md        ← 给智能体的提示词
│   ├── _example/              ← 配置模板（随代码仓库提交，不打包）
│   │   └── source.json
│   ├── mysite/                ← 你的站点（本地私有，不提交）
│   │   └── source.json
│   └── README.md
└── android/app/               ← Android 应用
```

### 3.2 使用步骤

1. 在 `sources/` 下创建一个以站点命名的文件夹
2. 在文件夹中创建 `source.json` 配置文件
3. 运行校验（可选联网，使用与 App 相同的解析代码）
4. 编译 APK → App 启动时自动加载

```bash
MIMITV_LIVE_SOURCE=mysite ./gradlew :app:testDebugUnitTest --tests "*SourceFolderConfigTest" --rerun -i
```

可以让智能体按 `sources/AGENT_PROMPT.md` 自动生成并校验配置。

### 3.3 source.json 完整字段说明

```json
{
  "id": "mysite",
  "displayName": "我的站点",
  "baseUrl": "https://mysite.example.com",
  "hasCategoryPages": true,

  "paths": {
    "relativePathTemplate": "/article/{id}",
    "detailPathTemplate": "/article/{id}",
    "listPathPattern": "{category}?page={page}",
    "detailPathPattern": "/article/{id}",
    "archiveIdRegex": "^/article/([A-Za-z0-9]+)$",
    "categoryPathRegex": "^/cat/\\d+$"
  },

  "selectors": {
    "listCardSelector": ".video-list .video-card",
    "listCardLinkSelector": "a[href]",
    "listCardTitleSelector": ".video-title",
    "listCardCoverSelector": "img",
    "listCardCoverAttr": "src",
    "listCardCategorySelector": ".video-tag",
    "navigationLinkSelector": ".sidebar a[href]",
    "paginationLinkSelector": ".pagination a[href]",
    "detailImageSelector": ".detail-body img[src]",
    "detailImageAttr": "src",
    "detailVideoSelector": "video[src], video source[src]",
    "detailVideoAttr": "src",
    "detailVideoTypeAttr": "type",
    "detailDescriptionSelector": ".description",
    "detailCategorySelector": ".breadcrumbs .category"
  },

  "options": {
    "defaultVideoType": "hls",
    "connectTimeoutMs": 10000,
    "userAgent": "..."
  },

  "customScraper": ""
}
```

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `id` | string | ✅ | 源唯一标识，不能使用保留值 `example` |
| `displayName` | string | ✅ | 显示名称 |
| `baseUrl` | string | ✅ | 站点根地址（不含尾斜杠） |
| `hasCategoryPages` | boolean | ❌ | 是否有分类页，默认 false |
| `paths.relativePathTemplate` | string | ✅ | 文章相对路径，`{id}` 为占位 |
| `paths.detailPathTemplate` | string | ❌ | 详情页路径，默认同 relativePathTemplate |
| `paths.listPathPattern` | string | ✅ | 列表页路径，`{page}` 为页码，`{category}` 为分类 |
| `paths.detailPathPattern` | string | ✅ | 详情页路径，`{id}` 为文章 ID |
| `paths.archiveIdRegex` | string | ✅ | 从链接提取 ID 的正则（第 1 组） |
| `paths.categoryPathRegex` | string | ❌ | 合法分类路径正则 |
| `selectors.*` | string | 视情况 | CSS 选择器（见字段名对应含义） |
| `options.defaultVideoType` | string | ❌ | `hls` 或 `mp4`，默认 `hls` |
| `options.connectTimeoutMs` | int | ❌ | 超时毫秒，默认 10000 |
| `options.userAgent` | string | ❌ | UA 字符串 |
| `customScraper` | string | ❌ | 自定义类全名，非空时用反射加载 |

### 3.4 编译时工作原理

```text
sources/mysite/source.json
    ↓ Gradle sync<Variant>SourceConfigs 任务（忽略下划线开头的文件夹）
assets/sources/mysite/source.json (打入 APK)
    ↓ App 启动时
SourceFolderLoader.loadFromAssets(context)
    ↓ 解析 JSON
TemplateSourceScraper(definition)
    ↓ 注册到
ContentScraperHub → 可选/可切换的数据源
```

### 3.5 少数站点需要自定义代码

在 `source.json` 中设置 `customScraper` 为自定义类全名：

```json
{
  "id": "special_site",
  "displayName": "特殊站点",
  "baseUrl": "https://special.example.com",
  "customScraper": "com.mimitv.scraper.SpecialSiteScraper"
}
```

自定义类必须实现 `SourceScraper` 接口，可以是 Kotlin object 或带无参构造函数的普通类。
代码放在 `android-private-sources/src/main/java/`；`sources/` 中只有 `source.json` 会被打包，Kotlin 文件不会参与编译。

---

## 4. 标准接口

核心接口：`app/src/main/java/com/mimitv/data/scraper/SourceScraper.kt`

```kotlin
interface SourceScraper {
    val source: ContentSource
    fun init(context: Context)
    fun currentBaseUrl(): String
    suspend fun fetchListPage(page: Int, categoryPath: String = ""): ScrapedPage?
    suspend fun fetchDetail(archiveId: String): ScrapedDetail?
    suspend fun refreshVideoSources(archiveId: String): List<VideoSource>?
    fun isVideoUrlStale(videoUrl: String): Boolean
}
```

---

## 5. 数据模型契约

路径：`app/src/main/java/com/mimitv/data/scraper/ScraperModels.kt`

- `ScrapedArticle`: 列表项基础信息
- `ScrapedDetail`: 详情页信息（图片/视频/描述/分类）
- `ScrapedCategory`: 分类导航项
- `ScrapedPage`: 分页结果

契约清洗器：`SourceScraperContract`

主要规则：
- 页码最小为 1，`totalPages >= page`
- 文章必须有 `archiveId` 和 `title`
- 视频只保留 `http(s)` 且类型归一为 `hls/mp4`
- 图片只保留可请求地址并去重

---

## 6. 代码内置源接入

### 6.1 示例源（公开仓库默认）

文件：`app/src/main/java/com/mimitv/data/scraper/ExampleSourceScraper.kt`

### 6.2 Xxx 源实例模板（直接复制）

文件：`app/src/main/java/com/mimitv/data/scraper/XxxSourceScraper.kt`

### 6.3 通用模板抓取器

文件：`app/src/main/java/com/mimitv/data/scraper/TemplateSourceScraper.kt`

---

## 7. 私有模块反射加载

公开仓库已内置反射加载入口：

- 接口：`PrivateSourceScraperProvider`
- 加载器：`PrivateSourceIntegration`
- 约定类名：`com.mimitv.private_sources.PrivateSourceScraperProviderImpl`

本地目录约定：

```text
android-private-sources/src/main/java/com/mimitv/private_sources/PrivateSourceScraperProviderImpl.kt
```

---

## 8. 数据源加载优先级

```text
1. ExampleSourceScraper (代码内置示例源)
2. SourceFolderLoader   (assets/sources/*.json 文件夹源)
3. PrivateSourceIntegration (反射加载私有模块)

同 id 后加载覆盖先加载 → 私有模块可替换任何公开源
```

---

## 9. 公开仓库约定

- `sources/_example/`、`sources/README.md`、`sources/AGENT_PROMPT.md` 随代码提交
- 其他 `sources/` 子文件夹被 `.gitignore` 排除
- `android-private-sources/src/main/java/` 被 `.gitignore` 排除
- 真实源保存在本地私有仓库

---

## 10. 测试建议

```bash
./gradlew :app:testDebugUnitTest
```

相关测试文件：
- `SourceFolderLoaderTest.kt` — JSON 字段映射测试
- `SourceFolderConfigTest.kt` — `sources/` 真实配置校验与联网校验
- `TemplateSourceScraperTest.kt` — 模板抓取器测试
- `SourceScraperContractTest.kt` — 契约清洗测试
- `ContentSourceTest.kt` — 源定义测试
