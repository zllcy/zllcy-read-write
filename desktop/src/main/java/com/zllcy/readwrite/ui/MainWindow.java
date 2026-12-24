package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.AppVersion;
import com.zllcy.readwrite.io.AppConfig;
import com.zllcy.readwrite.io.TextFileIO;
import com.zllcy.readwrite.json.JsonError;
import com.zllcy.readwrite.json.JsonFormatter;
import com.zllcy.readwrite.json.JsonParseException;
import com.zllcy.readwrite.markdown.MarkdownEdits;
import com.zllcy.readwrite.model.Document;
import com.zllcy.readwrite.model.EncodingType;
import com.zllcy.readwrite.model.Language;
import com.zllcy.readwrite.model.LineEnding;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import javafx.util.Duration;
import org.fxmisc.richtext.CodeArea;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 主窗口：菜单栏、工具栏、侧边栏、标签页编辑区、查找替换栏与状态栏的组装与业务协调。
 */
public final class MainWindow {
    public static final String APP_NAME = "ZLLCY READ WRITE";
    public static final String APP_VERSION = AppVersion.get();
    private static final int MIN_FONT_SIZE = 8;
    private static final int MAX_FONT_SIZE = 48;
    private static final int DEFAULT_FONT_SIZE = 14;
    private static final int MAX_SESSION_RECENT = 12;

    private final Stage stage;
    private final AppConfig config;
    private volatile ThemePreference themePreference;
    private volatile Theme theme;
    private final ScheduledExecutorService systemThemeWatcher = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "zllcy-system-theme");
        thread.setDaemon(true);
        return thread;
    });
    private double sidebarDivider;
    private boolean sidebarVisible;
    private boolean exitApproved;
    private int untitledCounter;

    private Scene scene;
    private final BorderPane root = new BorderPane();
    private final SplitPane centerSplit = new SplitPane();
    private final TabPane tabPane = new TabPane();
    private final MenuBar menuBar = new MenuBar();
    private final ToolBar toolBar = new ToolBar();
    private final ToolBar markdownToolBar = new ToolBar();
    private final PauseTransition jsonDelay = new PauseTransition(Duration.millis(250));
    private final PauseTransition markdownDelay = new PauseTransition(Duration.millis(220));
    private MarkdownViewMode markdownViewMode = MarkdownViewMode.SPLIT;

    private final FindReplaceBar findBar;
    private final StatusBar statusBar;
    private final WelcomePane welcomePane;
    private final FileSidebar sidebar;
    private final List<Button> markdownFormatButtons = new ArrayList<>();
    private final Map<MarkdownViewMode, Button> markdownViewButtons = new EnumMap<>(MarkdownViewMode.class);

    private Menu recentMenu;
    private Menu editMenu;
    private Menu formatMenu;
    private MenuItem boldFormatItem;
    private Menu markdownViewMenu;
    private CheckMenuItem viewSidebarItem;
    private CheckMenuItem viewLineNumbersItem;
    private CheckMenuItem viewWordWrapItem;
    private RadioMenuItem markdownEditOnlyItem;
    private RadioMenuItem markdownSplitItem;
    private RadioMenuItem markdownPreviewOnlyItem;
    private RadioMenuItem lightThemeItem;
    private RadioMenuItem darkThemeItem;
    private RadioMenuItem systemThemeItem;

    private MenuItem saveItem;
    private MenuItem saveAsItem;
    private MenuItem saveAllItem;
    private MenuItem reloadItem;
    private MenuItem closeTabItem;
    private MenuItem findItem;
    private MenuItem replaceItem;
    private MenuItem findNextItem;
    private MenuItem findPreviousItem;
    private MenuItem gotoLineItem;
    private MenuItem formatJsonItem;
    private MenuItem minifyJsonItem;
    private MenuItem validateJsonItem;

    private Button tbSave;
    private Button tbFind;
    private Button tbReplace;
    private Button tbJson;
    private Button tbSidebar;
    private Button tbTheme;

    public MainWindow(Stage stage, AppConfig config) {
        this.stage = stage;
        this.config = config;
        this.themePreference = ThemePreference.fromId(config.getTheme());
        this.theme = themePreference.resolve();
        this.sidebarDivider = config.getSidebarDivider();

        if (!root.getStyleClass().contains("root")) {
            root.getStyleClass().add("root");
        }
        root.getStyleClass().add("app-root");
        applyUiFont();

        findBar = new FindReplaceBar(() -> {
            EditorView view = activeEditor();
            return view == null ? null : view.codeArea();
        });
        statusBar = new StatusBar(this::changeLineEnding, this::convertEncoding, this::reopenWithEncoding);
        welcomePane = new WelcomePane(this::newDocument, this::openFileDialog, this::openFolderDialog,
                this::openBookshelf, this::openFile, () -> {
                    config.clearRecentFiles();
                    refreshRecentUi();
                });
        sidebar = new FileSidebar(this::openFile, this::openFolderDialog,
                this::createNewFileInFolder, this::revealInExplorer);

        jsonDelay.setOnFinished(e -> {
            EditorView view = activeEditor();
            if (view != null && view.document().language() == Language.JSON) {
                updateJsonStatus(view);
            }
        });
        markdownDelay.setOnFinished(e -> {
            EditorView view = activeEditor();
            if (view != null && view.document().language() == Language.MARKDOWN) {
                EditorContainer container = containerOf(view);
                if (container != null) {
                    container.refreshMarkdownPreview();
                }
            }
        });

        buildMenus();
        buildToolbar();
        buildMarkdownToolbar();
        buildLayout();

        Path lastFolder = config.getLastFolder();
        if (lastFolder != null && Files.isDirectory(lastFolder)) {
            sidebar.setFolder(lastFolder);
        }
        applySidebarVisibility(config.isSidebarVisible(), false);
        refreshRecentUi();
        updateThemeUi();
        updateContentState();
        systemThemeWatcher.scheduleWithFixedDelay(this::pollSystemTheme, 1, 1, TimeUnit.SECONDS);
    }

    /** 停止后台系统主题监听（应用退出时调用）。 */
    public void shutdown() {
        systemThemeWatcher.shutdownNow();
    }

    /** 供 ReadWriteApp 放入 Scene 的根节点。 */
    public Parent rootNode() {
        return root;
    }

    // =====================================================================
    // 界面构建
    // =====================================================================

    private void applyUiFont() {
        List<String> installed = Font.getFamilies();
        List<String> candidates = List.of("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC",
                "Noto Sans CJK SC", "Source Han Sans SC", "Segoe UI", "Helvetica Neue");
        for (String candidate : candidates) {
            for (String family : installed) {
                if (family.equalsIgnoreCase(candidate)) {
                    String escaped = family.replace("\\", "\\\\").replace("'", "\\'");
                    root.setStyle("-fx-font-family: '" + escaped + "';");
                    return;
                }
            }
        }
    }

    private static KeyCombination shortcut(KeyCode code, KeyCombination.Modifier... extra) {
        List<KeyCombination.Modifier> modifiers = new ArrayList<>();
        modifiers.add(KeyCombination.SHORTCUT_DOWN);
        modifiers.addAll(List.of(extra));
        return new KeyCodeCombination(code, modifiers.toArray(KeyCombination.Modifier[]::new));
    }

    private static MenuItem item(String text, KeyCombination accelerator, Runnable action) {
        MenuItem menuItem = new MenuItem(text);
        if (accelerator != null) {
            menuItem.setAccelerator(accelerator);
        }
        menuItem.setOnAction(e -> action.run());
        return menuItem;
    }

    private void buildMenus() {
        menuBar.getStyleClass().add("main-menu-bar");
        menuBar.getMenus().addAll(buildFileMenu(), buildEditMenu(), buildSearchMenu(),
                buildFormatMenu(), buildViewMenu(),
                buildToolsMenu(), buildHelpMenu());
    }

    private HBox buildToolbarRow() {
        Button shelf = toolButton("bookshelf", "打开书架", this::openBookshelf);
        shelf.setText("书架");
        shelf.getStyleClass().add("menu-shelf");
        shelf.setMinWidth(Button.USE_PREF_SIZE);
        tbSidebar = toolButton("sidebar", "显示/隐藏侧边栏 (Ctrl+B)",
                () -> applySidebarVisibility(!sidebarVisible, true));
        tbTheme = toolButton("moon", "切换主题", this::toggleTheme);
        Separator divider = new Separator(Orientation.VERTICAL);
        divider.setMaxHeight(16);
        toolBar.setMinWidth(0);
        toolBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(toolBar, Priority.ALWAYS);
        HBox row = new HBox(toolBar, tbSidebar, tbTheme, divider, shelf);
        row.getStyleClass().add("toolbar-row");
        return row;
    }

    private Bookshelf bookshelf;

    private void openBookshelf() {
        if (bookshelf == null) bookshelf = new Bookshelf(stage, theme);
        bookshelf.show();
    }

    private Menu buildFileMenu() {
        Menu fileMenu = new Menu("文件");

        MenuItem newItem = item("新建", shortcut(KeyCode.N), this::newDocument);
        MenuItem openItem = item("打开…", shortcut(KeyCode.O), this::openFileDialog);
        MenuItem openFolderItem = item("打开文件夹…", shortcut(KeyCode.O, KeyCombination.SHIFT_DOWN), this::openFolderDialog);

        recentMenu = new Menu("最近打开");

        saveItem = item("保存", shortcut(KeyCode.S), this::saveActiveDocument);
        saveAsItem = item("另存为…", shortcut(KeyCode.S, KeyCombination.SHIFT_DOWN), this::saveActiveDocumentAs);
        saveAllItem = item("全部保存", null, this::saveAll);
        reloadItem = item("重新加载", new KeyCodeCombination(KeyCode.F5), this::reloadActiveDocument);
        closeTabItem = item("关闭标签页", shortcut(KeyCode.W), this::closeActiveTab);
        MenuItem exitItem = item("退出", shortcut(KeyCode.Q), this::requestExit);

        fileMenu.getItems().addAll(newItem, openItem, openFolderItem, recentMenu,
                new SeparatorMenuItem(), saveItem, saveAsItem, saveAllItem, reloadItem,
                new SeparatorMenuItem(), closeTabItem, new SeparatorMenuItem(), exitItem);
        return fileMenu;
    }

    private Menu buildEditMenu() {
        editMenu = new Menu("编辑");
        MenuItem undo = item("撤销", shortcut(KeyCode.Z), this::editUndo);
        MenuItem redo = item("重做", shortcut(KeyCode.Y), this::editRedo);
        MenuItem cut = item("剪切", shortcut(KeyCode.X), this::editCut);
        MenuItem copy = item("复制", shortcut(KeyCode.C), this::editCopy);
        MenuItem paste = item("粘贴", shortcut(KeyCode.V), this::editPaste);
        MenuItem delete = item("删除", null, this::editDelete);
        MenuItem selectAll = item("全选", shortcut(KeyCode.A), this::editSelectAll);
        editMenu.getItems().addAll(undo, redo, new SeparatorMenuItem(), cut, copy, paste, delete,
                new SeparatorMenuItem(), selectAll);
        return editMenu;
    }

    private Menu buildSearchMenu() {
        Menu searchMenu = new Menu("搜索");
        findItem = item("查找…", shortcut(KeyCode.F), () -> showFind(false));
        replaceItem = item("替换…", shortcut(KeyCode.H), () -> showFind(true));
        findNextItem = item("查找下一个", new KeyCodeCombination(KeyCode.F3), this::findNext);
        findPreviousItem = item("查找上一个", new KeyCodeCombination(KeyCode.F3, KeyCombination.SHIFT_DOWN),
                this::findPrevious);
        gotoLineItem = item("转到行…", shortcut(KeyCode.G), this::gotoLine);
        searchMenu.getItems().addAll(findItem, replaceItem, new SeparatorMenuItem(),
                findNextItem, findPreviousItem, new SeparatorMenuItem(), gotoLineItem);
        return searchMenu;
    }

    private Menu buildFormatMenu() {
        formatMenu = new Menu("格式");
        boldFormatItem = item("加粗", null, () -> applyMarkdownFormat(MarkdownEdits::bold));
        MenuItem italic = item("斜体", shortcut(KeyCode.I), () -> applyMarkdownFormat(MarkdownEdits::italic));
        MenuItem strikethrough = item("删除线", null, () -> applyMarkdownFormat(MarkdownEdits::strikethrough));
        MenuItem inlineCode = item("行内代码", null, () -> applyMarkdownFormat(MarkdownEdits::inlineCode));

        Menu headingMenu = new Menu("标题");
        String[] headingNames = {"一级标题", "二级标题", "三级标题", "四级标题", "五级标题", "六级标题"};
        for (int level = 1; level <= 6; level++) {
            final int targetLevel = level;
            headingMenu.getItems().add(item(headingNames[level - 1], null,
                    () -> applyMarkdownFormat((text, start, end) -> MarkdownEdits.heading(text, start, end, targetLevel))));
        }

        MenuItem quote = item("引用", null, () -> applyMarkdownFormat(MarkdownEdits::blockquote));
        MenuItem unordered = item("无序列表", null, () -> applyMarkdownFormat(MarkdownEdits::unorderedList));
        MenuItem ordered = item("有序列表", null, () -> applyMarkdownFormat(MarkdownEdits::orderedList));
        MenuItem task = item("任务列表", null, () -> applyMarkdownFormat(MarkdownEdits::taskList));
        MenuItem link = item("链接", shortcut(KeyCode.K), () -> applyMarkdownFormat(MarkdownEdits::link));
        MenuItem image = item("图片", null, () -> applyMarkdownFormat(MarkdownEdits::image));
        MenuItem codeBlock = item("代码块", null, () -> applyMarkdownFormat(MarkdownEdits::codeBlock));
        MenuItem table = item("表格", null, () -> applyMarkdownFormat(MarkdownEdits::table));
        MenuItem horizontalRule = item("分隔线", null, () -> applyMarkdownFormat(MarkdownEdits::horizontalRule));

        formatMenu.getItems().addAll(boldFormatItem, italic, strikethrough, inlineCode,
                new SeparatorMenuItem(), headingMenu, quote, new SeparatorMenuItem(),
                unordered, ordered, task, new SeparatorMenuItem(),
                link, image, codeBlock, table, new SeparatorMenuItem(), horizontalRule);
        formatMenu.setDisable(true);
        return formatMenu;
    }

    private Menu buildViewMenu() {
        Menu viewMenu = new Menu("视图");

        viewSidebarItem = new CheckMenuItem("显示侧边栏");
        viewSidebarItem.setAccelerator(shortcut(KeyCode.B));
        viewSidebarItem.setSelected(sidebarVisible);
        viewSidebarItem.setOnAction(e -> applySidebarVisibility(viewSidebarItem.isSelected(), true));

        viewLineNumbersItem = new CheckMenuItem("显示行号");
        viewLineNumbersItem.setSelected(config.isLineNumbers());
        viewLineNumbersItem.setOnAction(e -> {
            boolean show = viewLineNumbersItem.isSelected();
            config.setLineNumbers(show);
            forEachView(view -> view.setLineNumbers(show));
        });

        viewWordWrapItem = new CheckMenuItem("自动换行");
        viewWordWrapItem.setSelected(config.isWordWrap());
        viewWordWrapItem.setOnAction(e -> {
            boolean wrap = viewWordWrapItem.isSelected();
            config.setWordWrap(wrap);
            forEachView(view -> view.setWordWrap(wrap));
        });

        ToggleGroup markdownViewGroup = new ToggleGroup();
        markdownEditOnlyItem = markdownViewOption("仅编辑", MarkdownViewMode.EDIT_ONLY, markdownViewGroup);
        markdownSplitItem = markdownViewOption("编辑与预览", MarkdownViewMode.SPLIT, markdownViewGroup);
        markdownPreviewOnlyItem = markdownViewOption("仅预览", MarkdownViewMode.PREVIEW_ONLY, markdownViewGroup);
        markdownSplitItem.setSelected(true);
        MenuItem cycleMarkdownView = item("循环切换（编辑 / 分栏 / 预览）",
                shortcut(KeyCode.P, KeyCombination.SHIFT_DOWN), this::cycleMarkdownViewMode);
        markdownViewMenu = new Menu("Markdown 视图");
        markdownViewMenu.getItems().addAll(markdownEditOnlyItem, markdownSplitItem,
                markdownPreviewOnlyItem, new SeparatorMenuItem(), cycleMarkdownView);
        markdownViewMenu.setDisable(true);

        MenuItem zoomIn = item("放大字体", shortcut(KeyCode.EQUALS), () -> changeFontSize(1));
        MenuItem zoomOut = item("缩小字体", shortcut(KeyCode.MINUS), () -> changeFontSize(-1));
        MenuItem zoomReset = item("重置字体大小", shortcut(KeyCode.DIGIT0), this::resetFontSize);

        ToggleGroup themeGroup = new ToggleGroup();
        lightThemeItem = new RadioMenuItem("浅色");
        lightThemeItem.setToggleGroup(themeGroup);
        lightThemeItem.setOnAction(e -> selectThemePreference(ThemePreference.LIGHT, true));
        darkThemeItem = new RadioMenuItem("深色");
        darkThemeItem.setToggleGroup(themeGroup);
        darkThemeItem.setOnAction(e -> selectThemePreference(ThemePreference.DARK, true));
        systemThemeItem = new RadioMenuItem("跟随系统");
        systemThemeItem.setToggleGroup(themeGroup);
        systemThemeItem.setOnAction(e -> selectThemePreference(ThemePreference.SYSTEM, true));
        Menu themeMenu = new Menu("主题");
        themeMenu.getItems().addAll(lightThemeItem, darkThemeItem, systemThemeItem);

        viewMenu.getItems().addAll(viewSidebarItem, viewLineNumbersItem, viewWordWrapItem,
                markdownViewMenu, new SeparatorMenuItem(), zoomIn, zoomOut, zoomReset,
                new SeparatorMenuItem(), themeMenu);
        return viewMenu;
    }

    private RadioMenuItem markdownViewOption(String text, MarkdownViewMode mode, ToggleGroup group) {
        RadioMenuItem option = new RadioMenuItem(text);
        option.setToggleGroup(group);
        option.setOnAction(e -> setMarkdownViewMode(mode));
        return option;
    }

    private Menu buildToolsMenu() {
        Menu toolsMenu = new Menu("工具");
        formatJsonItem = item("格式化 JSON", shortcut(KeyCode.F, KeyCombination.SHIFT_DOWN), this::formatJson);
        minifyJsonItem = item("压缩 JSON", shortcut(KeyCode.M, KeyCombination.SHIFT_DOWN), this::minifyJson);
        validateJsonItem = item("校验 JSON", shortcut(KeyCode.V, KeyCombination.SHIFT_DOWN), this::validateJson);

        ToggleGroup indentGroup = new ToggleGroup();
        RadioMenuItem indent2 = new RadioMenuItem("2 个空格");
        indent2.setToggleGroup(indentGroup);
        indent2.setSelected(config.getJsonIndent() == 2);
        indent2.setOnAction(e -> config.setJsonIndent(2));
        RadioMenuItem indent4 = new RadioMenuItem("4 个空格");
        indent4.setToggleGroup(indentGroup);
        indent4.setSelected(config.getJsonIndent() == 4);
        indent4.setOnAction(e -> config.setJsonIndent(4));
        Menu indentMenu = new Menu("JSON 缩进");
        indentMenu.getItems().addAll(indent2, indent4);

        MenuItem assocItem = item("文件关联（勾选后缀）…", null,
                () -> FileAssociationDialog.show(stage, theme));

        toolsMenu.getItems().addAll(formatJsonItem, minifyJsonItem, validateJsonItem,
                new SeparatorMenuItem(), indentMenu, new SeparatorMenuItem(), assocItem);
        return toolsMenu;
    }

    private Menu buildHelpMenu() {
        Menu helpMenu = new Menu("帮助");
        MenuItem shortcutsItem = item("快捷键一览", new KeyCodeCombination(KeyCode.F1), this::showShortcuts);
        MenuItem aboutItem = item("关于 " + APP_NAME, null, this::showAbout);
        helpMenu.getItems().addAll(shortcutsItem, aboutItem);
        return helpMenu;
    }

    private void buildToolbar() {
        Button tbNew = toolButton("file-plus", "新建 (Ctrl+N)", this::newDocument);
        Button tbOpen = toolButton("folder-open", "打开文件 (Ctrl+O)", this::openFileDialog);
        tbSave = toolButton("save", "保存 (Ctrl+S)", this::saveActiveDocument);
        tbFind = toolButton("search", "查找 (Ctrl+F)", () -> showFind(false));
        tbReplace = toolButton("replace", "替换 (Ctrl+H)", () -> showFind(true));
        tbJson = toolButton("braces", "格式化 JSON (Ctrl+Shift+F)", this::formatJson);

        toolBar.getStyleClass().add("main-toolbar");
        toolBar.setFocusTraversable(false);
        toolBar.getItems().addAll(tbNew, tbOpen, tbSave, new Separator(Orientation.VERTICAL),
                tbFind, tbReplace, new Separator(Orientation.VERTICAL), tbJson);
    }

    private Button toolButton(String iconName, String tooltip, Runnable action) {
        Button button = new Button();
        button.setGraphic(Icons.icon(iconName, 17));
        button.getStyleClass().add("tool-button");
        button.setTooltip(new Tooltip(tooltip));
        button.setFocusTraversable(false);
        button.setOnAction(e -> action.run());
        return button;
    }

    private void buildMarkdownToolbar() {
        markdownToolBar.getStyleClass().add("markdown-toolbar");
        markdownToolBar.setFocusTraversable(false);
        markdownToolBar.setVisible(false);
        markdownToolBar.setManaged(false);

        Button editOnly = markdownViewModeButton("编辑", "仅编辑", MarkdownViewMode.EDIT_ONLY);
        Button split = markdownViewModeButton("分栏", "编辑与预览", MarkdownViewMode.SPLIT);
        Button previewOnly = markdownViewModeButton("预览", "仅预览（Ctrl+Shift+P 循环切换）",
                MarkdownViewMode.PREVIEW_ONLY);

        Button bold = markdownIconButton("format-bold", "加粗 (Ctrl+B)", () -> applyMarkdownFormat(MarkdownEdits::bold));
        Button italic = markdownIconButton("format-italic", "斜体 (Ctrl+I)", () -> applyMarkdownFormat(MarkdownEdits::italic));
        Button strike = markdownIconButton("format-strikethrough", "删除线",
                () -> applyMarkdownFormat(MarkdownEdits::strikethrough));
        Button inlineCode = markdownIconButton("code", "行内代码",
                () -> applyMarkdownFormat(MarkdownEdits::inlineCode));

        Button h1 = markdownTextButton("H1", "md-heading-button", "一级标题",
                () -> applyMarkdownFormat((text, start, end) -> MarkdownEdits.heading(text, start, end, 1)));
        Button h2 = markdownTextButton("H2", "md-heading-button", "二级标题",
                () -> applyMarkdownFormat((text, start, end) -> MarkdownEdits.heading(text, start, end, 2)));
        Button h3 = markdownTextButton("H3", "md-heading-button", "三级标题",
                () -> applyMarkdownFormat((text, start, end) -> MarkdownEdits.heading(text, start, end, 3)));

        Button quote = markdownIconButton("quote", "引用", () -> applyMarkdownFormat(MarkdownEdits::blockquote));
        Button bullet = markdownIconButton("list-bullet", "无序列表",
                () -> applyMarkdownFormat(MarkdownEdits::unorderedList));
        Button ordered = markdownIconButton("list-numbered", "有序列表",
                () -> applyMarkdownFormat(MarkdownEdits::orderedList));
        Button task = markdownIconButton("task-list", "任务列表",
                () -> applyMarkdownFormat(MarkdownEdits::taskList));

        Button link = markdownIconButton("link", "链接 (Ctrl+K)", () -> applyMarkdownFormat(MarkdownEdits::link));
        Button image = markdownIconButton("image", "图片", () -> applyMarkdownFormat(MarkdownEdits::image));
        Button codeBlock = markdownIconButton("braces", "代码块",
                () -> applyMarkdownFormat(MarkdownEdits::codeBlock));
        Button table = markdownIconButton("table", "表格", () -> applyMarkdownFormat(MarkdownEdits::table));
        Button rule = markdownIconButton("horizontal-rule", "分隔线",
                () -> applyMarkdownFormat(MarkdownEdits::horizontalRule));

        markdownToolBar.getItems().addAll(editOnly, split, previewOnly,
                new Separator(Orientation.VERTICAL),
                bold, italic, strike, inlineCode,
                new Separator(Orientation.VERTICAL), h1, h2, h3,
                new Separator(Orientation.VERTICAL), quote, bullet, ordered, task,
                new Separator(Orientation.VERTICAL), link, image, codeBlock, table, rule);
        markdownFormatButtons.addAll(List.of(bold, italic, strike, inlineCode,
                h1, h2, h3, quote, bullet, ordered, task, link, image, codeBlock, table, rule));
    }

    private Button markdownViewModeButton(String text, String tip, MarkdownViewMode mode) {
        Button button = markdownTextButton(text, "md-view-mode-button", tip,
                () -> setMarkdownViewMode(mode));
        markdownViewButtons.put(mode, button);
        return button;
    }

    private Button markdownIconButton(String iconName, String tip, Runnable action) {
        Button button = new Button();
        button.setGraphic(Icons.icon(iconName, 17));
        button.getStyleClass().addAll("tool-button", "md-tool-button");
        button.setTooltip(new Tooltip(tip));
        button.setFocusTraversable(false);
        button.setOnAction(e -> action.run());
        return button;
    }

    private Button markdownTextButton(String text, String styleClass, String tip, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().addAll("tool-button", "md-tool-button", styleClass);
        button.setTooltip(new Tooltip(tip));
        button.setFocusTraversable(false);
        button.setOnAction(e -> action.run());
        return button;
    }

    private void buildLayout() {
        tabPane.getStyleClass().add("editor-tabs");
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.ALL_TABS);
        tabPane.setTabDragPolicy(TabPane.TabDragPolicy.REORDER);
        tabPane.setMinSize(0, 0);
        tabPane.setVisible(false);
        tabPane.setManaged(false);
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> onActiveTabChanged());

        StackPane contentStack = new StackPane(welcomePane, tabPane);
        contentStack.getStyleClass().add("content-stack");
        contentStack.setMinSize(0, 0);
        VBox.setVgrow(contentStack, Priority.ALWAYS);

        VBox editorArea = new VBox(findBar, contentStack);
        editorArea.getStyleClass().add("editor-area");
        editorArea.setMinSize(0, 0);

        centerSplit.getStyleClass().add("center-split");
        centerSplit.setMinSize(0, 0);
        centerSplit.getItems().setAll(editorArea);

        VBox topArea = new VBox(menuBar, buildToolbarRow(), markdownToolBar);
        topArea.getStyleClass().add("top-area");

        root.setTop(topArea);
        root.setCenter(centerSplit);
        root.setBottom(statusBar);
    }

    // =====================================================================
    // Scene 初始化（主题、快捷键过滤、拖放）
    // =====================================================================

    public void initializeScene(Scene scene) {
        this.scene = scene;
        Theme.apply(scene, theme);
        stage.showingProperty().addListener((obs, wasShowing, showing) -> {
            if (showing) {
                applyWindowAppearance();
                Platform.runLater(this::applyWindowAppearance);
            }
        });
        if (stage.isShowing()) {
            applyWindowAppearance();
            Platform.runLater(this::applyWindowAppearance);
        }
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE && findBar.isShowing()) {
                findBar.close();
                event.consume();
            }
        });
        scene.setOnDragOver(event -> {
            Dragboard board = event.getDragboard();
            if (board.hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        scene.setOnDragDropped(event -> {
            Dragboard board = event.getDragboard();
            boolean success = false;
            if (board.hasFiles()) {
                for (File file : board.getFiles()) {
                    Path path = file.toPath();
                    if (Files.isDirectory(path)) {
                        openFolder(path);
                    } else {
                        openFile(path);
                    }
                }
                success = !board.getFiles().isEmpty();
            }
            event.setDropCompleted(success);
            event.consume();
        });
        Platform.runLater(() -> {
            if (centerSplit.getItems().contains(sidebar)) {
                centerSplit.setDividerPositions(sidebarDivider);
            }
        });
    }

    /**
     * 处理命令行传入的文件或文件夹路径。
     */
    public void openStartupTargets(List<String> args) {
        if (args == null) {
            return;
        }
        for (String arg : args) {
            if (arg == null || arg.isBlank() || arg.startsWith("-")) {
                continue;
            }
            Path path;
            try {
                path = Path.of(arg);
            } catch (InvalidPathException e) {
                continue;
            }
            if (Files.isDirectory(path)) {
                openFolder(path);
            } else if (Files.exists(path)) {
                openFile(path);
            } else {
                Dialogs.error(stage, theme, "无法打开", "路径不存在", "找不到路径：\n" + path);
            }
        }
    }

    // =====================================================================
    // 退出与窗口状态
    // =====================================================================

    /**
     * 逐个确认并关闭所有未保存的标签页。返回 true 表示可以退出。
     */
    public boolean confirmExit() {
        for (Tab tab : new ArrayList<>(tabPane.getTabs())) {
            if (!closeTab(tab)) {
                return false;
            }
        }
        exitApproved = true;
        return true;
    }

    public boolean isExitApproved() {
        return exitApproved;
    }

    public void saveWindowState() {
        config.setWindowMaximized(stage.isMaximized());
        if (!stage.isMaximized() && stage.getWidth() > 0 && stage.getHeight() > 0) {
            config.setWindowWidth(stage.getWidth());
            config.setWindowHeight(stage.getHeight());
        }
        if (centerSplit.getItems().contains(sidebar)) {
            double[] positions = centerSplit.getDividerPositions();
            if (positions.length > 0 && positions[0] > 0.05 && positions[0] < 0.8) {
                config.setSidebarDivider(positions[0]);
            }
        }
        config.flush();
    }

    private void requestExit() {
        stage.fireEvent(new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST));
    }

    // =====================================================================
    // 标签页与编辑器
    // =====================================================================

    private EditorView activeEditor() {
        Tab tab = tabPane.getSelectionModel().getSelectedItem();
        if (tab == null) {
            return null;
        }
        return viewOf(tab.getContent());
    }

    private static EditorView viewOf(Node content) {
        if (content instanceof EditorContainer container) {
            return container.editor();
        }
        if (content instanceof EditorView view) {
            return view;
        }
        return null;
    }

    private Tab tabOf(EditorView view) {
        for (Tab tab : tabPane.getTabs()) {
            if (viewOf(tab.getContent()) == view) {
                return tab;
            }
        }
        return null;
    }

    private EditorContainer containerOf(EditorView view) {
        Tab tab = tabOf(view);
        return tab != null && tab.getContent() instanceof EditorContainer container ? container : null;
    }

    private void forEachView(java.util.function.Consumer<EditorView> action) {
        for (Tab tab : tabPane.getTabs()) {
            EditorView view = viewOf(tab.getContent());
            if (view != null) {
                action.accept(view);
            }
        }
    }

    private EditorView createEditorView(Document document, String initialText) {
        EditorView view = new EditorView(document, initialText, config, theme);
        EditorContainer container = new EditorContainer(view);
        Tab tab = new Tab();
        tab.setContent(container);
        tab.setClosable(true);
        tab.setTooltip(new Tooltip(document.displayPath()));
        tab.setOnCloseRequest(event -> {
            event.consume();
            closeTab(tab);
        });
        updateTabPresentation(tab, view);

        CodeArea area = view.codeArea();
        area.textProperty().addListener((obs, oldText, newText) -> onEditorTextChanged(view, tab));
        area.caretPositionProperty().addListener(obs -> {
            if (activeEditor() == view) {
                updateCaretStatus(view);
            }
        });
        area.selectionProperty().addListener(obs -> {
            if (activeEditor() == view) {
                updateCaretStatus(view);
            }
        });
        installEditorContextMenu(view);
        container.updateMarkdownView(markdownViewMode);

        tabPane.getTabs().add(tab);
        tabPane.getSelectionModel().select(tab);
        updateContentState();
        focusActiveContent();
        Platform.runLater(() -> {
            if (activeEditor() == view) {
                focusActiveContent();
            }
        });
        return view;
    }

    private void updateTabPresentation(Tab tab, EditorView view) {
        Document document = view.document();
        boolean dirty = view.isDirty();
        tab.setText((dirty ? "● " : "") + document.displayTitle());
        if (tab.getTooltip() == null) {
            tab.setTooltip(new Tooltip(document.displayPath()));
        } else {
            tab.getTooltip().setText(document.displayPath());
        }
    }

    private void updateWindowTitle() {
        EditorView view = activeEditor();
        if (view == null) {
            stage.setTitle(APP_NAME);
            return;
        }
        Document document = view.document();
        String dirtyMark = view.isDirty() ? "● " : "";
        stage.setTitle(dirtyMark + document.displayTitle() + " — " + APP_NAME);
    }

    private void updateContentState() {
        boolean hasTabs = !tabPane.getTabs().isEmpty();
        tabPane.setVisible(hasTabs);
        tabPane.setManaged(hasTabs);
        welcomePane.setVisible(!hasTabs);
        welcomePane.setManaged(!hasTabs);
        if (!hasTabs) {
            statusBar.setIdle();
            refreshRecentUi();
        }
        updateWindowTitle();
        updateActions();
    }

    private boolean closeTab(Tab tab) {
        EditorView view = viewOf(tab.getContent());
        if (view != null && view.isDirty()) {
            Dialogs.SaveChoice choice = Dialogs.confirmSave(stage, theme, view.document().displayTitle());
            if (choice == Dialogs.SaveChoice.CANCEL) {
                return false;
            }
            if (choice == Dialogs.SaveChoice.SAVE && !saveDocument(view)) {
                return false;
            }
        }
        tabPane.getTabs().remove(tab);
        if (view != null) {
            view.dispose();
        }
        updateContentState();
        return true;
    }

    private void closeActiveTab() {
        Tab tab = tabPane.getSelectionModel().getSelectedItem();
        if (tab != null) {
            closeTab(tab);
        }
    }

    private void onActiveTabChanged() {
        EditorView view = activeEditor();
        if (view == null) {
            jsonDelay.stop();
            markdownDelay.stop();
            if (findBar.isShowing()) {
                findBar.close();
            }
            statusBar.setIdle();
            updateWindowTitle();
            updateActions();
            refreshRecentUi();
            return;
        }
        Tab tab = tabPane.getSelectionModel().getSelectedItem();
        updateTabPresentation(tab, view);
        findBar.onActiveAreaChanged();
        syncMarkdownView(view);
        updateWindowTitle();
        updateStatus(view);
        updateJsonStatus(view);
        updateActions();
        focusActiveContent();
    }

    private void onEditorTextChanged(EditorView view, Tab tab) {
        view.refreshDirty();
        updateTabPresentation(tab, view);
        if (activeEditor() != view) {
            return;
        }
        updateWindowTitle();
        updateCaretStatus(view);
        Document document = view.document();
        statusBar.setLanguage(document.language(), view.isHighlightSuspended());
        if (document.language() == Language.JSON) {
            jsonDelay.playFromStart();
        } else {
            jsonDelay.stop();
            statusBar.setJsonStatus(null, false, null);
        }
        if (document.language() == Language.MARKDOWN) {
            markdownDelay.playFromStart();
        } else {
            markdownDelay.stop();
        }
        if (findBar.isShowing()) {
            findBar.onDocumentChanged();
        }
        updateActions();
    }

    private void updateCaretStatus(EditorView view) {
        CodeArea area = view.codeArea();
        IndexRange selection = area.getSelection();
        statusBar.setPosition(area.getCurrentParagraph() + 1, area.getCaretColumn() + 1, selection.getLength());
        statusBar.setCounts(area.getParagraphs().size(), area.getLength());
    }

    private void updateStatus(EditorView view) {
        if (view == null) {
            return;
        }
        Document document = view.document();
        statusBar.showDocument();
        statusBar.setPath(document.displayPath());
        updateCaretStatus(view);
        statusBar.setEncoding(document.encoding());
        statusBar.setLineEnding(document.lineEnding());
        statusBar.setLanguage(document.language(), view.isHighlightSuspended());
    }

    private void updateActions() {
        EditorView view = activeEditor();
        boolean hasEditor = view != null;
        boolean isJson = hasEditor && view.document().language() == Language.JSON;
        boolean isMarkdown = hasEditor && view.document().language() == Language.MARKDOWN;
        boolean previewOnly = isMarkdown && markdownViewMode == MarkdownViewMode.PREVIEW_ONLY;
        saveItem.setDisable(!hasEditor);
        saveAsItem.setDisable(!hasEditor);
        saveAllItem.setDisable(!hasEditor);
        reloadItem.setDisable(!hasEditor);
        closeTabItem.setDisable(!hasEditor);
        findItem.setDisable(!hasEditor || previewOnly);
        replaceItem.setDisable(!hasEditor || previewOnly);
        findNextItem.setDisable(!hasEditor || previewOnly);
        findPreviousItem.setDisable(!hasEditor || previewOnly);
        gotoLineItem.setDisable(!hasEditor || previewOnly);
        formatJsonItem.setDisable(!isJson);
        minifyJsonItem.setDisable(!isJson);
        validateJsonItem.setDisable(!isJson);
        tbSave.setDisable(!hasEditor);
        tbFind.setDisable(!hasEditor || previewOnly);
        tbReplace.setDisable(!hasEditor || previewOnly);
        tbJson.setDisable(!isJson);
        if (editMenu != null) {
            editMenu.setDisable(previewOnly);
        }
        if (markdownViewMenu != null) {
            markdownViewMenu.setDisable(!isMarkdown);
            markdownEditOnlyItem.setSelected(markdownViewMode == MarkdownViewMode.EDIT_ONLY);
            markdownSplitItem.setSelected(markdownViewMode == MarkdownViewMode.SPLIT);
            markdownPreviewOnlyItem.setSelected(markdownViewMode == MarkdownViewMode.PREVIEW_ONLY);
        }
        for (Map.Entry<MarkdownViewMode, Button> entry : markdownViewButtons.entrySet()) {
            setButtonActive(entry.getValue(), entry.getKey() == markdownViewMode);
        }
        boolean formatAvailable = isMarkdown && !previewOnly;
        for (Button button : markdownFormatButtons) {
            button.setDisable(!formatAvailable);
        }
        if (formatMenu != null) {
            formatMenu.setDisable(!formatAvailable);
        }
        if (boldFormatItem != null) {
            // Markdown 文档中 Ctrl+B 用于加粗，侧边栏切换临时让位给 Ctrl+Shift+B；普通文档保持原有快捷键。
            KeyCombination boldShortcut = isMarkdown ? shortcut(KeyCode.B) : null;
            if (!Objects.equals(boldFormatItem.getAccelerator(), boldShortcut)) {
                boldFormatItem.setAccelerator(boldShortcut);
            }
            KeyCombination sidebarShortcut = isMarkdown
                    ? shortcut(KeyCode.B, KeyCombination.SHIFT_DOWN)
                    : shortcut(KeyCode.B);
            if (!sidebarShortcut.equals(viewSidebarItem.getAccelerator())) {
                viewSidebarItem.setAccelerator(sidebarShortcut);
            }
            if (tbSidebar != null) {
                String sidebarTip = isMarkdown ? "显示/隐藏侧边栏 (Ctrl+Shift+B)" : "显示/隐藏侧边栏 (Ctrl+B)";
                if (tbSidebar.getTooltip() == null || !sidebarTip.equals(tbSidebar.getTooltip().getText())) {
                    tbSidebar.setTooltip(new Tooltip(sidebarTip));
                }
            }
        }
        if (markdownToolBar.isVisible() != isMarkdown) {
            markdownToolBar.setVisible(isMarkdown);
            markdownToolBar.setManaged(isMarkdown);
        }
    }

    private void setMarkdownViewMode(MarkdownViewMode mode) {
        if (mode == null) {
            return;
        }
        markdownViewMode = mode;
        for (Tab tab : tabPane.getTabs()) {
            if (tab.getContent() instanceof EditorContainer container) {
                container.updateMarkdownView(mode);
            }
        }
        EditorView view = activeEditor();
        boolean previewOnly = view != null
                && view.document().language() == Language.MARKDOWN
                && mode == MarkdownViewMode.PREVIEW_ONLY;
        if (previewOnly && findBar.isShowing()) {
            findBar.close();
        }
        updateActions();
        focusActiveContent();
    }

    private void cycleMarkdownViewMode() {
        EditorView view = activeEditor();
        if (view == null || view.document().language() != Language.MARKDOWN) {
            return;
        }
        setMarkdownViewMode(markdownViewMode.next());
    }

    private void syncMarkdownView(EditorView view) {
        EditorContainer container = containerOf(view);
        if (container != null) {
            container.updateMarkdownView(markdownViewMode);
        }
    }

    private void focusActiveContent() {
        EditorView view = activeEditor();
        if (view == null) {
            return;
        }
        EditorContainer container = containerOf(view);
        if (container != null) {
            container.focusContent();
        } else {
            view.codeArea().requestFocus();
        }
    }

    // =====================================================================
    // 新建 / 打开 / 保存 / 关闭
    // =====================================================================

    private void newDocument() {
        untitledCounter++;
        String name = "未命名-" + untitledCounter;
        Document document = Document.untitled(name);
        createEditorView(document, "");
    }

    private void openFileDialog() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("打开文件");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("支持的文本文件 (*.txt, *.json, *.log, *.md)", "*.txt", "*.json", "*.log", "*.md", "*.markdown"),
                new FileChooser.ExtensionFilter("所有文件 (*.*)", "*.*"));
        EditorView active = activeEditor();
        Path preferred = null;
        if (active != null && active.document().path() != null) {
            preferred = active.document().path().getParent();
        }
        File initial = initialDirectory(preferred);
        if (initial != null) {
            chooser.setInitialDirectory(initial);
        }
        List<File> files = chooser.showOpenMultipleDialog(stage);
        if (files != null) {
            for (File file : files) {
                openFile(file.toPath());
            }
        }
    }

    private void openFolderDialog() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("打开文件夹");
        File initial = initialDirectory(null);
        if (initial != null) {
            chooser.setInitialDirectory(initial);
        }
        File chosen = chooser.showDialog(stage);
        if (chosen != null) {
            openFolder(chosen.toPath());
        }
    }

    private File initialDirectory(Path preferred) {
        Path dir = null;
        if (preferred != null && Files.isDirectory(preferred)) {
            dir = preferred;
        } else {
            Path last = config.getLastFolder();
            if (last != null && Files.isDirectory(last)) {
                dir = last;
            }
        }
        if (dir == null) {
            try {
                Path home = Path.of(System.getProperty("user.home", ""));
                if (Files.isDirectory(home)) {
                    dir = home;
                }
            } catch (RuntimeException ignored) {
                // 无法获取用户目录时交给系统默认目录
            }
        }
        return dir != null ? dir.toFile() : null;
    }

    private void openFolder(Path folder) {
        if (folder == null || !Files.isDirectory(folder)) {
            return;
        }
        Path normalized = folder.toAbsolutePath().normalize();
        sidebar.setFolder(normalized);
        config.setLastFolder(normalized);
        if (!sidebarVisible) {
            applySidebarVisibility(true, true);
        }
    }

    /**
     * 在标签页中打开文件（已打开则切换到对应标签页）。
     */
    public void openFile(Path file) {
        if (file == null) {
            return;
        }
        Path normalized = file.toAbsolutePath().normalize();
        if (Files.isDirectory(normalized)) {
            openFolder(normalized);
            return;
        }
        for (Tab tab : tabPane.getTabs()) {
            EditorView view = viewOf(tab.getContent());
            if (view != null) {
                Path openPath = view.document().path();
                if (openPath != null && isSamePath(openPath, normalized)) {
                    tabPane.getSelectionModel().select(tab);
                    focusActiveContent();
                    return;
                }
            }
        }
        if (!Files.exists(normalized)) {
            config.removeRecentFile(normalized);
            refreshRecentUi();
            Dialogs.error(stage, theme, "打开失败", "文件不存在", "找不到文件：\n" + normalized);
            return;
        }
        if (!Files.isRegularFile(normalized)) {
            Dialogs.error(stage, theme, "打开失败", "无法打开该路径", "该路径不是普通文件：\n" + normalized);
            return;
        }
        TextFileIO.ReadResult result;
        try {
            result = TextFileIO.read(normalized);
        } catch (IOException e) {
            Dialogs.error(stage, theme, "打开失败", "无法读取文件",
                    "读取“" + normalized + "”时出错：\n" + messageOf(e));
            return;
        }
        if (result.binarySuspected()) {
            String name = normalized.getFileName() != null ? normalized.getFileName().toString() : normalized.toString();
            boolean proceed = Dialogs.confirm(stage, theme, "疑似二进制文件", "该文件可能是二进制文件",
                    "文件“" + name + "”中包含空字节，可能是二进制文件。仍然以文本方式打开吗？",
                    "仍然打开", "取消");
            if (!proceed) {
                return;
            }
        }
        Document document = Document.opened(normalized, Language.fromPath(normalized),
                result.encoding(), result.lineEnding(), result.content(), lastModified(normalized));
        createEditorView(document, result.content());
        config.addRecentFile(normalized);
        config.flush();
        refreshRecentUi();
    }

    private void saveActiveDocument() {
        EditorView view = activeEditor();
        if (view != null) {
            saveDocument(view);
        }
    }

    private void saveActiveDocumentAs() {
        EditorView view = activeEditor();
        if (view != null) {
            saveDocumentAs(view);
        }
    }

    private boolean saveDocument(EditorView view) {
        Document document = view.document();
        if (document.path() == null) {
            return saveDocumentAs(view);
        }
        Path target = document.path();
        String text = view.text();
        try {
            TextFileIO.write(target, text, document.encoding(), document.lineEnding());
        } catch (IOException e) {
            Dialogs.error(stage, theme, "保存失败", "无法保存文件",
                    "写入“" + target + "”时出错：\n" + messageOf(e));
            return false;
        }
        document.markSaved(target, text, document.language(), document.encoding(),
                document.lineEnding(), lastModified(target));
        view.refreshDirty();
        afterDocumentSaved(view);
        return true;
    }

    private boolean saveDocumentAs(EditorView view) {
        Document document = view.document();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("另存为");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("文本文件 (*.txt)", "*.txt"),
                new FileChooser.ExtensionFilter("JSON 文件 (*.json)", "*.json"),
                new FileChooser.ExtensionFilter("日志文件 (*.log)", "*.log"),
                new FileChooser.ExtensionFilter("Markdown 文件 (*.md, *.markdown)", "*.md", "*.markdown"),
                new FileChooser.ExtensionFilter("所有文件 (*.*)", "*.*"));
        chooser.setInitialFileName(document.displayTitle());
        Path currentDir = document.path() != null ? document.path().getParent() : null;
        File initial = initialDirectory(currentDir);
        if (initial != null) {
            chooser.setInitialDirectory(initial);
        }
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return false;
        }
        Path target = file.toPath().toAbsolutePath().normalize();
        String text = view.text();
        Language newLanguage = Language.fromPath(target);
        try {
            TextFileIO.write(target, text, document.encoding(), document.lineEnding());
        } catch (IOException e) {
            Dialogs.error(stage, theme, "保存失败", "无法保存文件",
                    "写入“" + target + "”时出错：\n" + messageOf(e));
            return false;
        }
        document.markSaved(target, text, newLanguage, document.encoding(),
                document.lineEnding(), lastModified(target));
        view.refreshDirty();
        view.refreshHighlightNow();
        afterDocumentSaved(view);
        return true;
    }

    private void afterDocumentSaved(EditorView view) {
        Document document = view.document();
        syncMarkdownView(view);
        Tab tab = tabOf(view);
        if (tab != null) {
            updateTabPresentation(tab, view);
        }
        config.addRecentFile(document.path());
        config.flush();
        refreshRecentUi();
        if (activeEditor() == view) {
            updateWindowTitle();
            updateStatus(view);
            updateJsonStatus(view);
            if (findBar.isShowing()) {
                findBar.onDocumentChanged();
            }
        }
        updateActions();
    }

    private boolean saveAll() {
        for (Tab tab : new ArrayList<>(tabPane.getTabs())) {
            EditorView view = viewOf(tab.getContent());
            if (view != null && view.isDirty()) {
                if (!saveDocument(view)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void reloadActiveDocument() {
        EditorView view = activeEditor();
        if (view == null) {
            return;
        }
        Document document = view.document();
        if (document.path() == null) {
            Dialogs.info(stage, theme, "重新加载", "尚未保存的文件无法重新加载", "请先保存该文件。");
            return;
        }
        Path path = document.path();
        if (!Files.isRegularFile(path)) {
            Dialogs.error(stage, theme, "重新加载失败", "文件不存在", "文件“" + path + "”已不存在或无法访问。");
            return;
        }
        if (view.isDirty()) {
            boolean discard = Dialogs.confirm(stage, theme, "重新加载", "放弃未保存的更改？",
                    "重新加载将丢弃对“" + document.displayTitle() + "”的未保存更改，是否继续？",
                    "重新加载", "取消");
            if (!discard) {
                return;
            }
        }
        TextFileIO.ReadResult result;
        try {
            result = TextFileIO.read(path);
        } catch (IOException e) {
            Dialogs.error(stage, theme, "重新加载失败", "无法读取文件",
                    "读取“" + path + "”时出错：\n" + messageOf(e));
            return;
        }
        if (result.binarySuspected()) {
            boolean proceed = Dialogs.confirm(stage, theme, "疑似二进制文件", "该文件可能是二进制文件",
                    "文件中包含空字节，可能是二进制文件。仍然重新加载吗？", "仍然加载", "取消");
            if (!proceed) {
                return;
            }
        }
        document.markSaved(path, result.content(), Language.fromPath(path), result.encoding(),
                result.lineEnding(), lastModified(path));
        view.setContent(result.content());
        afterExternalContentReplaced(view);
    }

    private void afterExternalContentReplaced(EditorView view) {
        syncMarkdownView(view);
        Tab tab = tabOf(view);
        if (tab != null) {
            updateTabPresentation(tab, view);
        }
        if (activeEditor() == view) {
            updateWindowTitle();
            updateStatus(view);
            updateJsonStatus(view);
            if (findBar.isShowing()) {
                findBar.onDocumentChanged();
            }
        }
        updateActions();
    }

    // =====================================================================
    // 编码 / 换行符
    // =====================================================================

    private void changeLineEnding(LineEnding lineEnding) {
        EditorView view = activeEditor();
        if (view == null) {
            return;
        }
        Document document = view.document();
        if (document.lineEnding() == lineEnding) {
            return;
        }
        document.setLineEnding(lineEnding);
        view.refreshDirty();
        afterMetadataChanged(view);
    }

    private void convertEncoding(EncodingType encoding) {
        EditorView view = activeEditor();
        if (view == null) {
            return;
        }
        Document document = view.document();
        if (document.encoding() == encoding) {
            return;
        }
        document.setEncoding(encoding);
        view.refreshDirty();
        afterMetadataChanged(view);
    }

    private void reopenWithEncoding(EncodingType encoding) {
        EditorView view = activeEditor();
        if (view == null) {
            return;
        }
        Document document = view.document();
        if (document.path() == null) {
            Dialogs.info(stage, theme, "以其他编码重新打开", "尚未保存的文件无法重新解码", "请先保存该文件。");
            return;
        }
        Path path = document.path();
        if (!Files.isRegularFile(path)) {
            Dialogs.error(stage, theme, "重新打开失败", "文件不存在", "文件“" + path + "”已不存在或无法访问。");
            return;
        }
        if (view.isDirty()) {
            boolean discard = Dialogs.confirm(stage, theme, "以其他编码重新打开", "放弃未保存的更改？",
                    "当前文件有未保存的更改，重新解码将丢失这些更改。是否继续？", "重新打开", "取消");
            if (!discard) {
                return;
            }
        }
        TextFileIO.ReadResult result;
        try {
            result = TextFileIO.read(path, encoding);
        } catch (IOException e) {
            Dialogs.error(stage, theme, "重新打开失败", "无法解码文件",
                    "使用 " + encoding.displayName() + " 解码“" + path + "”时出错：\n" + messageOf(e));
            return;
        }
        document.markSaved(path, result.content(), Language.fromPath(path), result.encoding(),
                result.lineEnding(), lastModified(path));
        view.setContent(result.content());
        afterExternalContentReplaced(view);
    }

    private void afterMetadataChanged(EditorView view) {
        Tab tab = tabOf(view);
        if (tab != null) {
            updateTabPresentation(tab, view);
        }
        if (activeEditor() == view) {
            updateWindowTitle();
            updateStatus(view);
        }
        updateActions();
    }

    // =====================================================================
    // 编辑操作（路由到当前获得焦点的输入框或活动编辑器）
    // =====================================================================

    private TextInputControl focusedTextInput() {
        if (scene == null) {
            return null;
        }
        Node focusOwner = scene.getFocusOwner();
        return focusOwner instanceof TextInputControl input ? input : null;
    }

    private void editUndo() {
        TextInputControl input = focusedTextInput();
        if (input != null) {
            input.undo();
            return;
        }
        EditorView view = activeEditor();
        if (view != null && view.codeArea().isUndoAvailable()) {
            view.codeArea().undo();
        }
    }

    private void editRedo() {
        TextInputControl input = focusedTextInput();
        if (input != null) {
            input.redo();
            return;
        }
        EditorView view = activeEditor();
        if (view != null && view.codeArea().isRedoAvailable()) {
            view.codeArea().redo();
        }
    }

    private void editCut() {
        TextInputControl input = focusedTextInput();
        if (input != null) {
            input.cut();
            return;
        }
        EditorView view = activeEditor();
        if (view != null) {
            view.codeArea().cut();
        }
    }

    private void editCopy() {
        TextInputControl input = focusedTextInput();
        if (input != null) {
            input.copy();
            return;
        }
        EditorView view = activeEditor();
        if (view != null) {
            view.codeArea().copy();
        }
    }

    private void editPaste() {
        TextInputControl input = focusedTextInput();
        if (input != null) {
            input.paste();
            return;
        }
        EditorView view = activeEditor();
        if (view != null) {
            view.codeArea().paste();
        }
    }

    private void editDelete() {
        TextInputControl input = focusedTextInput();
        if (input != null) {
            IndexRange selection = input.getSelection();
            if (selection.getLength() > 0) {
                input.deleteText(selection.getStart(), selection.getEnd());
            }
            return;
        }
        EditorView view = activeEditor();
        if (view != null) {
            CodeArea area = view.codeArea();
            IndexRange selection = area.getSelection();
            if (selection.getLength() > 0) {
                area.replaceText(selection.getStart(), selection.getEnd(), "");
            }
        }
    }

    private void editSelectAll() {
        TextInputControl input = focusedTextInput();
        if (input != null) {
            input.selectAll();
            return;
        }
        EditorView view = activeEditor();
        if (view != null) {
            CodeArea area = view.codeArea();
            area.selectRange(0, area.getLength());
        }
    }

    // =====================================================================
    // 查找 / 替换 / 转到行
    // =====================================================================

    private void showFind(boolean replace) {
        EditorView view = activeEditor();
        if (view == null) {
            return;
        }
        String selected = view.codeArea().getSelectedText();
        String initial = null;
        if (selected != null && !selected.isEmpty() && !selected.contains("\n") && selected.length() <= 200) {
            initial = selected;
        }
        if (replace) {
            findBar.showReplace(initial);
        } else {
            findBar.showFind(initial);
        }
    }

    private void findNext() {
        if (activeEditor() == null) {
            return;
        }
        if (!findBar.isShowing()) {
            showFind(false);
        } else {
            findBar.findNext();
        }
    }

    private void findPrevious() {
        if (activeEditor() == null) {
            return;
        }
        if (!findBar.isShowing()) {
            showFind(false);
        } else {
            findBar.findPrevious();
        }
    }

    private void gotoLine() {
        EditorView view = activeEditor();
        if (view == null) {
            return;
        }
        CodeArea area = view.codeArea();
        int totalLines = Math.max(1, area.getParagraphs().size());
        String initial = String.valueOf(area.getCurrentParagraph() + 1);
        Optional<String> input = Dialogs.prompt(stage, theme, "转到行",
                "输入行号（1 - " + totalLines + "）：", initial, "转到", "取消");
        if (input.isEmpty()) {
            return;
        }
        String value = input.get().trim();
        int line;
        try {
            line = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            Dialogs.error(stage, theme, "转到行", "行号无效", "请输入 1 到 " + totalLines + " 之间的整数。");
            return;
        }
        if (line < 1 || line > totalLines) {
            Dialogs.error(stage, theme, "转到行", "行号超出范围", "请输入 1 到 " + totalLines + " 之间的整数。");
            return;
        }
        area.moveTo(line - 1, 0);
        area.requestFollowCaret();
        area.requestFocus();
    }

    // =====================================================================
    // Markdown 格式插入
    // =====================================================================

    @FunctionalInterface
    private interface MarkdownFormatEdit {
        MarkdownEdits.Result apply(String text, int start, int end);
    }

    private void applyMarkdownFormat(MarkdownFormatEdit edit) {
        EditorView view = activeEditor();
        if (view == null || view.document().language() != Language.MARKDOWN
                || markdownViewMode == MarkdownViewMode.PREVIEW_ONLY) {
            return;
        }
        CodeArea area = view.codeArea();
        if (!area.isEditable()) {
            return;
        }
        String text = area.getText();
        IndexRange selection = area.getSelection();
        MarkdownEdits.Result result = edit.apply(text, selection.getStart(), selection.getEnd());
        view.applyMarkdownEdit(result);
    }

    // =====================================================================
    // JSON 工具与实时校验
    // =====================================================================

    private boolean isBlankJson(String text) {
        int start = 0;
        if (!text.isEmpty() && text.charAt(0) == '﻿') {
            start = 1;
        }
        for (int i = start; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private void updateJsonStatus(EditorView view) {
        Document document = view.document();
        if (document.language() != Language.JSON) {
            statusBar.setJsonStatus(null, false, null);
            return;
        }
        String text = view.text();
        if (isBlankJson(text)) {
            statusBar.setJsonStatus(null, false, null);
            return;
        }
        applyJsonStatus(JsonFormatter.validateQuietly(text));
    }

    private void applyJsonStatus(Optional<JsonError> error) {
        if (error.isEmpty()) {
            statusBar.setJsonStatus("JSON 有效", false, "JSON 语法正确");
        } else {
            JsonError e = error.get();
            statusBar.setJsonStatus("JSON 错误：第 " + e.line() + " 行，第 " + e.column() + " 列",
                    true, e.describe());
        }
    }

    private void formatJson() {
        EditorView view = activeEditor();
        if (view == null || view.document().language() != Language.JSON) {
            return;
        }
        CodeArea area = view.codeArea();
        String text = area.getText();
        String formatted;
        try {
            formatted = JsonFormatter.format(text, config.getJsonIndent());
        } catch (JsonParseException e) {
            JsonError error = e.error();
            Dialogs.error(stage, theme, "格式化失败", "JSON 语法错误", error.describe());
            jumpToOffset(area, error.offset());
            return;
        }
        if (formatted.equals(text)) {
            updateJsonStatus(view);
            return;
        }
        replaceDocumentText(area, text, formatted);
        updateJsonStatus(view);
    }

    private void minifyJson() {
        EditorView view = activeEditor();
        if (view == null || view.document().language() != Language.JSON) {
            return;
        }
        CodeArea area = view.codeArea();
        String text = area.getText();
        String minified;
        try {
            minified = JsonFormatter.minify(text);
        } catch (JsonParseException e) {
            JsonError error = e.error();
            Dialogs.error(stage, theme, "压缩失败", "JSON 语法错误", error.describe());
            jumpToOffset(area, error.offset());
            return;
        }
        if (minified.equals(text)) {
            updateJsonStatus(view);
            return;
        }
        replaceDocumentText(area, text, minified);
        updateJsonStatus(view);
    }

    private void validateJson() {
        EditorView view = activeEditor();
        if (view == null || view.document().language() != Language.JSON) {
            return;
        }
        CodeArea area = view.codeArea();
        String text = area.getText();
        Optional<JsonError> result = JsonFormatter.validateQuietly(text);
        applyJsonStatus(result);
        if (result.isEmpty()) {
            Dialogs.info(stage, theme, "校验 JSON", "JSON 语法正确",
                    "JSON 格式合法，共 " + area.getParagraphs().size() + " 行、" + text.length() + " 个字符。");
        } else {
            JsonError error = result.get();
            Dialogs.error(stage, theme, "校验 JSON", "JSON 语法错误", error.describe());
            jumpToOffset(area, error.offset());
        }
    }

    private void replaceDocumentText(CodeArea area, String oldText, String newText) {
        int caret = area.getCaretPosition();
        area.replaceText(0, oldText.length(), newText);
        area.moveTo(Math.min(caret, newText.length()));
        area.requestFollowCaret();
    }

    private void jumpToOffset(CodeArea area, int offset) {
        int clamped = Math.max(0, Math.min(offset, area.getLength()));
        area.moveTo(clamped);
        area.requestFollowCaret();
        area.requestFocus();
    }

    private void installEditorContextMenu(EditorView view) {
        CodeArea area = view.codeArea();
        MenuItem undo = item("撤销", null, () -> {
            if (area.isUndoAvailable()) {
                area.undo();
            }
        });
        MenuItem redo = item("重做", null, () -> {
            if (area.isRedoAvailable()) {
                area.redo();
            }
        });
        MenuItem cut = item("剪切", null, area::cut);
        MenuItem copy = item("复制", null, area::copy);
        MenuItem paste = item("粘贴", null, area::paste);
        MenuItem delete = item("删除", null, () -> {
            IndexRange selection = area.getSelection();
            if (selection.getLength() > 0) {
                area.replaceText(selection.getStart(), selection.getEnd(), "");
            }
        });
        MenuItem selectAll = item("全选", null, () -> area.selectRange(0, area.getLength()));
        MenuItem find = item("查找…", null, () -> showFind(false));
        MenuItem replace = item("替换…", null, () -> showFind(true));
        MenuItem gotoLine = item("转到行…", null, this::gotoLine);
        MenuItem format = item("格式化 JSON", null, this::formatJson);
        MenuItem minify = item("压缩 JSON", null, this::minifyJson);
        MenuItem validate = item("校验 JSON", null, this::validateJson);

        ContextMenu menu = new ContextMenu(undo, redo, new SeparatorMenuItem(),
                cut, copy, paste, delete, new SeparatorMenuItem(), selectAll, new SeparatorMenuItem(),
                find, replace, gotoLine, new SeparatorMenuItem(), format, minify, validate);
        menu.setOnShowing(event -> {
            boolean isJson = view.document().language() == Language.JSON;
            format.setDisable(!isJson);
            minify.setDisable(!isJson);
            validate.setDisable(!isJson);
            undo.setDisable(!area.isUndoAvailable());
            redo.setDisable(!area.isRedoAvailable());
        });
        area.setContextMenu(menu);
    }

    // =====================================================================
    // 主题与视图设置
    // =====================================================================

    private void toggleTheme() {
        ThemePreference next = theme == Theme.DARK ? ThemePreference.LIGHT : ThemePreference.DARK;
        selectThemePreference(next, true);
    }

    private void selectThemePreference(ThemePreference preference, boolean persist) {
        if (preference == null) {
            return;
        }
        themePreference = preference;
        if (persist) {
            config.setTheme(preference.id());
        }
        applyTheme(preference.resolve());
    }

    private void applyTheme(Theme newTheme) {
        theme = newTheme == null ? Theme.LIGHT : newTheme;
        if (scene != null) {
            Theme.apply(scene, theme);
        }
        forEachView(view -> view.setTheme(theme));
        if (bookshelf != null) bookshelf.setTheme(theme);
        applyWindowAppearance();
        updateThemeUi();
    }

    private void applyWindowAppearance() {
        if (stage.isShowing()) {
            WindowAppearance.apply(stage, theme);
        }
    }

    private void pollSystemTheme() {
        if (themePreference != ThemePreference.SYSTEM) {
            return;
        }
        Theme current;
        try {
            current = SystemTheme.current();
        } catch (Throwable error) {
            return;
        }
        if (current == theme) {
            return;
        }
        Platform.runLater(() -> {
            if (themePreference == ThemePreference.SYSTEM && current != theme) {
                applyTheme(current);
            }
        });
    }

    private void updateThemeUi() {
        boolean dark = theme == Theme.DARK;
        if (lightThemeItem != null) {
            lightThemeItem.setSelected(themePreference == ThemePreference.LIGHT);
        }
        if (darkThemeItem != null) {
            darkThemeItem.setSelected(themePreference == ThemePreference.DARK);
        }
        if (systemThemeItem != null) {
            systemThemeItem.setSelected(themePreference == ThemePreference.SYSTEM);
        }
        if (tbTheme != null) {
            tbTheme.setGraphic(Icons.icon(dark ? "sun" : "moon", 17));
            String target = dark ? "浅色" : "深色";
            String tip = themePreference == ThemePreference.SYSTEM
                    ? "当前跟随系统（" + (dark ? "深色" : "浅色") + "），点击切换到" + target + "主题"
                    : "切换到" + target + "主题";
            tbTheme.setTooltip(new Tooltip(tip));
        }
    }

    private void applySidebarVisibility(boolean show, boolean persist) {
        if (show) {
            if (!centerSplit.getItems().contains(sidebar)) {
                centerSplit.getItems().add(0, sidebar);
                centerSplit.setDividerPositions(sidebarDivider);
                Platform.runLater(() -> {
                    if (centerSplit.getItems().contains(sidebar)) {
                        centerSplit.setDividerPositions(sidebarDivider);
                    }
                });
            }
        } else {
            if (centerSplit.getItems().contains(sidebar)) {
                double[] positions = centerSplit.getDividerPositions();
                if (positions.length > 0 && positions[0] > 0.05 && positions[0] < 0.8) {
                    sidebarDivider = positions[0];
                    config.setSidebarDivider(sidebarDivider);
                }
                centerSplit.getItems().remove(sidebar);
            }
        }
        sidebarVisible = show;
        if (persist) {
            config.setSidebarVisible(show);
        }
        if (viewSidebarItem != null) {
            viewSidebarItem.setSelected(show);
        }
        if (tbSidebar != null) {
            setButtonActive(tbSidebar, show);
        }
    }

    private static void setButtonActive(Button button, boolean active) {
        if (active) {
            if (!button.getStyleClass().contains("active")) {
                button.getStyleClass().add("active");
            }
        } else {
            button.getStyleClass().remove("active");
        }
    }

    private void changeFontSize(int delta) {
        int current = config.getEditorFontSize();
        int updated = Math.max(MIN_FONT_SIZE, Math.min(MAX_FONT_SIZE, current + delta));
        if (updated == current) {
            return;
        }
        config.setEditorFontSize(updated);
        forEachView(view -> view.applyFont(config));
    }

    private void resetFontSize() {
        if (config.getEditorFontSize() == DEFAULT_FONT_SIZE) {
            return;
        }
        config.setEditorFontSize(DEFAULT_FONT_SIZE);
        forEachView(view -> view.applyFont(config));
    }

    private void refreshRecentUi() {
        welcomePane.setRecentFiles(config.getRecentFiles());
        if (recentMenu != null) {
            rebuildRecentMenu();
        }
    }

    private void rebuildRecentMenu() {
        recentMenu.getItems().clear();
        List<Path> existing = new ArrayList<>();
        for (Path path : config.getRecentFiles()) {
            if (path != null && Files.isRegularFile(path)) {
                existing.add(path);
            }
        }
        if (existing.isEmpty()) {
            MenuItem empty = new MenuItem("暂无最近文件");
            empty.setDisable(true);
            recentMenu.getItems().add(empty);
            return;
        }
        int shown = 0;
        for (Path path : existing) {
            if (shown >= MAX_SESSION_RECENT) {
                break;
            }
            String name = path.getFileName() != null ? path.getFileName().toString() : path.toString();
            Path parent = path.getParent();
            String label = parent != null ? name + "    " + parent : name;
            recentMenu.getItems().add(item(label, null, () -> openFile(path)));
            shown++;
        }
        recentMenu.getItems().add(new SeparatorMenuItem());
        recentMenu.getItems().add(item("清除最近记录", null, () -> {
            config.clearRecentFiles();
            config.flush();
            refreshRecentUi();
        }));
    }

    // =====================================================================
    // 侧边栏文件操作
    // =====================================================================

    private void createNewFileInFolder(Path directory) {
        if (directory == null || !Files.isDirectory(directory)) {
            return;
        }
        Optional<String> input = Dialogs.prompt(stage, theme, "新建文件",
                "在“" + directory + "”中新建文件：", "", "创建", "取消");
        if (input.isEmpty()) {
            return;
        }
        String name = input.get().trim();
        String validationError = validateFileName(name);
        if (validationError != null) {
            Dialogs.error(stage, theme, "无法新建文件", "文件名无效", validationError);
            return;
        }
        Path file = directory.resolve(name).normalize();
        Path parent = file.getParent();
        if (parent == null || !parent.equals(directory.toAbsolutePath().normalize()) && !parent.equals(directory)) {
            Dialogs.error(stage, theme, "无法新建文件", "文件名无效", "文件名不能包含路径分隔符。");
            return;
        }
        if (Files.exists(file)) {
            boolean openExisting = Dialogs.confirm(stage, theme, "新建文件", "文件已存在",
                    "“" + name + "”已存在，是否直接打开？", "打开", "取消");
            if (openExisting) {
                openFile(file);
            }
            return;
        }
        try {
            Files.createFile(file);
        } catch (IOException e) {
            Dialogs.error(stage, theme, "无法新建文件", "创建文件失败", "创建“" + file + "”时出错：\n" + messageOf(e));
            return;
        }
        sidebar.refresh();
        openFile(file);
    }

    private static String validateFileName(String name) {
        if (name == null || name.isEmpty()) {
            return "请输入文件名。";
        }
        if (name.equals(".") || name.equals("..")) {
            return "文件名无效。";
        }
        if (name.length() > 255) {
            return "文件名过长（最多 255 个字符）。";
        }
        String forbidden = "/\\:*?\"<>|";
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (forbidden.indexOf(c) >= 0 || c < 0x20) {
                return "文件名不能包含下列字符：\\ / : * ? \" < > |";
            }
        }
        if (name.endsWith(".") || name.endsWith(" ")) {
            return "文件名不能以空格或句点结尾。";
        }
        String base = name;
        int dot = name.indexOf('.');
        if (dot >= 0) {
            base = name.substring(0, dot);
        }
        String upper = base.toUpperCase(Locale.ROOT);
        if (upper.equals("CON") || upper.equals("PRN") || upper.equals("AUX") || upper.equals("NUL")) {
            return "该名称是系统保留名称，请换一个名称。";
        }
        if ((upper.startsWith("COM") || upper.startsWith("LPT")) && upper.length() == 4
                && upper.charAt(3) >= '1' && upper.charAt(3) <= '9') {
            return "该名称是系统保留名称，请换一个名称。";
        }
        return null;
    }

    private void revealInExplorer(Path target) {
        if (target == null) {
            return;
        }
        try {
            Path normalized = target.toAbsolutePath().normalize();
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) {
                if (Files.isDirectory(normalized)) {
                    new ProcessBuilder("explorer.exe", normalized.toString()).start();
                } else {
                    new ProcessBuilder("explorer.exe", "/select," + normalized).start();
                }
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", "-R", normalized.toString()).start();
            } else {
                Path dir = Files.isDirectory(normalized) ? normalized : normalized.getParent();
                if (dir != null) {
                    new ProcessBuilder("xdg-open", dir.toString()).start();
                }
            }
        } catch (IOException e) {
            Dialogs.error(stage, theme, "无法打开资源管理器", "操作失败", messageOf(e));
        }
    }

    // =====================================================================
    // 帮助
    // =====================================================================

    private void showShortcuts() {
        String text = """
                文件
                  Ctrl+N  新建文件
                  Ctrl+O  打开文件
                  Ctrl+Shift+O  打开文件夹
                  Ctrl+S  保存
                  Ctrl+Shift+S  另存为
                  F5  重新加载
                  Ctrl+W  关闭标签页
                  Ctrl+Q  退出

                编辑与搜索
                  Ctrl+Z / Ctrl+Y  撤销 / 重做
                  Ctrl+F / Ctrl+H  查找 / 替换
                  F3 / Shift+F3  查找下一个 / 上一个
                  Ctrl+G  转到行
                  Tab / Shift+Tab  增加 / 减少缩进

                格式（Markdown 文档）
                  Ctrl+B  加粗
                  Ctrl+I  斜体
                  Ctrl+K  链接
                  格式菜单与格式工具栏提供标题、引用、列表、代码块、表格等

                视图
                  Ctrl+B  显示或隐藏侧边栏（Markdown 文档中为 Ctrl+Shift+B）
                  Ctrl+Shift+P  Markdown 视图模式循环切换（仅编辑 / 编辑与预览 / 仅预览）
                  编辑 / 分栏 / 预览  格式工具栏开头的视图模式按钮
                  Ctrl+= / Ctrl+-  放大 / 缩小字体
                  Ctrl+0  重置字体大小

                工具
                  Ctrl+Shift+F  格式化 JSON
                  Ctrl+Shift+M  压缩 JSON
                  Ctrl+Shift+V  校验 JSON""";
        Dialogs.info(stage, theme, "快捷键一览", null, text);
    }

    private void showAbout() {
        String message = """
                一款本地文本中心，支持 TXT、JSON、LOG、Markdown 文件的阅读、编辑与语法高亮。

                功能：多标签页、文件夹侧边栏、查找替换（支持正则）、
                自动识别编码与换行符、JSON 格式化 / 压缩 / 实时校验、
                Markdown 格式插入与阅读预览（仅编辑 / 编辑与预览 / 仅预览）、
                Windows 文件关联、浅色与深色主题。""";
        Dialogs.info(stage, theme, "关于 " + APP_NAME, "版本 v" + APP_VERSION, message, AppIcon.imageView(56));
    }

    // =====================================================================
    // 通用工具
    // =====================================================================

    private static String messageOf(Throwable throwable) {
        String message = throwable.getMessage();
        if (message == null || message.isBlank()) {
            return throwable.getClass().getSimpleName();
        }
        return message;
    }

    private static long lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    private static boolean isSamePath(Path a, Path b) {
        Path na = a.toAbsolutePath().normalize();
        Path nb = b.toAbsolutePath().normalize();
        if (na.equals(nb)) {
            return true;
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        return windows && na.toString().equalsIgnoreCase(nb.toString());
    }
}
