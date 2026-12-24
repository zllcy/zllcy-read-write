<p align="center">
  <img src="docs/images/logo.png" width="88" alt="ZLLCY READ WRITE 应用图标">
</p>

<h1 align="center">ZLLCY READ WRITE</h1>

<p align="center">
  文本编辑 · Markdown 实时预览 · 本地与 WebDAV 书架 · 电子书阅读
</p>

<p align="center">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white">
  <img alt="JavaFX 21" src="https://img.shields.io/badge/JavaFX-21-5A29E4?style=flat-square">
  <img alt="Maven 3.6+" src="https://img.shields.io/badge/Maven-3.6%2B-C71A36?style=flat-square&logo=apachemaven&logoColor=white">
  <img alt="Platform Windows" src="https://img.shields.io/badge/Platform-Windows-0078D4?style=flat-square&logo=windows&logoColor=white">
</p>

**ZLLCY 读写中心**是一款基于 JavaFX 的桌面应用。你可以在编辑器里处理文本、查看日志、格式化 JSON 或编写 Markdown，也可以把本地目录和 WebDAV 中的电子书放到同一个书架，按章节阅读并记录进度。

[文本编辑](#文本编辑) · [书架与阅读](#书架与阅读) · [快捷键](#快捷键) · [从源码运行](#从源码运行) · [打包 Windows 可执行文件](#打包-windows-可执行文件)

## 界面预览

[![主窗口](docs/images/main-window.png)](docs/images/main-window.png)

[![书架](docs/images/bookshelf.png)](docs/images/bookshelf.png)

## 文本编辑

| 类型 | 支持情况 |
| --- | --- |
| `.txt` | 纯文本编辑，行号、当前行高亮、自动换行 |
| `.json` | 语法高亮、格式化（2 / 4 空格缩进）、压缩、实时校验，状态栏提示错误行列号 |
| `.log` | 语法高亮：时间戳、日志级别（ERROR / WARN / INFO / DEBUG）、异常类名与堆栈行 |
| `.md` / `.markdown` | 源码语法高亮（标题、强调、列表、任务列表、引用、代码块、链接、表格等）；格式工具栏 / 格式菜单插入常用格式；实时阅读预览，可在仅编辑 / 编辑与预览 / 仅预览之间切换（`Ctrl+Shift+P` 循环切换） |

### 编辑器

- **多标签页编辑**：未保存的标签页带圆点标记；关闭标签页或退出时提示保存。
- **文件与文件夹**：打开文件 / 打开文件夹；侧边栏文件树支持新建文件、在资源管理器中显示、刷新；支持把文件或文件夹拖入窗口打开，也支持通过命令行参数传入文件 / 文件夹路径；欢迎页展示最近打开的文件记录。
- **基础编辑**：撤销 / 重做、剪切 / 复制 / 粘贴、全选、右键菜单、转到指定行；`Tab` / `Shift+Tab` 对选中行（或当前行）缩进 / 反缩进。
- **查找替换**：实时查找并选中匹配、`1 / N` 计数、区分大小写、正则表达式、替换当前与全部替换（正则模式支持 `$1`、`${name}` 等分组引用）。
- **编码自动检测**：UTF-8、UTF-8 BOM、GB18030、UTF-16 LE、UTF-16 BE；状态栏可**以其他编码重新打开**，或**转换为其他编码保存**（如 GBK、GB18030）。疑似二进制文件会给出提示。
- **换行符保留**：自动检测 CRLF / LF / CR，内部统一使用 LF，保存时按状态栏所选换行符写出。
- **保存安全**：采用临时文件 + 原子替换，避免写入中断损坏原文件。

### Markdown

- **格式插入**：打开 Markdown 文档时，主工具栏下方显示格式工具栏，**格式** 菜单提供完整项：加粗、斜体、删除线、行内代码、H1–H6 标题、引用、无序 / 有序 / 任务列表、链接、图片、代码块、表格与分隔线。选中文本后点击可包裹标记，再次点击取消；无选区时插入占位文本并选中，便于直接输入替换；行级格式支持多行选区（自动跳过空行）与列表类型转换。
- **阅读预览与视图模式**：格式工具栏开头的 **编辑 / 分栏 / 预览** 按钮、**视图 → Markdown 视图** 菜单或 `Ctrl+Shift+P` 循环切换三种模式：仅编辑（全宽编辑区）、编辑与预览（左右分栏，默认）、仅预览（全宽阅读，只读并禁用编辑与格式操作）。切换模式不重新创建编辑器，文本、选区与撤销历史保持不变；输入后预览自动刷新（约 220ms 防抖）；支持标题、段落、粗体 / 斜体 / 删除线、行内代码、围栏代码块、引用、无序 / 有序 / 任务列表、表格、分隔线、链接与本地图片（相对当前文档目录解析）；超过 500,000 字符的文档暂停实时预览；不加载远程图片、不执行原始 HTML。

### 界面与系统

- **浅色 / 深色 / 跟随系统主题**：**视图 → 主题** 可选择浅色、深色或跟随系统（跟随 Windows 系统应用主题自动切换）；切换时界面（菜单、弹窗、对话框、提示）与 Windows 原生标题栏同步换色。
- **Windows 文件关联**：在 **工具 → 文件关联（勾选后缀）…** 中勾选需要关联的后缀并点击“关联所选”，关联后双击文件直接以 ZLLCY READ WRITE 打开（详见下方“文件关联（Windows）”）。
- **应用图标**：图标为“摊开的书本 + 铅笔”，书本代表阅读、铅笔代表书写，体现读写中心的定位；显示在窗口标题栏、任务栏、欢迎页与“关于”对话框，并提供 SVG 源文件、多尺寸 PNG 与 Windows ICO（`desktop/src/main/resources/icons/`）。

## 书架与阅读

### 添加书源

1. 从欢迎页或工具栏打开 **书架 → 刮削设置**。
2. 添加本地目录、WebDAV 书源，或同时配置两者。每个目录单独一行，扫描时包含子目录。
3. 点击 **保存并刮削** 立即扫描。只想保存配置时，点击 **保存**，之后可在书架点击 **重新刮削**。

| 书源 | 配置方式 |
| --- | --- |
| 本地目录 | 输入路径或点击 **浏览** 选择文件夹。点击 **添加目录** 可继续添加。 |
| WebDAV | 填写服务地址、用户名和密码，点击 **测试连接**。同一账号可配置多个根目录，例如 `/Books` 和 `/Novels`。根目录全部留空时扫描服务根目录。 |

移除目录不会删除原书或阅读记录。清空 WebDAV 服务地址并保存，可停用远程书源并清除已保存的密码。

> **隐私提示**　建议使用 HTTPS。WebDAV 密码以明文保存在本机的 `bookshelf.properties`，请勿分享此文件。

### 查找与阅读

在 **全部书籍** 中按书名、作者或格式搜索，或切换到 **最近阅读** 继续上次的进度。本地与 WebDAV 的文件名相同（含扩展名，忽略大小写）时，全部书籍优先显示本地版本。切换到 **WebDAV** 仍可查看远程版本。

| 格式 | 阅读支持 |
| --- | --- |
| TXT | 从书架打开时使用只读阅读器。通过 **打开文件** 或文件关联打开时使用文本编辑器。 |
| EPUB | 按章节顺序阅读，支持标题、代码块和内嵌插图。本地与 WebDAV 均支持 WebP 封面和插图。 |
| MOBI、AZW3 | 支持未加密、未压缩或使用 PalmDOC 压缩的正文。生成目录时跳过目录页中的章节链接。 |
| PDF | 保留原版页面，支持整页查看和缩放，缩放后切换到滚动模式。 |

- **翻页**　点击页面左右边缘，或使用方向键、`Page Up` 和 `Page Down`。点击页面中央可隐藏或显示工具栏，`F11` 切换全屏。
- **定位**　在目录侧栏查看当前章节和书签，拖动进度条或点击右下角输入页码、百分比。`Ctrl+F` 搜索正文，PDF 仅搜索目录。
- **排版**　文字阅读支持按屏翻页和连续滚动，可调整字号、行距、版心和纸张颜色。

### 自动刮削与缓存

书架优先加载上次成功扫描的书目。新增或修改书籍后，可手动点击 **重新刮削**，也可在 **刮削设置** 中按分钟、小时或天设置周期，最长 365 天。默认值 `0` 表示关闭定时扫描。

书架顶部显示上次成功扫描时间，设置页显示下次预计扫描时间。自动扫描在书架打开时检查，阅读或配置书源期间暂停。扫描失败不会覆盖上次成功保存的书目。

<details>
<summary>WebDAV 封面、下载方式与格式限制</summary>

- 优先查找同目录、同名的 JPG、JPEG 或 PNG 封面（最大 8 MB），例如为 `小说.txt` 配置 `小说.jpg`。TXT 仅支持这种封面。
- 没有同名图片时，尝试通过 HTTP Range 分段读取 EPUB、MOBI、AZW3 或 PDF 的封面。服务器忽略 Range 请求时可能需要下载整本书。首次打开远程正文时需要下载原书。
- 重新刮削会枚举目录，根据 ETag、修改时间和大小复用未变化的缩略图。缺少 ETag 和修改时间时，缩略图缓存 24 小时后在下次读取时重新检查。
- 阅读器对 TXT、MOBI、AZW3 正文及 EPUB 解析的章节内容设有 32 MB 上限。MOBI 和 AZW3 不支持 HUFF/CDIC、DRM 或复杂版式还原。

</details>

## 文件关联（Windows）

- **按需勾选后缀**：在 **工具 → 文件关联（勾选后缀）…** 中勾选需要关联到 ZLLCY READ WRITE 的后缀（支持全选 / 取消全选），再点击“关联所选”或“取消所选关联”。可用后缀：

  `.txt / .json / .log / .md / .markdown`

- **仅写入当前用户**：所有注册表修改位于 `HKCU`，无需管理员权限；关联前的默认程序会备份到 `~/.zllcy-read-write/associations.properties`，取消关联时自动恢复，并恢复 Windows 10/11 的 `UserChoice` 与 `UserChoiceLatest` 记录。
- **默认打开程序**：关联后双击文件直接以 `"ZLLCY READ WRITE.exe" "%1"` 打开，不再弹出“打开方式”选择框；文件图标变为 ZLLCY READ WRITE 图标。
- **Windows 11 24H2+**：通过带有效哈希的 `UserChoiceLatest` 直接写入默认选择；旧版 Windows 若仍弹出“打开方式”询问，选择 **ZLLCY READ WRITE** 并点击“始终”即可。

> 文件关联仅在 Windows 上可用；通过打包后的 `ZLLCY READ WRITE.exe` 运行时，关联命令会指向该可执行文件；开发方式（`mvn javafx:run`）运行时则指向当前构建的类路径，适合调试，正式使用建议从打包或部署目录中的 `ZLLCY READ WRITE.exe` 启动后再设置关联。

## 环境要求

- **JDK 21**（编译与运行均需要；`core` 字节码目标为 Java 17，便于后续 Android 复用）
- Maven 3.6+
- JavaFX 21 由 Maven 自动下载，无需单独安装 JavaFX SDK
- 目标平台：Windows（主要验证平台）、macOS、Linux（JavaFX 支持的各平台）

## 从源码运行

项目为 Maven 多模块：`core` 是桌面端与后续 Android 端共用的纯 Java 核心，`desktop` 是 JavaFX 桌面客户端。首次运行或修改 `core` 后，先把模块安装到本地仓库，再启动桌面端：

```bash
mvn -DskipTests install
mvn -pl desktop javafx:run
```

如果本机默认的 `JAVA_HOME` 不是 JDK 21（例如仍指向 JDK 11），在 Git Bash 中这样运行：

```bash
JAVA_HOME="/c/Program Files/Java/jdk-21" mvn -DskipTests install
JAVA_HOME="/c/Program Files/Java/jdk-21" mvn -pl desktop javafx:run
```

在 IntelliJ IDEA 中运行：

1. 用 IDEA 打开项目根目录（或 `pom.xml`），等待 Maven 识别出 `core` 与 `desktop` 两个模块。
2. 将 Project SDK 与 Maven Runner JRE 都设置为 JDK 21。
3. 运行 `desktop` 模块中主类 `com.zllcy.readwrite.Launcher` 的 `main` 方法。
   （不要直接运行 `ReadWriteApp`，普通 classpath 下直接以 `Application` 子类启动会提示缺少 JavaFX 运行时组件。）

## 测试

在项目根目录使用 JDK 21 运行全部 JUnit 5 测试：

```bash
mvn test
```

- **core** 覆盖文本读写、编码与换行符、查找替换、JSON、Markdown、书源扫描和电子书解析。
- **desktop** 覆盖主题与视图模式、Windows 文件关联、书架去重、刮削周期换算、WebDAV 分段读取和缓存恢复。

## 打包 Windows 可执行文件

需要 JDK 21 和 Maven。脚本会自动查找 JDK 21（`JAVA_HOME` 指向旧版本也没关系，也可以用 `-JdkPath` 指定），并使用 JDK 自带的 `jpackage` 打包。

双击 `package\package-windows.cmd`，或在项目根目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File package\package-windows.ps1
```

默认产物：

- `dist\ZLLCY READ WRITE\ZLLCY READ WRITE.exe`：自带 Java 运行时的免安装版本，可整体复制到其他电脑运行；
- `dist\ZLLCY-READ-WRITE-<版本>-windows-x64.zip`：上述目录的压缩包。

生成 EXE 安装包（需要安装 [WiX Toolset v3](https://github.com/wixtoolset/wix3/releases)，并把它的 `bin` 目录加入 `PATH`）：

```powershell
powershell -ExecutionPolicy Bypass -File package\package-windows.ps1 -Installer
```

安装包输出到 `dist\installer\`。其他参数：

| 参数 | 作用 |
| --- | --- |
| `-Installer` | 额外生成 EXE 安装包 |
| `-NoZip` | 不生成便携版压缩包 |
| `-Console` | 生成带控制台的调试版本 |
| `-JdkPath <目录>` | 指定 JDK 21 根目录 |
| `-MavenPath <路径>` | 指定 `mvn.cmd` 的路径 |

便携版和安装版共用同一份用户设置（`%USERPROFILE%\.zllcy-read-write\config.json`），打包和升级不会删除已有配置。

## 数据目录

默认目录为 `~/.zllcy-read-write/`，Windows 下为 `%USERPROFILE%\.zllcy-read-write\`。开发或测试时可通过系统属性 `zllcy.home` 指定其他目录。

| 文件或目录 | 内容 |
| --- | --- |
| `config.json` | 主题、窗口大小和最近打开的文件等应用设置 |
| `bookshelf.properties` | 书源、WebDAV 凭据、自动刮削周期、阅读进度和书签 |
| `bookshelf.idx` | 上次成功扫描的书目索引，可重新刮削生成 |
| `covers/webdav/` | WebDAV 封面缩略图缓存 |
| `associations.properties` | Windows 文件关联备份 |

## 快捷键

以下快捷键适用于编辑器。阅读器操作见[查找与阅读](#查找与阅读)。

| 快捷键 | 功能 |
| --- | --- |
| `Ctrl+N` | 新建文件 |
| `Ctrl+O` | 打开文件 |
| `Ctrl+Shift+O` | 打开文件夹 |
| `Ctrl+S` | 保存 |
| `Ctrl+Shift+S` | 另存为 |
| `F5` | 重新加载当前文件 |
| `Ctrl+W` | 关闭当前标签页 |
| `Ctrl+Q` | 退出 |
| `Ctrl+Z` / `Ctrl+Y` | 撤销 / 重做 |
| `Ctrl+X` / `Ctrl+C` / `Ctrl+V` | 剪切 / 复制 / 粘贴 |
| `Ctrl+A` | 全选 |
| `Ctrl+F` / `Ctrl+H` | 查找 / 替换 |
| `F3` / `Shift+F3` | 查找下一个 / 上一个 |
| `Esc` | 关闭查找栏 |
| `Ctrl+G` | 转到行 |
| `Tab` / `Shift+Tab` | 增加 / 减少缩进 |
| `Ctrl+B` | 显示或隐藏侧边栏；在 Markdown 文档中为加粗 |
| `Ctrl+Shift+B` | Markdown 文档中显示或隐藏侧边栏 |
| `Ctrl+I` | 斜体（Markdown 文档） |
| `Ctrl+K` | 插入链接（Markdown 文档） |
| `Ctrl+Shift+P` | Markdown 视图模式循环切换（仅编辑 / 编辑与预览 / 仅预览） |
| `Ctrl+=` / `Ctrl+-` / `Ctrl+0` | 放大 / 缩小 / 重置字体大小 |
| `Ctrl+Shift+F` | 格式化 JSON |
| `Ctrl+Shift+M` | 压缩 JSON |
| `Ctrl+Shift+V` | 校验 JSON |
| `F1` | 快捷键一览 |

## 项目结构

| 目录 | 职责 |
| --- | --- |
| [core](core/) | 文本处理、语法高亮、Markdown 解析、配置与存储 |
| [core/library](core/src/main/java/com/zllcy/readwrite/library/) | 本地与 WebDAV 扫描、书目索引、EPUB 和 Kindle 格式解析 |
| [desktop/ui](desktop/src/main/java/com/zllcy/readwrite/ui/) | JavaFX 编辑器、书架、阅读器、PDF 渲染与 WebP 图片解码 |
| [desktop/resources](desktop/src/main/resources/) | 浅色与深色主题、应用图标 |
| [package](package/) | Windows 打包脚本 |
| [examples](examples/) | 可直接打开的示例文件 |

<details>
<summary>架构与后续扩展</summary>


参考 `zllcy-music` 的分层方式，项目按平台拆分为「纯 Java 核心 + 桌面端」；后续 Android 版本将作为独立 Gradle 工程复用同一份 `core` 源码：

- **`core`（`zllcy-read-write-core`）**：编译目标为 Java 17，不依赖 JavaFX、RichTextFX。包含文档模型、编码 / 换行符、文件读写、JSON 格式化与校验、查找替换、文本编辑、语法高亮与设置项。核心层通过可注入接口隔离平台能力：
  - `ConfigStore`：`AppConfig` 只依赖该接口读写字符串键值；核心层提供 `JsonFileConfigStore`（保存为单个 `config.json`，临时文件 + 原子替换），桌面端通过 `AppPaths` 注入 `~/.zllcy-read-write`（`AppDataPaths` 抽象数据目录布局），Android 端可注入应用私有目录或提供基于 `SharedPreferences` 的实现。
  - 语法高亮：`SyntaxHighlighter` 输出与界面无关的 `List<HighlightSpan>`（连续覆盖全文，带 `json-key`、`log-error` 等样式类名）；桌面端通过 `RichTextFxStyleSpans` 转换为 RichTextFX 的 `StyleSpans<Collection<String>>` 供 `CodeArea` 渲染，Android 端可将同样的样式类映射为 `Spannable` 颜色。
  - 平台能力隔离：Windows 文件关联依赖 JNA 读写 `HKCU` 注册表并计算 `UserChoiceLatest` 哈希，因此只放在 `desktop` 模块；`core` 不依赖 JNA，可继续直接复用到 Android。
  - `AppVersion`：版本号唯一来源为根 `pom.xml` 的 `<version>`，Maven（及 Gradle）构建时过滤写入 `core` 的 `version.properties`。
- **`desktop`（`zllcy-read-write-desktop`）**：JavaFX 21 桌面客户端与平台实现，负责界面、主题、图标、窗口交互，以及 `AppPaths`、`RichTextFxStyleSpans` 等桌面适配。
- **后续 Android 端**：将新增 `android/` 独立 Gradle 工程，通过 `include(":core")` 与 `project(":core").projectDir = file("../core")` 直接复用 `core` 源码（`core/build.gradle.kts` 已准备好，使用 jsoup 解析 EPUB 章节）；Android 应用包名计划为 `com.zllcy.readwrite.android`，`applicationId` 为 `com.zllcy.readwrite`，minSdk 26（`java.nio.file` 自 API 26 起可用）。
- **Android 端开发注意事项**：`core` 与 Android 代码避免使用 `String.isBlank/strip/repeat/formatted` 等 Java 11+ 字符串 API 以及 `Path.of`、`Files.writeString` 等，改用 `com.zllcy.readwrite.util.TextUtils` 与 `Paths.get`；`List.of` / `Map.of` / `Set.of` 等可通过 core library desugaring 提供；修改 `core` 后请先运行根目录 `mvn test`，后续接入 Android 后再补充 Gradle 构建验证。

</details>

<details>
<summary>设计说明</summary>


- **文档内部统一使用 LF 换行**：读取时检测原始换行符（CRLF / LF / CR）并记录到 `Document`，保存时按状态栏选择的换行符写出，尽量保留原文件格式。
- **JSON 解析器为手写实现**：不引入第三方 JSON 库，格式化时保留键顺序、重复键与数字 / 字符串字面量原样写法（如 `1.0e+10`、`-0`、`0.50` 以及 `中`、`\/` 等转义形式），只调整空白。
- **Markdown 采用“源码高亮 + 独立 AST 预览”**：
  - `core` 的 `MarkdownHighlighter` 负责源码编辑时的语法着色，与 JSON / 日志共用 `HighlightSpan` 机制；桌面端与未来的 Android 端都可以复用。
  - `core` 的 `markdown` 包把 Markdown 解析为与界面无关的 sealed AST（`MarkdownBlock` / `MarkdownInline`），支持常用 CommonMark / GFM 子集；桌面端 `MarkdownPreview` 只负责把 AST 渲染为 JavaFX 节点，Android 端可复用同一解析结果渲染为原生控件。
  - 预览面板由 `EditorContainer` 在 Markdown 标签页按需创建，输入后通过 `PauseTransition` 防抖刷新；三种视图模式只是在 `SplitPane` 中切换编辑器 / 预览面板的显示，并保存分屏比例，不重新创建编辑器，文本、选区与撤销历史保持不变。
  - 格式编辑算法放在 `core` 的 `MarkdownEdits`，返回“替换区间 + 新选区”；桌面端只对 `CodeArea` 做增量替换，保留撤销历史与光标位置，Android 端可复用同一操作生成编辑指令。
  - 安全与性能：预览不执行原始 HTML、不请求远程资源，远程图片显示为占位文本；本地图片与相对链接以当前文档所在目录为基准解析；文档超过 500,000 字符时暂停实时预览。
- **大文件保护**：文本超过 500,000 字符时自动关闭实时语法高亮，保证编辑流畅。

</details>

## 示例文件

`examples/` 目录提供四个示例文件，可直接在应用中打开体验：

- `examples/sample.json`：带中文内容的 JSON，可尝试“格式化 JSON”“压缩 JSON”与读取状态栏校验信息
- `examples/app.log`：包含时间戳、各级别日志、中文消息与异常堆栈
- `examples/notes.txt`：中文说明文本，可尝试查找替换、缩进与编码切换
- `examples/notes.md`：Markdown 示例笔记，可查看源码高亮、尝试格式工具栏插入常用格式、右侧实时阅读预览，以及用编辑 / 分栏 / 预览按钮或 `Ctrl+Shift+P` 切换视图模式

## 后续计划

- Markdown 增强：代码块语言着色、目录大纲、导出 HTML / PDF
- 更多语言模式的语法高亮（XML、YAML、INI、Properties 等）
- 正则替换预览、按文件类型记忆缩进等编辑增强
- 会话恢复（重启后恢复上次打开的标签页）
- Android 端（复用 `core`，独立 Gradle 工程）
