# 数据源文件夹（Source Plugins）

本目录是 MimiTV 的数据源插件仓库。每个抓取网站对应一个子文件夹，包含该站点的配置规则。

## 用智能体生成（推荐）

克隆仓库后，把下面这句话发给你的编程智能体（替换网址）：

```text
请阅读 sources/AGENT_PROMPT.md，严格按其中的要求为 https://目标网站 生成数据源配置，并运行联网校验。
```

智能体无法读取仓库文件时，直接复制 [AGENT_PROMPT.md](AGENT_PROMPT.md) 全文并填写开头的网址即可。

## 手动使用方式

1. 在 `sources/` 下新建一个文件夹，文件夹名即为源标识（如 `mysite`）
2. 在文件夹内创建 `source.json` 配置文件（参考 `_example/source.json`）
3. 编译 APK 即可，App 启动时自动扫描并注册所有配置的数据源

## 目录结构

```
sources/
├── README.md                  # 本说明文件
├── AGENT_PROMPT.md            # 给智能体的提示词
├── _example/                  # 配置模板（公开，不会打包进 APK）
│   └── source.json
├── mysite/                    # 你的站点（本地私有，不提交）
│   └── source.json
└── anothersite/               # 另一个站点（本地私有，不提交）
    └── source.json
```

## source.json 字段说明

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `id` | string | ✅ | 源唯一标识，不可重复，不能使用保留值 `example` |
| `displayName` | string | ✅ | 源显示名称 |
| `baseUrl` | string | ✅ | 站点根地址（不含尾斜杠） |
| `hasCategoryPages` | boolean | ❌ | 是否有分类页，默认 false |
| `paths.relativePathTemplate` | string | ✅ | 文章相对路径模板，`{id}` 为占位符 |
| `paths.detailPathTemplate` | string | ❌ | 详情页路径模板，默认同 relativePathTemplate |
| `paths.listPathPattern` | string | ✅ | 列表页路径模板，`{page}` 为页码，`{category}` 为分类路径 |
| `paths.detailPathPattern` | string | ✅ | 详情页路径模板，`{id}` 为文章 ID |
| `paths.archiveIdRegex` | string | ✅ | 从链接路径中提取文章 ID 的正则，第 1 组为 ID |
| `paths.categoryPathRegex` | string | ❌ | 合法分类路径正则，空串表示不校验 |
| `selectors.*` | string | 视情况 | CSS 选择器，参考 `_example/source.json` |
| `options.defaultVideoType` | string | ❌ | 默认视频类型，`hls` 或 `mp4`，默认 `hls` |
| `options.connectTimeoutMs` | int | ❌ | 连接超时毫秒，默认 10000 |
| `options.userAgent` | string | ❌ | UA 字符串 |
| `customScraper` | string | ❌ | 自定义抓取器完整类名，非空时用反射加载该类代替 JSON 配置；代码需放在 `android-private-sources/src/main/java/` |

## 公开仓库约定

- `_example/` 是公开模板，会提交到 GitHub；下划线开头的文件夹不会打包进 APK
- 其他所有源文件夹（不以 `_` 开头）被 `.gitignore` 排除，**不会上传**
- 真实抓取规则请放在自己的私有文件夹中
