# MimiTV Android 客户端（公开版）

## 项目概况

MimiTV Android 客户端基于 Kotlin + Jetpack Compose for TV + ExoPlayer 构建。  
公开仓库默认仅保留示例数据源，确保可运行、可二次开发且不包含私有站点规则。

## 目录结构（节选）

```text
app/src/main/java/com/mimitv/
├── data/
│   ├── db/                 # Room 缓存
│   ├── model/              # 数据模型
│   ├── repository/         # 仓库层
│   ├── scraper/            # 数据源抓取接口与实现（示例源 + 模板）
│   └── source/             # 内容源定义与偏好存储
└── ui/                     # TV 界面

docs/
└── source-scraper-standard.md
```

## 快速启动

```bash
unset GRADLE_USER_HOME
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 数据源说明

- 默认源：`示例源`（`ExampleSourceScraper`）
- 新增源模板：`XxxSourceScraper` + `TemplateSourceScraper`
- 私有扩展点：`../android-private-sources/src/main/java`
- 私有提供器约定类：`com.mimitv.private_sources.PrivateSourceScraperProviderImpl`
- 接入规范：`docs/source-scraper-standard.md`

## 发布约定

- 公开仓库仅保留示例源
- 私有业务源应放在私有仓库或私有模块，通过 `SourceScraper` 标准接口接入

---

## 开发日志

### 2026-12-28 10:10 v1.10.0 - 标准化抓取接口落地

**会话目的**: 将数据源抓取逻辑抽象为标准接口，形成统一接入规范

**完成的主要任务**:
1. 新增 `SourceScraper` 标准接口
2. 新增 `SourceScraperContract` 契约清洗层
3. `ContentScraperHub` 改为注册表路由
4. 新增接入文档 `docs/source-scraper-standard.md`

**修改的文件**:
- `app/src/main/java/com/mimitv/data/scraper/SourceScraper.kt`
- `app/src/main/java/com/mimitv/data/scraper/SourceScraperContract.kt`
- `app/src/main/java/com/mimitv/data/scraper/ContentScraperHub.kt`
- `docs/source-scraper-standard.md`
- `android/Readme.md`

### 2026-12-28 10:49 v1.10.3 - 私有模块接入点（android-private-sources）

**会话目的**: 在公开仓库保持示例源的前提下，提供可插拔私有模块接入能力，便于本地恢复业务源而不泄露到 GitHub

**完成的主要任务**:
1. `ContentSource` 从枚举升级为可注册模型，支持私有源动态注入
2. 新增 `PrivateSourceScraperProvider` / `PrivateSourceIntegration`，按约定类名反射加载本地私有源提供器
3. `BuiltInSourceScrapers` 改为“公开源 + 私有源”合并注册（同 id 后者覆盖）
4. `ContentScraperHub` 增加可选源列表与统一契约清洗，适配私有源注入
5. `app/build.gradle.kts` 增加私有源码目录扩展点：`../android-private-sources/src/main/java`
6. 新增 `android-private-sources/README.md`（私有模块接入说明）与 `.gitkeep`
7. 更新 `.gitignore`，忽略私有源码目录内容，避免误提交

**修改的文件**:
- `app/src/main/java/com/mimitv/data/source/ContentSource.kt`
- `app/src/main/java/com/mimitv/data/scraper/PrivateSourceIntegration.kt`
- `app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`
- `app/src/main/java/com/mimitv/data/scraper/ContentScraperHub.kt`
- `app/src/main/java/com/mimitv/data/repository/ArticleRepository.kt`
- `app/src/main/java/com/mimitv/ui/home/HomeViewModel.kt`
- `app/build.gradle.kts`
- `../android-private-sources/README.md`
- `../android-private-sources/src/main/java/.gitkeep`
- `../.gitignore`
- `docs/source-scraper-standard.md`
- `android/Readme.md`

### 2026-12-28 10:36 v1.10.2 - 公开仓库脱敏与示例源发布结构

**会话目的**: 项目即将发布到 GitHub，分离现有业务源，公开仓库仅保留示例源

**完成的主要任务**:
1. 新增可运行的 `ExampleSourceScraper`（公开默认源）
2. 新增可直接复制的 `XxxSourceScraper` 实例模板
3. `BuiltInSourceScrapers` 仅注册示例源
4. 删除业务源实现与对应测试夹具，保留公开模板与通用测试
5. 重写公开文档，移除业务源历史信息

**修改的文件**:
- `app/src/main/java/com/mimitv/data/scraper/ExampleSourceScraper.kt`
- `app/src/main/java/com/mimitv/data/scraper/XxxSourceScraper.kt`
- `app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`
- `app/src/main/java/com/mimitv/data/source/ContentSource.kt`
- `app/src/main/java/com/mimitv/data/source/SourcePreferences.kt`
- `docs/source-scraper-standard.md`
- `android/Readme.md`

### 2026-12-28 10:56 v1.10.4 - 发布到 GitHub 远程仓库

**会话目的**: 将公开版 Android 工程随主仓库一起发布到 `https://github.com/mtvtopcom/MimiTV.git`

**完成的主要任务**:
1. 本地 Git 初始化并完成公开版首个提交
2. 配置远程仓库并推送 `main` 分支
3. 校验远程跟踪关系与发布结果

**修改的文件**:
- 无 Android 业务代码改动（发布动作）
- `android/Readme.md`

### 2026-12-28 11:05 v1.10.5 - 发布标签 v1.0.0

**会话目的**: 为公开版 Android 工程对应仓库创建首个发布标签 `v1.0.0`

**完成的主要任务**:
1. 检查本地与远程标签冲突（确认无 `v1.0.0`）
2. 在提交 `0b2aab2` 上创建注解标签 `v1.0.0`
3. 推送标签到 GitHub 远程
4. 校验远程标签存在与指向提交一致

**修改的文件**:
- 无 Android 业务代码改动（标签发布动作）
- `android/Readme.md`

### 2026-12-28 14:18 v1.10.8 - 智能体提示词与数据源打包修复

**会话目的**: 提供可直接复制给智能体的提示词，让仓库使用者自动生成可用的 source.json

**完成的主要任务**:
1. 新增 `sources/AGENT_PROMPT.md`，规则与实际解析代码一致
2. 新增 `SourceFolderConfigTest`，可校验全部站点配置，并可联网校验指定站点
3. 修复 v1.10.7 导致 release 构建失败的问题，改用 AGP 生成资源接口打包配置
4. 补充混淆规则，避免 release 包中 source.json 解析与反射加载失效
5. 保留 id `example`，`_example` 改为纯模板，避免覆盖内置示例源

**修改的文件**:
- `app/src/test/java/com/mimitv/data/scraper/SourceFolderConfigTest.kt`（新增）
- `app/src/main/java/com/mimitv/data/scraper/SourceFolderLoader.kt`
- `app/build.gradle.kts`
- `app/proguard-rules.pro`
- `docs/source-scraper-standard.md`
- `android/Readme.md`

### 2026-12-28 13:11 v1.10.7 - sources/ 文件夹数据源插件体系

**会话目的**: 建立"即放即用"数据源插件体系，每个站点一个文件夹配置，编译时自动打包

**完成的主要任务**:
1. 新增 `SourceFolderLoader.kt` — 扫描 assets/sources/ 下的 source.json 配置，解析为 SourceScraper 注册
2. 改造 `BuiltInSourceScrapers.kt` — 新增 `initFolderSources(context)` 方法，三层加载合并（代码源 + 文件夹源 + 私有源）
3. 更新 `ContentScraperHub.init()` — 初始化时先调用文件夹源加载
4. 新增 Gradle `copySourcesToAssets` Copy 任务 — 编译前自动将 `sources/*/source.json` 复制到 assets
5. 新增 `SourceFolderLoaderTest.kt` — JSON 解析单元测试
6. 更新数据源接入规范文档 — 新增 sources/ 文件夹方式接入章节

**修改的文件**:
- 新增 `app/src/main/java/com/mimitv/data/scraper/SourceFolderLoader.kt`
- 新增 `app/src/test/java/com/mimitv/data/scraper/SourceFolderLoaderTest.kt`
- 新增 `app/src/test/resources/source_folder/example_source.json`
- 修改 `app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`
- 修改 `app/src/main/java/com/mimitv/data/scraper/ContentScraperHub.kt`
- 修改 `app/build.gradle.kts`
- 修改 `docs/source-scraper-standard.md`
- 修改 `android/Readme.md`

### 2026-12-28 12:55 v1.10.6 - 发布标签 v1.0.1

**会话目的**: 在保留 `v1.0.0` 的前提下，为当前最新提交创建增量标签 `v1.0.1`

**完成的主要任务**:
1. 检查本地与远程无 `v1.0.1` 标签冲突
2. 创建注解标签 `v1.0.1`
3. 推送标签到 GitHub 远程
4. 更新发布与协同日志

**修改的文件**:
- 无 Android 业务代码改动（标签发布动作）
- `android/Readme.md`
