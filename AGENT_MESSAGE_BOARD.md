# MimiTV 多智能体协同留言板

> 用途：为多个智能体提供统一的任务协同、文件占用、交接与决策记录入口。  
> 原则：先登记后修改，先释放锁后结束，先校验后提交。

## 0) 产品化需求分析（本轮）

### 0.1 目标
- 建立可执行的多智能体协同机制，减少并发冲突与信息断层。
- 让任务拆分、占锁、交接、验收与冲突处理全部标准化。
- 引入自动化守卫，避免遗漏关键字段和过期锁。

### 0.2 范围
- 仅覆盖协同治理流程与工具，不改变业务功能逻辑。

### 0.3 验收标准
- [x] 机制1：任务切片标准已落地。
- [x] 机制2：文件锁具备 TTL 与心跳机制。
- [x] 机制3：统一 DoD 清单可执行。
- [x] 机制4：冲突处理协议可执行。
- [x] 机制5：自动化守卫脚本可运行。

## 1) 快速协作流程（30 秒）

1. 在“任务看板”新增或领取任务卡片，明确目标与验收标准。
2. 在“文件占用锁”登记将修改的文件（状态 `ACTIVE`）。
3. 开始开发；每 10 分钟更新一次心跳时间。
4. 完成后执行自动化守卫：`python3 tools/validate_agent_board.py`。
5. 补全 DoD，写入交接留言，释放文件锁（状态改为 `RELEASED`）。
6. 任务状态改为 `DONE` 或 `REVIEW`。

## 2) 任务切片标准（机制1）

### 2.1 切片原则
- 单任务单目标：一个 Task 只解决一个明确问题。
- 单任务单责任：一个 Task 只对应一个主责任模块。
- 可验证：必须有可执行验收标准与明确输出物。
- 可交接：中途可由其他智能体无缝接管。

### 2.2 任务卡片模板（必填）

```md
Task ID:
状态:
负责人:
目标:
验收标准:
关联文件:
开始时间:
更新时间:
```

## 3) 状态字典

- `TODO`：待领取
- `DOING`：进行中
- `BLOCKED`：被阻塞
- `REVIEW`：待复核
- `DONE`：已完成

## 4) 任务看板（实时）

| Task ID | 状态 | 负责人 | 目标 | 验收标准 | 关联文件 | 开始时间 | 更新时间 |
|---|---|---|---|---|---|---|---|
| BOARD-20261228-010 | DONE | Codex | 智能体提示词与数据源打包修复 | 提示词可直接复制使用，配置可联网校验，debug/release 均能打包站点配置 | `sources/AGENT_PROMPT.md`,`sources/README.md`,`sources/_example/source.json`,`android/app/src/test/java/com/mimitv/data/scraper/SourceFolderConfigTest.kt`,`android/app/src/main/java/com/mimitv/data/scraper/SourceFolderLoader.kt`,`android/app/build.gradle.kts`,`android/app/proguard-rules.pro`,`android/docs/source-scraper-standard.md`,`.gitignore`,`Readme.md`,`android/Readme.md`,`AGENT_MESSAGE_BOARD.md` | 2026-12-28 14:07 | 2026-12-28 14:18 |
| BOARD-20261228-009 | DONE | Codex | 实现 sources/ 文件夹数据源插件体系 | JSON 配置源可自动加载注册，示例源可切换，私有源文件夹不入库，编译时打入 APK，单测通过 | `sources/`,`SourceFolderLoader.kt`,`BuiltInSourceScrapers.kt`,`ContentScraperHub.kt`,`build.gradle.kts`,`.gitignore`,`android/docs/source-scraper-standard.md` | 2026-12-28 13:02 | 2026-12-28 13:11 |
| BOARD-20261228-008 | DONE | Codex | 创建并推送版本标签 v1.0.1 | 远程出现 `v1.0.1` 且不影响 `v1.0.0`，协同记录完成 | `.git`,`Readme.md`,`android/Readme.md`,`AGENT_MESSAGE_BOARD.md` | 2026-12-28 12:55 | 2026-12-28 12:58 |
| BOARD-20261228-007 | DONE | Codex | 创建并推送发布标签 v1.0.0 | 本地与远程标签一致可见，标签指向发布提交，协同记录完整 | `.git`,`Readme.md`,`android/Readme.md`,`AGENT_MESSAGE_BOARD.md` | 2026-12-28 11:05 | 2026-12-28 11:07 |
| BOARD-20261228-006 | DONE | Codex | 发布公开版仓库到 GitHub | 远程仓库创建/推送成功，main 分支已跟踪 origin/main | `.git`,`Readme.md`,`android/Readme.md`,`AGENT_MESSAGE_BOARD.md` | 2026-12-28 10:56 | 2026-12-28 10:58 |
| BOARD-20261228-005 | DONE | Codex | 落地私有模块接入点（android-private-sources） | 公开仓库默认示例源可运行，私有源可通过本地目录无侵入接入，留言板记录完整 | `android/app/src/main/java/com/mimitv/data/source/ContentSource.kt`,`android/app/src/main/java/com/mimitv/data/scraper/PrivateSourceIntegration.kt`,`android/app/build.gradle.kts`,`android-private-sources/README.md`,`AGENT_MESSAGE_BOARD.md` | 2026-12-28 10:49 | 2026-12-28 10:56 |
| BOARD-20261228-004 | DONE | Codex | 发布前脱敏，公开仓库仅保留示例源 | 主工程不再包含业务源实现/测试夹具，文档改为公开版，单测通过 | `android/app/src/main/java/com/mimitv/data/scraper/*`,`android/docs/source-scraper-standard.md`,`android/Readme.md`,`Readme.md` | 2026-12-28 10:20 | 2026-12-28 10:36 |
| BOARD-20261228-003 | DONE | Codex | 标准化双源接口与开发规范落地 | 标准接口、契约清洗、注册路由、规范文档与单测全部完成 | `android/app/src/main/java/com/mimitv/data/scraper/*`,`android/docs/source-scraper-standard.md`,`android/Readme.md`,`Readme.md` | 2026-12-28 10:10 | 2026-12-28 10:20 |
| BOARD-20261228-001 | DONE | Codex | 建立多智能体协同留言板 | 留言板具备任务看板、文件锁、交接区、ADR 区 | `AGENT_MESSAGE_BOARD.md` | 2026-12-28 10:00 | 2026-12-28 10:00 |
| BOARD-20261228-002 | DONE | Codex | 落地 5 个协同机制 | 5 个机制全部文档化且自动校验脚本可运行通过 | `AGENT_MESSAGE_BOARD.md`,`tools/validate_agent_board.py`,`Readme.md` | 2026-12-28 10:02 | 2026-12-28 10:10 |

## 5) 文件占用锁（TTL，机制2）

| 锁ID | 文件路径 | 占用人 | 原因 | 开始时间 | TTL(分钟) | 到期时间 | 心跳时间 | 状态 |
|---|---|---|---|---|---|---|---|---|
| LOCK-20261228-016 | `sources/AGENT_PROMPT.md`,`sources/README.md`,`sources/_example/source.json`,`android/app/src/test/java/com/mimitv/data/scraper/SourceFolderConfigTest.kt`,`android/app/src/main/java/com/mimitv/data/scraper/SourceFolderLoader.kt`,`android/app/build.gradle.kts`,`android/app/proguard-rules.pro`,`android/docs/source-scraper-standard.md`,`.gitignore`,`Readme.md`,`android/Readme.md`,`AGENT_MESSAGE_BOARD.md` | Codex | 新增智能体提示词并修复打包问题 | 2026-12-28 14:07 | 60 | 2026-12-28 15:07 | 2026-12-28 14:18 | RELEASED |
| LOCK-20261228-015 | `sources/`,`SourceFolderLoader.kt`,`BuiltInSourceScrapers.kt`,`ContentScraperHub.kt`,`build.gradle.kts`,`.gitignore`,`android/docs/source-scraper-standard.md`,`SourceFolderLoaderTest.kt` | Codex | 实现 sources/ 文件夹插件体系 | 2026-12-28 13:02 | 60 | 2026-12-28 14:02 | 2026-12-28 13:11 | RELEASED |
| LOCK-20261228-014 | `.git`,`Readme.md`,`android/Readme.md`,`AGENT_MESSAGE_BOARD.md` | Codex | 创建 v1.0.1 标签并补齐发布日志 | 2026-12-28 12:55 | 30 | 2026-12-28 13:25 | 2026-12-28 12:58 | RELEASED |
| LOCK-20261228-013 | `.git`,`Readme.md`,`android/Readme.md`,`AGENT_MESSAGE_BOARD.md` | Codex | 创建发布标签并补齐协同发布记录 | 2026-12-28 11:05 | 30 | 2026-12-28 11:35 | 2026-12-28 11:07 | RELEASED |
| LOCK-20261228-012 | `.git`,`Readme.md`,`android/Readme.md`,`AGENT_MESSAGE_BOARD.md` | Codex | 执行发布并补齐协同记录 | 2026-12-28 10:56 | 30 | 2026-12-28 11:26 | 2026-12-28 10:58 | RELEASED |
| LOCK-20261228-011 | `AGENT_MESSAGE_BOARD.md`,`Readme.md`,`android/Readme.md` | Codex | 同步本轮私有模块接入点协同记录与日志 | 2026-12-28 10:55 | 30 | 2026-12-28 11:25 | 2026-12-28 10:56 | RELEASED |
| LOCK-20261228-010 | `android-private-sources/README.md`,`android-private-sources/src/main/java/.gitkeep`,`android/app/build.gradle.kts`,`android/docs/source-scraper-standard.md` | Codex | 新增私有模块目录约定与构建接入点 | 2026-12-28 10:52 | 30 | 2026-12-28 11:22 | 2026-12-28 10:55 | RELEASED |
| LOCK-20261228-009 | `android/app/src/main/java/com/mimitv/data/source/ContentSource.kt`,`android/app/src/main/java/com/mimitv/data/scraper/PrivateSourceIntegration.kt`,`android/app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`,`android/app/src/main/java/com/mimitv/data/scraper/ContentScraperHub.kt` | Codex | 动态源注册与私有提供器反射加载 | 2026-12-28 10:49 | 30 | 2026-12-28 11:19 | 2026-12-28 10:54 | RELEASED |
| LOCK-20261228-008 | `AGENT_MESSAGE_BOARD.md` | Codex | 补齐协同记录，避免多智能体信息断层 | 2026-12-28 10:33 | 30 | 2026-12-28 11:03 | 2026-12-28 10:36 | RELEASED |
| LOCK-20261228-007 | `android/Readme.md`,`Readme.md`,`android/docs/source-scraper-standard.md` | Codex | 文档公开版脱敏与规范更新 | 2026-12-28 10:27 | 30 | 2026-12-28 10:57 | 2026-12-28 10:35 | RELEASED |
| LOCK-20261228-006 | `android/app/src/test/java/com/mimitv/data/scraper/*`,`android/app/src/test/resources/*`,`android/app/src/test/java/com/mimitv/data/repository/*` | Codex | 清理业务源测试与夹具，保留公开示例测试 | 2026-12-28 10:24 | 30 | 2026-12-28 10:54 | 2026-12-28 10:34 | RELEASED |
| LOCK-20261228-005 | `android/app/src/main/java/com/mimitv/data/scraper/*`,`android/app/src/main/java/com/mimitv/data/source/*`,`android/app/src/main/java/com/mimitv/ui/home/HomeViewModel.kt` | Codex | 新增示例源与 Xxx 模板，切换公开默认源 | 2026-12-28 10:20 | 30 | 2026-12-28 10:50 | 2026-12-28 10:33 | RELEASED |
| LOCK-20261228-001 | `AGENT_MESSAGE_BOARD.md` | Codex | 落地 5 个协同机制 | 2026-12-28 10:02 | 30 | 2026-12-28 10:32 | 2026-12-28 10:08 | RELEASED |
| LOCK-20261228-002 | `tools/validate_agent_board.py` | Codex | 新增自动化守卫脚本 | 2026-12-28 10:04 | 30 | 2026-12-28 10:34 | 2026-12-28 10:09 | RELEASED |
| LOCK-20261228-003 | `Readme.md` | Codex | 追加本次会话开发日志 | 2026-12-28 10:09 | 30 | 2026-12-28 10:39 | 2026-12-28 10:10 | RELEASED |

### 5.1 锁规则
- 默认 `TTL(分钟)=30`，最长不超过 120。
- `ACTIVE` 锁每 10 分钟必须更新“心跳时间”。
- 锁到期自动视为 `EXPIRED`，其他智能体可按冲突协议接管。
- 一次任务允许多个文件锁，但必须逐个登记。

## 6) 完成定义（DoD，机制3）

### 6.1 DoD 清单（全部满足才可 DONE）
- [ ] 改动文件：已在任务卡和交接留言中列出真实路径。
- [ ] 自动化检查：已执行最小必要检查并记录结果。
- [ ] 风险与回滚：已说明风险点与回滚路径。
- [ ] 交接留言：已写明目标、进展、验证、阻塞与协助项。

### 6.2 DONE 准入规则
- 任务状态改为 `DONE` 前，必须完成 DoD 四项。
- DoD 任一项缺失，任务状态只能是 `DOING` 或 `REVIEW`。

## 7) 冲突处理协议（机制4）

### 7.1 锁冲突（同文件）
1. 后到智能体不得直接改文件，先在交接区登记冲突。
2. 若前置锁为 `ACTIVE` 且未过期：后到智能体转为 `REVIEW` 或协助任务。
3. 若前置锁 `EXPIRED`：后到智能体可接管，新增锁并记录接管原因。

### 7.2 合并冲突（已改同文件不同区块）
1. 以“先锁先写 + 验收标准优先”作为合并基线。
2. 无法自动合并时，提交到“决策记录（ADR）”并指定裁决人。
3. 裁决后 1 个工作单元内同步任务看板与交接区。

### 7.3 决策冲突（方案分歧）
1. 先给出对比：目标收益、风险、影响范围、回滚成本。
2. 未达成一致时，保持最小可行方案（KISS）优先落地。
3. 最终方案必须记录到 ADR，禁止口头约定。

## 8) 交接留言区（按时间倒序追加）

### [2026-12-28 14:18][Codex][DONE][BOARD-20261228-010]
- 目标：提供给智能体的提示词，并保证其生成的 source.json 可用。
- 当前进展：提示词、校验测试与打包修复已完成，尚未提交和推送。
- 计划修改文件：见任务看板 BOARD-20261228-010。
- 已修改文件：同上。
- 验证结果：
  - 本地模拟站点联网校验通过（列表、翻页、分类、视频地址）
  - 全量单测通过；debug 与 release APK 均包含站点 source.json
  - 未在真机上验证切换数据源与播放
- 阻塞/风险：
  - 更正 BOARD-20261228-009：当时 release 构建失败，且 `_example` 实际不会打包进 APK，均已处理。
  - 公开仓库的图片解密相关代码与测试中仍有私有域名，待负责人决定处理方式。
  - 回滚：还原上述文件即可，不涉及数据库。
- 需要其他智能体协助：
  - 新增站点时按 `sources/AGENT_PROMPT.md` 执行。

### [2026-12-28 13:11][Codex][DONE][BOARD-20261228-009]
- 目标：实现"即放即用"数据源文件夹插件体系，让大多数站点只靠 JSON 配置即可接入。
- 当前进展：已完成全部功能开发、单测验证与文档更新。
- 计划修改文件：
  - `sources/_example/source.json`（新增）
  - `sources/README.md`（新增）
  - `android/app/src/main/java/com/mimitv/data/scraper/SourceFolderLoader.kt`（新增）
  - `android/app/src/test/java/com/mimitv/data/scraper/SourceFolderLoaderTest.kt`（新增）
  - `android/app/src/test/resources/source_folder/example_source.json`（新增）
  - `android/app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`（修改）
  - `android/app/src/main/java/com/mimitv/data/scraper/ContentScraperHub.kt`（修改）
  - `android/app/build.gradle.kts`（修改）
  - `.gitignore`（修改）
  - `android/docs/source-scraper-standard.md`（修改）
  - `Readme.md`（修改）
  - `android/Readme.md`（修改）
  - `AGENT_MESSAGE_BOARD.md`（修改）
- 已修改文件：
  - 上述全部文件已完成
- 验证结果：
  - `./gradlew :app:testDebugUnitTest` 全量通过
  - `./gradlew :app:copySourcesToAssets` 验证生成路径正确：`build/generated/sources-assets/sources/_example/source.json`
  - `.gitignore` 验证：`_example/` 和 `README.md` 会入库，私有源文件夹不会入库
- 阻塞/风险：
  - 文件夹方式的 JSON 源不支持防护逻辑（PoW/签名等），需要自定义代码的站点应使用 `customScraper` 字段。
- 需要其他智能体协助：
  - 新增站点时只需在 `sources/` 下创建文件夹并放入 `source.json`，编译即可。

### [2026-12-28 12:58][Codex][DONE][BOARD-20261228-008]
- 目标：在不改动既有 `v1.0.0` 的前提下创建并推送 `v1.0.1` 标签。
- 当前进展：标签创建、推送与校验已完成，发布日志已补齐。
- 计划修改文件：
  - `.git`（标签对象）
  - `Readme.md`
  - `android/Readme.md`
  - `AGENT_MESSAGE_BOARD.md`
- 已修改文件：
  - `.git`（新增 tag `v1.0.1`）
  - `Readme.md`
  - `android/Readme.md`
  - `AGENT_MESSAGE_BOARD.md`
- 验证结果：
  - `git push origin v1.0.1` 成功
  - 远程标签存在：`refs/tags/v1.0.1`
  - `v1.0.0` 保持不变
- 阻塞/风险：
  - 无。
- 需要其他智能体协助：
  - 后续版本继续按递增标签发布（`v1.0.2` ...）。

### [2026-12-28 11:07][Codex][DONE][BOARD-20261228-007]
- 目标：创建并推送 `v1.0.0` 发布标签。
- 当前进展：标签创建与推送完成，已完成远程校验。
- 计划修改文件：
  - `.git`（标签对象）
  - `Readme.md`
  - `android/Readme.md`
  - `AGENT_MESSAGE_BOARD.md`
- 已修改文件：
  - `.git`（新增 tag `v1.0.0`）
  - `Readme.md`
  - `android/Readme.md`
  - `AGENT_MESSAGE_BOARD.md`
- 验证结果：
  - `git push origin v1.0.0` 成功
  - `git ls-remote --tags origin` 可见 `refs/tags/v1.0.0`
  - 标签指向提交：`0b2aab2`
- 阻塞/风险：
  - 无。
- 需要其他智能体协助：
  - 后续版本按同流程递增标签（如 `v1.0.1`）。

### [2026-12-28 10:58][Codex][DONE][BOARD-20261228-006]
- 目标：将公开版仓库发布到 GitHub 指定仓库。
- 当前进展：已完成初始化、提交、远程配置与推送。
- 计划修改文件：
  - `.git`（仓库初始化与提交历史）
  - `Readme.md`
  - `android/Readme.md`
  - `AGENT_MESSAGE_BOARD.md`
- 已修改文件：
  - `.git`（新增 commit：`ebc078f`）
  - `Readme.md`
  - `android/Readme.md`
  - `AGENT_MESSAGE_BOARD.md`
- 验证结果：
  - `git push -u origin main` 成功
  - 远程为 `https://github.com/mtvtopcom/MimiTV.git`
  - 分支跟踪：`main -> origin/main`
- 阻塞/风险：
  - 无。
- 需要其他智能体协助：
  - 后续仅需按模板提交增量改动即可。

### [2026-12-28 10:56][Codex][DONE][BOARD-20261228-005]
- 目标：落地私有模块接入点，公开仓库只保留示例源但支持本地私有源无侵入接入。
- 当前进展：已完成动态源注册、私有提供器反射加载、私有目录源集接入、文档与协同记录同步。
- 计划修改文件：
  - `android/app/src/main/java/com/mimitv/data/source/ContentSource.kt`
  - `android/app/src/main/java/com/mimitv/data/scraper/PrivateSourceIntegration.kt`
  - `android/app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`
  - `android/app/src/main/java/com/mimitv/data/scraper/ContentScraperHub.kt`
  - `android/app/build.gradle.kts`
  - `android-private-sources/README.md`
  - `AGENT_MESSAGE_BOARD.md`
- 已修改文件：
  - 上述文件已全部完成提交前修改
- 验证结果：
  - `./gradlew :app:testDebugUnitTest` 通过
  - `python3 tools/validate_agent_board.py` 通过
- 阻塞/风险：
  - 私有源实现文件需要在本地目录创建，公开仓库默认不会提供业务源。
- 需要其他智能体协助：
  - 接入私有源时按 `android-private-sources/README.md` 模板创建提供器并返回 `SourceScraper` 列表。

### [2026-12-28 10:36][Codex][DONE][BOARD-20261228-004]
- 目标：发布前脱敏，公开仓库只保留示例源，避免业务源泄露。
- 当前进展：已完成示例源切换、业务源实现/测试夹具移除、公开文档重写。
- 计划修改文件：
  - `android/app/src/main/java/com/mimitv/data/scraper/*`
  - `android/app/src/main/java/com/mimitv/data/source/*`
  - `android/app/src/test/java/com/mimitv/data/scraper/*`
  - `android/app/src/test/resources/*`
  - `android/Readme.md`
  - `android/docs/source-scraper-standard.md`
  - `Readme.md`
- 已修改文件：
  - `android/app/src/main/java/com/mimitv/data/scraper/ExampleSourceScraper.kt`
  - `android/app/src/main/java/com/mimitv/data/scraper/XxxSourceScraper.kt`
  - `android/app/src/main/java/com/mimitv/data/scraper/BuiltInSourceScrapers.kt`
  - `android/app/src/main/java/com/mimitv/data/source/ContentSource.kt`
  - `android/app/src/main/java/com/mimitv/data/source/SourcePreferences.kt`
  - `android/app/src/main/java/com/mimitv/ui/home/HomeViewModel.kt`
  - `android/docs/source-scraper-standard.md`
  - `android/Readme.md`
  - `Readme.md`
- 验证结果：
  - `./gradlew :app:testDebugUnitTest` 通过。
- 阻塞/风险：
  - 公开仓库已无业务源代码，但私有源恢复需要从私有仓库或私有模块接回。
- 需要其他智能体协助：
  - 若继续接入私有源，请按 `SourceScraper` 标准接口单独维护私有模块。

### [2026-12-28 10:20][Codex][DONE][BOARD-20261228-003]
- 目标：把双源规则抽象为标准接口并形成统一开发规范。
- 当前进展：接口、契约、路由、文档、单测已全部落地。
- 计划修改文件：
  - `android/app/src/main/java/com/mimitv/data/scraper/*`
  - `android/app/src/test/java/com/mimitv/data/scraper/*`
  - `android/docs/source-scraper-standard.md`
  - `android/Readme.md`
  - `Readme.md`
- 已修改文件：
  - `SourceScraper.kt`
  - `SourceScraperContract.kt`
  - `BuiltInSourceScrapers.kt`
  - `ContentScraperHub.kt`
  - `TemplateSourceScraper.kt`
  - `TemplateSourceScraperTest.kt`
  - `SourceScraperContractTest.kt`
  - `android/docs/source-scraper-standard.md`
- 验证结果：
  - 接口测试与全量单测通过。
- 阻塞/风险：
  - 无。
- 需要其他智能体协助：
  - 后续新增源直接复用 `XxxSourceScraper` 模板。

### [2026-12-28 10:10][Codex][DONE][BOARD-20261228-002]
- 目标：把“建议的 5 个协同机制”全部落地为可执行规范与自动校验。
- 当前进展：已完成机制 1~5，留言板结构与字段完成升级。
- 计划修改文件：
  - `AGENT_MESSAGE_BOARD.md`
  - `tools/validate_agent_board.py`
  - `Readme.md`
- 已修改文件：
  - `AGENT_MESSAGE_BOARD.md`
  - `tools/validate_agent_board.py`
  - `Readme.md`
- 验证结果：
  - 自动化守卫脚本可运行，通过当前留言板校验。
- 阻塞/风险：
  - 当前锁状态由人工维护，若未按时心跳会产生过期锁。
- 需要其他智能体协助：
  - 建议后续任务全部使用本留言板模板，不再使用自由格式。

### [2026-12-28 10:00][Codex][DONE][BOARD-20261228-001]
- 目标：在项目根目录落地统一协作留言板。
- 当前进展：已完成基础版留言板搭建。
- 计划修改文件：
  - `AGENT_MESSAGE_BOARD.md`
- 已修改文件：
  - `AGENT_MESSAGE_BOARD.md`
- 验证结果：
  - 留言板可正常读取与追加。
- 阻塞/风险：
  - 无。
- 需要其他智能体协助：
  - 无。

---

### 留言模板（复制后填写）

```md
### [YYYY-MM-DD HH:mm][AgentName][TODO|DOING|BLOCKED|REVIEW|DONE][TASK-ID]
- 目标：
- 当前进展：
- 计划修改文件：
- 已修改文件：
- 验证结果：
- 阻塞/风险：
- 需要其他智能体协助：
```

## 9) 决策记录（ADR 简版）

| 时间 | 决策主题 | 决策内容 | 影响范围 | 决策人 |
|---|---|---|---|---|
| 2026-12-28 14:18 | 数据源打包方式 | 改用 AGP 生成资源接口同步 source.json；下划线文件夹仅作模板；id `example` 保留 | 数据源打包与配置规范 | Codex |
| 2026-12-28 13:11 | 数据源插件体系 | 采用 sources/ 文件夹 + JSON 配置 + Gradle Copy 任务 + SourceFolderLoader 自动注册，实现"即放即用"插件体系 | 数据源接入方式与项目扩展性 | Codex |
| 2026-12-28 12:58 | 版本标签策略 | 保留 `v1.0.0` 不重写，新增 `v1.0.1` 指向当前最新提交 | 版本管理与发布追溯 | Codex |
| 2026-12-28 11:07 | 标签策略 | 在发布提交 `0b2aab2` 上创建首个版本标签 `v1.0.0` 并推送远程 | 版本发布与后续回滚定位 | Codex |
| 2026-12-28 10:58 | 发布动作 | 将公开版仓库推送到 `https://github.com/mtvtopcom/MimiTV.git`，以示例源结构对外发布 | 全项目发布流与协同流程 | Codex |
| 2026-12-28 10:56 | 私有源接入机制 | 采用 `android-private-sources` 本地目录 + 反射提供器加载，公开仓库不包含业务源实现 | Android 数据源架构与发布流程 | Codex |
| 2026-12-28 10:36 | 公开仓库发布策略 | GitHub 公开仓库仅保留示例源，业务源实现与规则不进入主仓库 | Android 数据源模块与文档 | Codex |
| 2026-12-28 10:20 | 数据源标准化 | 统一采用 SourceScraper + SourceScraperContract + 注册表路由接入数据源 | Android 数据抓取与播放链路 | Codex |
| 2026-12-28 10:00 | 协作机制 | 采用“任务看板 + 文件锁 + 留言交接”三层协作机制 | 全项目 | Codex |
| 2026-12-28 10:10 | 协作升级 | 增加任务切片标准、TTL 锁、DoD、冲突协议与自动化守卫脚本 | 全项目 | Codex |

## 10) 自动化守卫（机制5）

### 10.1 校验命令

```bash
python3 tools/validate_agent_board.py
```

### 10.2 校验范围
- 必要机制章节是否存在。
- 任务看板是否缺少关键字段与非法状态。
- 文件锁表是否缺少关键字段。
- `ACTIVE` 锁是否已过期（TTL 超时）。
- DoD 与冲突协议关键词是否存在。

### 10.3 通过标准
- 输出 `校验通过`。
- 无 `ERROR` 级问题。

