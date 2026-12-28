# MimiTV

## 项目概况

MimiTV 是一个面向大屏场景的内容浏览与播放器项目，包含：

- `android/`：Android TV 客户端（公开仓库核心）
- `backend/`：后端实验代码（可选）

当前公开版本默认仅包含示例数据源实现，不包含业务私有源规则。

## 目录结构

```text
mimitv/
├── android/                   ← Android TV 客户端
│   ├── app/
│   └── docs/
├── sources/                   ← 数据源文件夹（即放即用）
│   ├── AGENT_PROMPT.md        ← 给智能体的提示词（自动生成 source.json）
│   ├── _example/              ← 配置模板（随代码提交，不打包）
│   │   └── source.json
│   └── README.md
├── android-private-sources/   ← 私有源代码扩展点（本地私有）
├── backend/                   ← 后端实验代码（可选）
├── AGENT_MESSAGE_BOARD.md
└── Readme.md
```

## Android 构建

```bash
cd android
unset GRADLE_USER_HOME
./gradlew :app:assembleDebug
```

## 数据源接入

- 标准接口：`android/app/src/main/java/com/mimitv/data/scraper/SourceScraper.kt`
- 接入规范：`android/docs/source-scraper-standard.md`
- 示例源：`ExampleSourceScraper`
- 模板源：`XxxSourceScraper` + `TemplateSourceScraper`
- 私有模块接入点：`android-private-sources/src/main/java`

## 发布策略（GitHub 公开仓库）

- 仅保留示例源代码与模板骨架
- 业务源请放在私有仓库/私有模块，通过同一 `SourceScraper` 接口接入
- 协同记录统一写入 `AGENT_MESSAGE_BOARD.md`

---

## 开发日志

### 2026-12-28 10:00 v1.9.3 - 多智能体协同留言板

**会话目的**: 在项目根目录建立多智能体协同留言板，统一任务、锁、交接与决策记录

**完成的主要任务**:
1. 新增 `AGENT_MESSAGE_BOARD.md`
2. 建立任务看板、文件锁、交接区、ADR 结构
3. 新增守卫脚本 `tools/validate_agent_board.py`

**修改的文件**:
- `AGENT_MESSAGE_BOARD.md`
- `tools/validate_agent_board.py`
- `Readme.md`

### 2026-12-28 10:36 v1.10.2 - 公开仓库脱敏与示例源结构

**会话目的**: 项目即将发布到 GitHub，分离现有业务源，公开仓库只保留示例源

**完成的主要任务**:
1. 新增 `ExampleSourceScraper` 与 `XxxSourceScraper` 模板实例
2. 切换默认注册源为示例源
3. 删除业务源实现与对应测试夹具
4. 重写公开文档，移除业务源历史信息
5. 更新多智能体留言板，补齐本次协同记录

**修改的文件**:
- `android/app/src/main/java/com/mimitv/data/scraper/ExampleSourceScraper.kt`
- `android/app/src/main/java/com/mimitv/data/scraper/XxxSourceScraper.kt`
- `android/app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`
- `android/app/src/main/java/com/mimitv/data/source/ContentSource.kt`
- `android/docs/source-scraper-standard.md`
- `android/Readme.md`
- `AGENT_MESSAGE_BOARD.md`
- `Readme.md`

### 2026-12-28 10:56 v1.10.4 - 发布到 GitHub 仓库

**会话目的**: 将当前公开版项目发布到 GitHub 仓库 `https://github.com/mtvtopcom/MimiTV.git`

**完成的主要任务**:
1. 初始化 Git 仓库（`main` 分支）并提交公开版代码
2. 配置远程 `origin` 为目标 GitHub 仓库
3. 推送 `main` 到远程并建立跟踪分支
4. 校验远程地址与本地状态

**修改的文件**:
- 无业务代码改动（发布动作）
- 更新 `AGENT_MESSAGE_BOARD.md`
- 更新 `Readme.md`
- 更新 `android/Readme.md`

### 2026-12-28 11:05 v1.10.5 - 创建发布标签 v1.0.0

**会话目的**: 在已发布的 `main` 分支上创建并推送首个发布标签 `v1.0.0`

**完成的主要任务**:
1. 校验本地与远程不存在同名标签 `v1.0.0`
2. 基于提交 `0b2aab2` 创建注解标签 `v1.0.0`（`Release v1.0.0`）
3. 推送标签到远程仓库 `origin`
4. 校验远程标签存在并指向对应提交

**修改的文件**:
- 无业务代码改动（标签发布动作）
- 更新 `AGENT_MESSAGE_BOARD.md`
- 更新 `Readme.md`
- 更新 `android/Readme.md`

### 2026-12-28 14:18 v1.10.8 - 智能体提示词与数据源打包修复

**会话目的**: 提供可直接复制给智能体的提示词，让仓库使用者自动生成可用的 source.json

**完成的主要任务**:
1. 新增 `sources/AGENT_PROMPT.md`，规则与实际解析代码一致
2. 新增 `SourceFolderConfigTest`，可校验全部站点配置，并可联网校验指定站点
3. 修复 v1.10.7 导致 release 构建失败的问题，改用 AGP 生成资源接口打包配置
4. 补充混淆规则，避免 release 包中 source.json 解析与反射加载失效
5. 保留 id `example`，`_example` 改为纯模板，避免覆盖内置示例源

**修改的文件**:
- `sources/AGENT_PROMPT.md`（新增）
- `sources/README.md`
- `sources/_example/source.json`
- `android/app/src/test/java/com/mimitv/data/scraper/SourceFolderConfigTest.kt`（新增）
- `android/app/src/main/java/com/mimitv/data/scraper/SourceFolderLoader.kt`
- `android/app/build.gradle.kts`
- `android/app/proguard-rules.pro`
- `android/docs/source-scraper-standard.md`
- `.gitignore`
- `Readme.md`
- `android/Readme.md`
- `AGENT_MESSAGE_BOARD.md`

### 2026-12-28 13:11 v1.10.7 - 实现 sources/ 文件夹数据源插件体系

**会话目的**: 建立"即放即用"的数据源文件夹插件体系，大多数站点只需 JSON 配置、少数特殊站点可用自定义代码，编译时自动打包到 APK

**完成的主要任务**:
1. 创建 `sources/` 目录结构与 `_example/source.json` 示例配置
2. 新增 `SourceFolderLoader.kt` — 扫描 assets/sources/ 解析 JSON 并自动注册为 SourceScraper
3. 新增 Gradle `copySourcesToAssets` 任务 — 编译前将 sources/ 复制到 assets
4. 改造 `BuiltInSourceScrapers.kt` — 合并代码源 + 文件夹源 + 私有源
5. 更新 `ContentScraperHub.init()` — 初始化时加载文件夹源
6. 更新 `.gitignore` — 只提交 `_example/` 和 `README.md`，私有源文件夹不入库
7. 新增 `SourceFolderLoaderTest.kt` 单元测试
8. 更新数据源接入规范文档、根 Readme、协同留言板

**修改的文件**:
- 新增 `sources/_example/source.json`
- 新增 `sources/README.md`
- 新增 `android/app/src/main/java/com/mimitv/data/scraper/SourceFolderLoader.kt`
- 新增 `android/app/src/test/java/com/mimitv/data/scraper/SourceFolderLoaderTest.kt`
- 新增 `android/app/src/test/resources/source_folder/example_source.json`
- 修改 `android/app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`
- 修改 `android/app/src/main/java/com/mimitv/data/scraper/ContentScraperHub.kt`
- 修改 `android/app/build.gradle.kts`
- 修改 `.gitignore`
- 修改 `android/docs/source-scraper-standard.md`
- 修改 `Readme.md`
- 修改 `android/Readme.md`
- 修改 `AGENT_MESSAGE_BOARD.md`

### 2026-12-28 12:55 v1.10.6 - 创建发布标签 v1.0.1

**会话目的**: 在当前最新提交上创建增量版本标签 `v1.0.1`，保留 `v1.0.0` 不变

**完成的主要任务**:
1. 校验本地与远程不存在标签 `v1.0.1`
2. 基于当前 `main` 最新提交创建注解标签 `v1.0.1`（`Release v1.0.1`）
3. 推送标签到 GitHub 远程仓库
4. 补齐发布日志与协同记录

**修改的文件**:
- 无业务代码改动（标签发布动作）
- 更新 `AGENT_MESSAGE_BOARD.md`
- 更新 `Readme.md`
- 更新 `android/Readme.md`

### 2026-12-28 10:49 v1.10.3 - 私有模块接入点落地（android-private-sources）

**会话目的**: 在公开仓库不包含业务源的前提下，提供可插拔私有模块接入能力，支持本地恢复私有源并继续沿用统一接口

**完成的主要任务**:
1. `ContentSource` 升级为可动态注册模型，支持私有源注入
2. 新增私有提供器接口与反射加载入口：`PrivateSourceScraperProvider` / `PrivateSourceIntegration`
3. `BuiltInSourceScrapers` 合并公开源与私有源（同 id 覆盖）
4. `ContentScraperHub` 支持动态可选源列表并统一契约清洗
5. Gradle 主源集增加私有目录扩展点：`../android-private-sources/src/main/java`
6. 新增 `android-private-sources/README.md` 与 `.gitkeep`，并在 `.gitignore` 忽略私有源码内容
7. 更新 Android 与根文档，补齐协同留言板记录

**修改的文件**:
- `android/app/src/main/java/com/mimitv/data/source/ContentSource.kt`
- `android/app/src/main/java/com/mimitv/data/scraper/PrivateSourceIntegration.kt`
- `android/app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`
- `android/app/src/main/java/com/mimitv/data/scraper/ContentScraperHub.kt`
- `android/app/src/main/java/com/mimitv/data/repository/ArticleRepository.kt`
- `android/app/src/main/java/com/mimitv/ui/home/HomeViewModel.kt`
- `android/app/build.gradle.kts`
- `android-private-sources/README.md`
- `android-private-sources/src/main/java/.gitkeep`
- `.gitignore`
- `android/docs/source-scraper-standard.md`
- `android/Readme.md`
- `AGENT_MESSAGE_BOARD.md`
- `Readme.md`
