# 任务：为 MimiTV 生成数据源配置 source.json

目标网站：【在这里填网址】
显示名称：【在这里填 App 中显示的名字，可留空由你决定】

你在 MimiTV 仓库中工作。请分析目标网站的真实 HTML，生成 `sources/<站点id>/source.json`，并用仓库自带的测试验证通过。App 打包时会自动收录该文件，不需要修改任何其他代码。

## 一、工作原则

1. 只依据实际抓到的 HTML 写规则，不要凭经验猜测选择器、路径或正则。无法访问网站时停下来告诉我，不要编造配置。
2. App 用 Jsoup 解析服务器返回的原始 HTML，**不执行 JavaScript**。请用 `curl` 等方式查看原始响应，不要以浏览器渲染后的 DOM 为准。
3. 只新增 `sources/<站点id>/source.json`，不要修改 `_example`、App 代码或其他站点。
4. 只处理我有权访问的公开页面，不要绕过登录、付费、验证码或 DRM。
5. 控制请求频率，分析时抓取少量样本页面即可。

## 二、分析步骤

用下面 `options.userAgent` 的 UA 抓取这些页面的原始 HTML：

1. 列表第 1 页和第 2 页：确认翻页网址规律、文章卡片结构、分页链接。
2. 至少 3 个详情页：确认视频地址、图片、简介的位置。
3. 如果有分类导航：再抓取 1 个分类的第 1 页和第 2 页。

## 三、配置格式

输出必须是标准 JSON：不能有注释和多余逗号，正则中的反斜杠要写成 `\\`。

```json
{
  "id": "mysite",
  "displayName": "我的站点",
  "baseUrl": "https://www.example.com",
  "hasCategoryPages": true,
  "paths": {
    "relativePathTemplate": "/video/{id}",
    "detailPathTemplate": "/video/{id}",
    "listPathPattern": "{category}?page={page}",
    "detailPathPattern": "/video/{id}",
    "archiveIdRegex": "^/video/([A-Za-z0-9_-]+)$",
    "categoryPathRegex": "^/category/[A-Za-z0-9_-]+$"
  },
  "selectors": {
    "listCardSelector": ".video-list .video-card",
    "listCardLinkSelector": "a[href]",
    "listCardTitleSelector": ".video-title",
    "listCardCoverSelector": "img",
    "listCardCoverAttr": "data-src",
    "listCardCategorySelector": ".video-tag",
    "navigationLinkSelector": ".nav a[href]",
    "paginationLinkSelector": ".pagination a[href]",
    "detailImageSelector": ".detail-body img[src]",
    "detailImageAttr": "src",
    "detailVideoSelector": "video[src], video source[src]",
    "detailVideoAttr": "src",
    "detailVideoTypeAttr": "type",
    "detailDescriptionSelector": ".description",
    "detailCategorySelector": ".breadcrumbs a"
  },
  "options": {
    "defaultVideoType": "hls",
    "connectTimeoutMs": 10000,
    "userAgent": "Mozilla/5.0 (Linux; Android 11; MiTV-MFTR0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
  },
  "customScraper": ""
}
```

### 基本字段

| 字段 | 必填 | 规则 |
|---|---|---|
| `id` | 是 | 小写字母、数字、下划线，与文件夹名一致，不能与其他站点重复，不能用保留值 `example`。它是缓存键，确定后不要再改 |
| `displayName` | 是 | App 中显示的名称 |
| `baseUrl` | 是 | 协议加域名，不带路径和末尾斜杠；填跳转后的最终域名 |
| `hasCategoryPages` | 否 | 网站有独立分类列表页时为 `true`，此时 `navigationLinkSelector` 必须有效 |

文件夹名不能以 `_` 或 `.` 开头，否则不会打包。

### paths

| 字段 | 必填 | 规则 |
|---|---|---|
| `relativePathTemplate` | 是 | 文章缓存路径，必须含 `{id}`，通常与详情页路径相同 |
| `detailPathTemplate` | 否 | 用于拼接文章链接，默认同上 |
| `detailPathPattern` | 是 | 实际请求的详情页路径，必须含 `{id}`；网站要求末尾斜杠或 `.html` 时要写上 |
| `listPathPattern` | 是 | 实际请求的列表页路径。`{page}` 从 1 开始；`{category}` 替换为分类路径（如 `/category/movie`，末尾无斜杠），「全部」时替换为空串 |
| `archiveIdRegex` | 是 | 从文章链接提取 ID，**第 1 个捕获组**必须是 ID |
| `categoryPathRegex` | 否 | 必须匹配**完整**的分类路径，用于排除导航中的首页、关于等链接 |

两个正则匹配的都是处理后的路径：已去掉域名、`?` 之后的参数和末尾斜杠。例如 `https://a.com/video/123/?from=home` 会变成 `/video/123`，所以正则不能以 `/$` 结尾，也取不到查询参数里的 ID。

`listPathPattern` 示例：

- `/list?page=2` 且无分类：`/list?page={page}`
- `/?page=2` 与 `/category/movie?page=2`：`{category}?page={page}`
- `/page/2` 与 `/category/movie/page/2`：`{category}/page/{page}`

必须确认 `{page}` 为 1 时的网址也能正常打开。

### selectors

全部使用 Jsoup 支持的 CSS 选择器，每个 `*Attr` 只能填一个属性名。

| 字段 | 规则 |
|---|---|
| `listCardSelector` | 每个匹配元素对应一篇文章，不要包含广告和推荐栏 |
| `listCardLinkSelector` | 卡片内的详情链接，取第一个匹配项的 `href`；卡片本身是 `<a>` 时也可匹配 |
| `listCardTitleSelector` | 取元素的**文本**，不能取 `title` 或 `alt` 属性 |
| `listCardCoverSelector` / `listCardCoverAttr` | 封面元素与图片属性；懒加载图片通常在 `data-src`、`data-original` 等属性，不要取到占位图 |
| `listCardCategorySelector` | 卡片上的分类标签，没有则填 `""` |
| `navigationLinkSelector` | 分类导航链接，没有则填 `""` |
| `paginationLinkSelector` | **必须限定在分页区域内**，否则会把文章链接末尾的数字误认成页码。总页数取这些链接中的最大页码，仅识别 `?page=N`、`&page=N` 或以 `/N` 结尾的网址 |
| `detailImageSelector` / `detailImageAttr` | 正文图片，没有则选择器填 `""` |
| `detailVideoSelector` / `detailVideoAttr` | 属性值必须直接是视频地址（m3u8 或 mp4），可以是 `data-*` 属性，不能是 iframe 页面、`blob:` 地址或 JSON |
| `detailVideoTypeAttr` | 视频类型属性，通常为 `type` |
| `detailDescriptionSelector` / `detailCategorySelector` | 简介与分类文本，没有则填 `""` |

### options

- `defaultVideoType`：仅在网址和类型属性都无法判断格式时使用，填 `hls` 或 `mp4`。
- `userAgent`：一般保持示例值。

## 四、验证（必须执行）

在 `android/` 目录运行，将 `mysite` 换成实际的文件夹名。该测试使用与 App 相同的代码，真实请求网站：

```bash
# macOS / Linux
MIMITV_LIVE_SOURCE=mysite ./gradlew :app:testDebugUnitTest --tests "*SourceFolderConfigTest" --rerun -i
```

```powershell
# Windows PowerShell
$env:MIMITV_LIVE_SOURCE="mysite"; .\gradlew.bat :app:testDebugUnitTest --tests "*SourceFolderConfigTest" --rerun -i
```

除了测试通过，还要检查输出内容：

- 标题、ID 正确，封面不是占位图。
- 总页数和分类数与网站一致。
- 视频地址是正片，不是广告或预告；再用 `curl` 请求其中一个，HLS 应返回以 `#EXTM3U` 开头的内容，MP4 应返回视频数据。App 播放 HLS 时会带 `Referer: <baseUrl>/`，播放 MP4 时不带 Referer。

测试失败时根据提示修改 JSON 后重试。如果缺少 JDK 或 Android SDK 而无法运行，请明确说明"未经验证"，不要声称可用。

## 五、JSON 无法支持的情况

遇到以下情况时，不要勉强生成一份不能用的 JSON，先告诉我具体原因和证据：

- 列表或视频地址由 JavaScript 或接口动态加载，原始 HTML 中没有。
- 视频地址写在脚本变量中、经过加密，或只存在于 iframe 页面内。
- 文章 ID 只出现在查询参数中，如 `/play?id=123`。
- 翻页网址无法用 `{page}` 表达，或总页数无法按上述规则识别。
- 需要登录、验证码或签名请求。

其中属于公开内容、只是解析方式特殊的，经我同意后可以编写自定义抓取器：

1. 在 `android-private-sources/src/main/java/` 下新建 Kotlin 类，实现 `com.mimitv.data.scraper.SourceScraper` 接口，写成 `object` 或提供无参构造函数。接口说明见 `android/docs/source-scraper-standard.md`。
2. 在 `source.json` 中填写 `id`、`displayName`、`baseUrl`，并将 `customScraper` 设为该类的完整类名；类中 `source.id` 要与 JSON 的 `id` 一致。
3. 同样执行第四节的验证。

## 六、完成后汇报

1. 生成的文件路径和完整 JSON。
2. 验证命令的实际结果：文章数、总页数、分类数、视频地址示例。
3. 未支持的功能或已知限制。
4. 安装方法：在 `android/` 目录运行 `./gradlew :app:assembleDebug`，安装包位于 `app/build/outputs/apk/debug/app-debug.apk`，安装后在 App 中切换到该数据源。
