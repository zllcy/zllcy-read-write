<p align="center">
  <img src="docs/images/logo.png" width="88" alt="ZLLCY READ WRITE 应用图标">
</p>

<h1 align="center">ZLLCY READ WRITE</h1>

<p align="center">
  文本阅读与处理，一个就够了<br>
  轻量级本地文本中心 · TXT / JSON / LOG / Markdown 阅读、编辑、格式化与实时预览
</p>

<p align="center">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white">
  <img alt="JavaFX 21" src="https://img.shields.io/badge/JavaFX-21-5A29E4?style=flat-square">
  <img alt="Maven 3.6+" src="https://img.shields.io/badge/Maven-3.6%2B-C71A36?style=flat-square&logo=apachemaven&logoColor=white">
  <img alt="Platform Windows" src="https://img.shields.io/badge/Platform-Windows-0078D4?style=flat-square&logo=windows&logoColor=white">
</p>

ZLLCY READ WRITE（ZLLCY 读写中心）是一款基于 **JDK 21 + JavaFX 21** 的轻量级本地文本中心，面向日常文本阅读、编辑与 Markdown 笔记编写，目标是替代 notepad-- 与 Typora 的常用场景。支持阅读与编辑 `.txt`、`.json`、`.log`、Markdown（`.md` / `.markdown`）文件；内置语法高亮、编码识别、查找替换、JSON 工具、Markdown 格式工具栏与实时预览、浅色 / 深色 / 跟随系统主题，以及 Windows 文件关联。

## 界面预览

<p align="center">
  <a href="docs/images/preview.png">
    <img src="docs/images/preview.png" width="100%" alt="ZLLCY READ WRITE 桌面端首页">
  </a>
</p>

<p align="center"><sub>桌面端首页（浅色主题）：新建 / 打开文件与最近打开记录；点击图片可查看大图</sub></p>

## 功能特性

### 文件类型

| 类型 | 支持情况 |
| --- | --- |
| `.txt` | 纯文本编辑，行号、当前行高亮、自动换行 |
| `.json` | 语法高亮、格式化（2 / 4 空格缩进）、压缩、实时校验，状态栏提示错误行列号 |
| `.log` | 语法高亮：时间戳、日志级别（ERROR / WARN / INFO / DEBUG）、异常类名与堆栈行 |
| `.md` / `.markdown` | 源码语法高亮（标题、强调、列表、任务列表、引用、代码块、链接、表格等）；格式工具栏 / 格式菜单插入常用格式；实时阅读预览，可在仅编辑 / 编辑与预览 / 仅预览之间切换（`Ctrl+Shift+P` 循环切换） |

### 阅读与编辑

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

### 书架与阅读

从欢迎页或工具栏打开 **书架 → 刮削设置**。本地目录可用“添加目录”逐个选择，也可以每行输入一个路径。WebDAV 支持同一服务地址和账号下的多个根目录，每行一个，留空扫描服务根目录。建议使用 HTTPS。旧版 Windows DPAPI 配置仍可读取。重新保存书源后，密码将以明文保存在本机的 `bookshelf.properties` 中，请勿分享该文件。

“仅保存”写入配置，“保存并刮削”还会立即递归扫描并合并书源。重启后首次打开书架时自动扫描已配置的书源。重叠路径只收录一次。移除对应行可移除本地目录，清空服务地址并保存可停用 WebDAV 并清除保存的密码。原文件和阅读记录都会保留。书源设置和阅读进度保存在应用数据目录的 `bookshelf.properties`。

- 书架只收录 **TXT、EPUB、MOBI、PDF、AZW3**。支持按来源筛选、搜索、最近阅读和续读。仅在书架点开 TXT 时使用只读阅读器，其他入口仍使用文本编辑器。
- 本地 EPUB 读取书名、作者、内嵌封面并按章节顺序提取正文。WebDAV 优先使用同目录同名的 JPG、JPEG 或 PNG（上限 8 MB）。没有同名图片时，使用 HTTP Range 分段读取 EPUB、MOBI、AZW3 或 PDF 封面，TXT 仅使用同名图片。服务器忽略 Range 时会临时接收完整文件，打开正文仍需单独下载。
- WebDAV 缩略图保存在应用数据目录的 `covers/webdav`。重新刮削会枚举目录，比较书籍和封面图的 ETag、修改时间及大小，复用未变化的封面。服务器缺少 ETag 和修改时间时，缓存 24 小时后在下次扫描时重新检查。
- 阅读器支持连续滚动和按屏翻页。点击左右边缘或按方向键、Page Up / Page Down 翻页，点击中间隐藏或恢复工具栏，F11 切换全屏。拖动进度条定位，点击右下角进度输入页码或百分比。目录侧栏可查看书签，Ctrl+F 搜索正文（PDF 搜索目录）。
- PDF 保留原版页面，缩放时切换到滚动模式。EPUB 支持章节标题、代码块和内嵌位图。文字阅读可调整字号、行距、版心和纸张颜色。TXT、MOBI、AZW3 正文及 EPUB 解析的章节上限为 32 MB。MOBI 和 AZW3 支持无加密、未压缩或 PalmDOC 压缩的正文，不支持 HUFF/CDIC、DRM 和复杂版式还原。
- **设置持久化**：自动保存到用户目录下的 JSON 文件 `~/.zllcy-read-write/config.json`（Windows 为 `%USERPROFILE%\.zllcy-read-write\config.json`，可通过 `-Dzllcy.home=<目录>` 覆盖）：主题、字体大小、窗口大小与最大化状态、侧边栏状态、最近文件、JSON 缩进、行号 / 自动换行等。

### 文件关联（Windows）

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

```bash
JAVA_HOME="/c/Program Files/Java/jdk-21" mvn test
```

共 149 个单元测试（JUnit 5）：`core` 模块 136 个，`desktop` 模块 13 个，覆盖：

- `JsonFormatterTest`（27）：格式化 / 压缩 / 校验、错误行列定位、键顺序与字面量保留、嵌套深度限制
- `TextEditsTest`（20）：多行缩进 / 反缩进、选区映射、边界情况
- `SearchEngineTest`（17）：字面量与正则查找、回绕、替换与分组引用、零长度匹配
- `TextFileIOTest`（13）：编码检测与写出、BOM、换行符转换、原子写入、GBK 不可编码字符报错
- `SyntaxHighlighterTest`（12）：JSON / 日志语法着色区间、超长文本自动禁用高亮（核心层 `HighlightSpan`）
- `MarkdownParserTest`（9）：Markdown 块级与行内解析（标题、围栏代码、列表与任务项、引用、表格、链接 / 图片、强调、换行）
- `MarkdownEditsTest`（18）：Markdown 加粗 / 斜体 / 删除线 / 行内代码的包裹与取消、标题 / 引用 / 列表前缀切换、链接 / 图片、代码块 / 表格 / 分隔线插入与选区映射
- `AppConfigTest`（9）：默认值、持久化、非法值归一化与截断（使用内存 `ConfigStore`）
- `JsonFileConfigStoreTest`（6）：JSON 设置文件读写、转义、类型保持、损坏文件回退与 AppConfig 集成
- `MarkdownHighlighterTest`（5）：Markdown 文件扩展名识别、源码高亮样式区间、未闭合标记容错与超长文本禁用
- `RichTextFxStyleSpansTest`（2）：核心层高亮区间转换为 RichTextFX `StyleSpans` 的长度与样式类校验
- `FileAssociationsTest`（3）：文件关联后缀列表、后缀规范化与过滤
- `UserChoiceHashTest`（3）：Windows 11 24H2+ `UserChoiceLatest` 哈希计算与规范化输入校验
- `MarkdownViewModeTest`（2）：Markdown 视图模式的三态循环顺序与中文显示名称
- `ThemePreferenceTest`（3）：主题偏好配置值解析、默认回退与固定主题解析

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

用户设置保存在用户目录下的：

```
~/.zllcy-read-write/config.json
```

Windows 下即 `C:\Users\<用户名>\.zllcy-read-write\config.json`。文件为可读的 JSON 格式，可以直接备份或手动修改（例如主题 `"theme": "light" / "dark" / "system"`、窗口大小、最近打开的文件等），修改后重启应用生效。开发或测试时可以通过系统属性 `zllcy.home` 指定其他数据目录。

## 快捷键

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

```
pom.xml                           Maven 父工程（聚合 core 与 desktop）
core/                             桌面端与 Android 端共用的纯 Java 核心（Java 17 字节码，不依赖 JavaFX / RichTextFX）
├── build.gradle.kts              供后续 Android Gradle 工程直接复用同一份核心源码
├── pom.xml
└── src/main/java/com/zllcy/readwrite/
    ├── AppVersion.java            版本号读取（由 Maven / Gradle 过滤 version.properties 写入）
    ├── model/                     文档模型
    │   ├── Document.java          路径、语言、编码、换行符、修改时间等文档状态
    │   ├── Language.java          语言模式（PLAIN / JSON / LOG / MARKDOWN）
    │   ├── EncodingType.java      编码枚举与自动检测（BOM / UTF-8 合法性 / NUL 检测）
    │   └── LineEnding.java        CRLF / LF / CR
    ├── io/
    │   ├── TextFileIO.java        文件读取、编码解码、原子写入
    │   ├── AppConfig.java       设置项与类型转换（依赖注入的 ConfigStore）
    │   ├── JsonFileConfigStore.java  基于 config.json 的设置存储（临时文件 + 原子替换）
    │   ├── ConfigStore.java     设置键值存储接口（平台无关）
    │   └── AppDataPaths.java      应用数据目录布局（home / config.json）
    ├── json/
    │   ├── JsonFormatter.java     手写递归下降解析器：格式化 / 压缩 / 校验，保留键顺序
    │   ├── JsonError.java         错误位置（行 / 列）与描述
    │   └── JsonParseException.java
    ├── syntax/
    │   ├── HighlightSpan.java     与界面无关的高亮区间（start / end / 样式类）
    │   ├── SyntaxHighlighter.java 语法高亮统一入口，按语言分派
    │   ├── SpanWriter.java        高亮区间构建（保证连续覆盖全文）
    │   ├── JsonHighlighter.java   JSON 词法高亮
    │   ├── LogHighlighter.java    日志级别、时间戳、异常与堆栈高亮
    │   └── MarkdownHighlighter.java  Markdown 源码高亮
    ├── markdown/
    │   ├── MarkdownBlock.java     块级 AST（标题、段落、代码块、引用、列表、分隔线、表格）
    │   ├── MarkdownInline.java    行内 AST（文本、代码、强调、删除线、链接 / 图片、换行）
    │   ├── MarkdownParser.java    块级解析（CommonMark / GFM 常用子集，与界面无关）
    │   ├── MarkdownInlineParser.java  行内解析（转义、行内代码、链接、强调、自动链接等）
    │   └── MarkdownEdits.java     Markdown 格式化编辑（包裹 / 取消标记、行级前缀切换、代码块 / 表格 / 分隔线插入）
    ├── search/
    │   └── SearchEngine.java      查找 / 替换引擎（字面量、正则、分组引用）
    ├── text/
    │   └── TextEdits.java         缩进 / 反缩进等纯文本编辑算法
    └── util/
        └── TextUtils.java         兼容 Android 低版本的 Java 11 String 工具方法
core/src/main/resources/com/zllcy/readwrite/version.properties   版本号资源（构建时过滤）
core/src/test/java/               核心层单元测试

desktop/                          JavaFX 21 桌面客户端
├── pom.xml
└── src/main/java/com/zllcy/readwrite/
    ├── Launcher.java / ReadWriteApp.java   入口（Launcher 保证普通 classpath 下可启动）
    ├── config/
    │   └── AppPaths.java          桌面端数据目录（~/.zllcy-read-write，可用 -Dzllcy.home 覆盖）
    ├── syntax/
    │   └── RichTextFxStyleSpans.java       核心高亮区间 → RichTextFX StyleSpans 适配
    ├── ui/
        ├── MainWindow.java        主窗口：菜单、工具栏、标签页、文件操作与快捷键
        ├── EditorView.java        基于 RichTextFX CodeArea 的编辑器视图
        ├── FileAssociations.java  Windows 文件关联注册 / 取消（HKCU 注册表，含 UserChoiceLatest）
        ├── FileAssociationDialog.java  文件关联设置对话框（勾选后缀）
        ├── UserChoiceHash.java    Windows 11 24H2+ UserChoiceLatest 哈希计算
        ├── EditorContainer.java   标签页容器：普通文档只显示编辑器，Markdown 文档支持仅编辑 / 分栏 / 仅预览
        ├── MarkdownViewMode.java  Markdown 视图模式（仅编辑、编辑与预览、仅预览）
        ├── MarkdownPreview.java   Markdown 阅读预览（AST → JavaFX 文本流 / 表格 / 列表 / 图片）
        ├── FileSidebar.java       文件夹侧边栏
        ├── WelcomePane.java       欢迎页与最近文件
        ├── FindReplaceBar.java    查找 / 替换栏
        ├── StatusBar.java         状态栏（位置、统计、JSON 校验、换行符、编码）
        ├── Dialogs.java           跟随主题的对话框（提示、确认、输入）
        ├── Theme.java             具体生效主题（浅色 / 深色）
        ├── ThemePreference.java   主题偏好（浅色 / 深色 / 跟随系统）
        ├── SystemTheme.java       读取 Windows 系统应用主题
        ├── WindowAppearance.java  Windows 原生标题栏随主题着色（DWM）
        ├── AppIcon.java           应用图标加载（窗口图标、界面展示）
        └── Icons.java             SVG 图标
desktop/src/main/resources/css/
├── app.css                        布局与控件样式
├── light.css                      浅色主题配色与语法着色
└── dark.css                       深色主题配色与语法着色
desktop/src/main/resources/com/zllcy/readwrite/ui/userchoice-tables.txt
                                   UserChoiceLatest 哈希表数据
desktop/src/main/resources/icons/
├── zllcy-read-write.svg                 图标源文件（1024 视图，可无损缩放）
├── zllcy-read-write-16.png ~ -512.png   各尺寸 PNG（窗口图标、欢迎页、关于对话框）
└── zllcy-read-write.ico                 Windows 多尺寸 ICO（16 ~ 256）
desktop/src/test/java/             桌面端适配层单元测试

examples/                          示例文件（sample.json / app.log / notes.txt / notes.md）
docs/images/                       README 使用的应用图标与界面预览图
package/                           Windows 打包脚本（package-windows.cmd / package-windows.ps1）
```

## 架构与后续扩展

参考 `zllcy-music` 的分层方式，项目按平台拆分为「纯 Java 核心 + 桌面端」；后续 Android 版本将作为独立 Gradle 工程复用同一份 `core` 源码：

- **`core`（`zllcy-read-write-core`）**：编译目标为 Java 17，不依赖 JavaFX、RichTextFX。包含文档模型、编码 / 换行符、文件读写、JSON 格式化与校验、查找替换、文本编辑、语法高亮与设置项。核心层通过可注入接口隔离平台能力：
  - `ConfigStore`：`AppConfig` 只依赖该接口读写字符串键值；核心层提供 `JsonFileConfigStore`（保存为单个 `config.json`，临时文件 + 原子替换），桌面端通过 `AppPaths` 注入 `~/.zllcy-read-write`（`AppDataPaths` 抽象数据目录布局），Android 端可注入应用私有目录或提供基于 `SharedPreferences` 的实现。
  - 语法高亮：`SyntaxHighlighter` 输出与界面无关的 `List<HighlightSpan>`（连续覆盖全文，带 `json-key`、`log-error` 等样式类名）；桌面端通过 `RichTextFxStyleSpans` 转换为 RichTextFX 的 `StyleSpans<Collection<String>>` 供 `CodeArea` 渲染，Android 端可将同样的样式类映射为 `Spannable` 颜色。
  - 平台能力隔离：Windows 文件关联依赖 JNA 读写 `HKCU` 注册表并计算 `UserChoiceLatest` 哈希，因此只放在 `desktop` 模块；`core` 不依赖 JNA，可继续直接复用到 Android。
  - `AppVersion`：版本号唯一来源为根 `pom.xml` 的 `<version>`，Maven（及 Gradle）构建时过滤写入 `core` 的 `version.properties`。
- **`desktop`（`zllcy-read-write-desktop`）**：JavaFX 21 桌面客户端与平台实现，负责界面、主题、图标、窗口交互，以及 `AppPaths`、`RichTextFxStyleSpans` 等桌面适配。
- **后续 Android 端**：将新增 `android/` 独立 Gradle 工程，通过 `include(":core")` 与 `project(":core").projectDir = file("../core")` 直接复用 `core` 源码（`core/build.gradle.kts` 已准备好，使用 jsoup 解析 EPUB 章节）；Android 应用包名计划为 `com.zllcy.readwrite.android`，`applicationId` 为 `com.zllcy.readwrite`，minSdk 26（`java.nio.file` 自 API 26 起可用）。
- **Android 端开发注意事项**：`core` 与 Android 代码避免使用 `String.isBlank/strip/repeat/formatted` 等 Java 11+ 字符串 API 以及 `Path.of`、`Files.writeString` 等，改用 `com.zllcy.readwrite.util.TextUtils` 与 `Paths.get`；`List.of` / `Map.of` / `Set.of` 等可通过 core library desugaring 提供；修改 `core` 后请先运行根目录 `mvn test`，后续接入 Android 后再补充 Gradle 构建验证。

## 设计说明

- **文档内部统一使用 LF 换行**：读取时检测原始换行符（CRLF / LF / CR）并记录到 `Document`，保存时按状态栏选择的换行符写出，尽量保留原文件格式。
- **JSON 解析器为手写实现**：不引入第三方 JSON 库，格式化时保留键顺序、重复键与数字 / 字符串字面量原样写法（如 `1.0e+10`、`-0`、`0.50` 以及 `中`、`\/` 等转义形式），只调整空白。
- **Markdown 采用“源码高亮 + 独立 AST 预览”**：
  - `core` 的 `MarkdownHighlighter` 负责源码编辑时的语法着色，与 JSON / 日志共用 `HighlightSpan` 机制；桌面端与未来的 Android 端都可以复用。
  - `core` 的 `markdown` 包把 Markdown 解析为与界面无关的 sealed AST（`MarkdownBlock` / `MarkdownInline`），支持常用 CommonMark / GFM 子集；桌面端 `MarkdownPreview` 只负责把 AST 渲染为 JavaFX 节点，Android 端可复用同一解析结果渲染为原生控件。
  - 预览面板由 `EditorContainer` 在 Markdown 标签页按需创建，输入后通过 `PauseTransition` 防抖刷新；三种视图模式只是在 `SplitPane` 中切换编辑器 / 预览面板的显示，并保存分屏比例，不重新创建编辑器，文本、选区与撤销历史保持不变。
  - 格式编辑算法放在 `core` 的 `MarkdownEdits`，返回“替换区间 + 新选区”；桌面端只对 `CodeArea` 做增量替换，保留撤销历史与光标位置，Android 端可复用同一操作生成编辑指令。
  - 安全与性能：预览不执行原始 HTML、不请求远程资源，远程图片显示为占位文本；本地图片与相对链接以当前文档所在目录为基准解析；文档超过 500,000 字符时暂停实时预览。
- **大文件保护**：文本超过 500,000 字符时自动关闭实时语法高亮，保证编辑流畅。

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
