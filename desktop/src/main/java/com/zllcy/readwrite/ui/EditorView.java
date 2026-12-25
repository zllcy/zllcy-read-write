package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.io.AppConfig;
import com.zllcy.readwrite.markdown.MarkdownEdits;
import com.zllcy.readwrite.model.Document;
import com.zllcy.readwrite.model.Language;
import com.zllcy.readwrite.syntax.HighlightSpan;
import com.zllcy.readwrite.syntax.RichTextFxStyleSpans;
import com.zllcy.readwrite.syntax.SyntaxHighlighter;
import com.zllcy.readwrite.text.TextEdits;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane.ScrollBarPolicy;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.util.Duration;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;

import java.util.List;
import java.util.Locale;

/**
 * 单个标签页的编辑区域：RichTextFX CodeArea + 行号 + 语法高亮 + 外观设置。
 * 文档内存文本统一使用 LF 换行。
 */
public final class EditorView extends StackPane {
    public static final String INDENT_UNIT = "    ";
    private static final Duration HIGHLIGHT_DELAY = Duration.millis(110);

    private static final List<String> PREFERRED_MONO_FONTS = List.of(
            "Cascadia Mono", "Cascadia Code", "JetBrains Mono", "Consolas", "SF Mono",
            "Menlo", "DejaVu Sans Mono", "Liberation Mono", "Courier New");

    private final Document document;
    private final CodeArea area;
    private final VirtualizedScrollPane<CodeArea> scrollPane;
    private final PauseTransition highlightDelay = new PauseTransition(HIGHLIGHT_DELAY);
    private final ObjectProperty<Font> editorFont = new SimpleObjectProperty<>();

    private boolean loading;
    private boolean stylesApplied;
    private boolean lineNumbersShown;
    private boolean dirty;

    public EditorView(Document document, String initialText, AppConfig config, Theme theme) {
        this.document = document;
        this.area = new FileCodeArea();
        this.scrollPane = new VirtualizedScrollPane<>(area);
        scrollPane.setVbarPolicy(ScrollBarPolicy.AS_NEEDED);

        getStyleClass().add("editor-view");
        scrollPane.getStyleClass().add("editor-scroll");
        getChildren().add(scrollPane);

        area.setWrapText(config.isWordWrap());
        lineNumbersShown = config.isLineNumbers();
        if (lineNumbersShown) {
            area.setParagraphGraphicFactory(this::createLineNumber);
        }
        // 必须先设置高亮颜色再开启行高亮：RichTextFX 在开启瞬间用当前填充色创建高亮路径，
        // 若此时尚未设置（null），会永久保留一条默认黄色路径。
        area.setLineHighlighterFill(theme.lineHighlightColor());
        area.setLineHighlighterOn(true);

        applyFont(config);

        highlightDelay.setOnFinished(e -> refreshHighlightNow());
        area.textProperty().addListener((obs, oldText, newText) -> {
            if (!loading && document.language() != Language.PLAIN) {
                highlightDelay.playFromStart();
            }
        });
        installTabIndentHandler();

        setContent(initialText == null ? "" : initialText);
    }

    public Document document() {
        return document;
    }

    public CodeArea codeArea() {
        return area;
    }

    public String text() {
        return area.getText();
    }

    public boolean isDirty() {
        return dirty;
    }

    /**
     * 重新计算未保存状态（文本、编码或换行符相对保存基线是否发生变化）。
     */
    public boolean refreshDirty() {
        dirty = document.isDirty(area.getText());
        return dirty;
    }

    /**
     * 用新文本替换整个文档并清空撤销历史（用于打开、重新加载、强制重新解码）。
     */
    public void setContent(String text) {
        String normalized = text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n');
        loading = true;
        try {
            area.replaceText(normalized);
            area.getUndoManager().forgetHistory();
            area.getUndoManager().mark();
            area.moveTo(0);
            area.requestFollowCaret();
        } finally {
            loading = false;
        }
        dirty = false;
        refreshHighlightNow();
    }

    /**
     * 应用一次 Markdown 格式化编辑：只替换受影响的区间以保留撤销历史，并恢复新的选区与焦点。
     */
    public void applyMarkdownEdit(MarkdownEdits.Result result) {
        area.replaceText(result.replaceStart(), result.replaceEnd(), result.replacement());
        area.selectRange(result.selectionStart(), result.selectionEnd());
        area.requestFollowCaret();
        area.requestFocus();
    }

    /**
     * 立即按当前语言重新计算语法高亮（也会处理“切换为纯文本”或大文件时清除样式）。
     */
    public void refreshHighlightNow() {
        highlightDelay.stop();
        String text = area.getText();
        int length = text.length();
        if (!SyntaxHighlighter.isHighlightEnabled(text, document.language())) {
            if (stylesApplied) {
                if (length > 0) {
                    area.clearStyle(0, length);
                }
                stylesApplied = false;
            }
            return;
        }
        List<HighlightSpan> highlights = SyntaxHighlighter.compute(text, document.language());
        int highlightLength = highlights.isEmpty() ? 0 : highlights.get(highlights.size() - 1).end();
        if (highlightLength != area.getLength()) {
            return;
        }
        if (highlightLength == 0) {
            stylesApplied = false;
            return;
        }
        area.setStyleSpans(0, RichTextFxStyleSpans.from(highlights));
        stylesApplied = true;
    }

    /** 当前是否因为文件过大而暂停了语法高亮。 */
    public boolean isHighlightSuspended() {
        return document.language() != Language.PLAIN
                && area.getLength() > SyntaxHighlighter.MAX_HIGHLIGHT_LENGTH;
    }

    // ---------- 外观 ----------

    public void applyAppearance(AppConfig config, Theme theme) {
        setWordWrap(config.isWordWrap());
        setLineNumbers(config.isLineNumbers());
        applyFont(config);
        setTheme(theme);
    }

    public void setWordWrap(boolean wrap) {
        if (area.isWrapText() != wrap) {
            area.setWrapText(wrap);
        }
    }

    public void setLineNumbers(boolean show) {
        if (lineNumbersShown == show) {
            return;
        }
        lineNumbersShown = show;
        area.setParagraphGraphicFactory(show ? this::createLineNumber : null);
    }

    public void setTheme(Theme theme) {
        area.setLineHighlighterFill(theme.lineHighlightColor());
    }

    public void applyFont(AppConfig config) {
        String family = resolveEditorFontFamily(config.getEditorFontFamily());
        int size = config.getEditorFontSize();
        Font font = Font.font(family, size);
        if (font == null) {
            font = Font.font("Monospaced", size);
        }
        editorFont.set(font);
        String escapedFamily = family.replace("\\", "\\\\").replace("'", "\\'");
        area.setStyle("-fx-font-family: '" + escapedFamily + "'; -fx-font-size: " + size + "px;");
    }

    /**
     * 解析实际可用的等宽字体：优先用户选择，其次内置候选列表，最后退回系统 Monospaced。
     */
    public static String resolveEditorFontFamily(String preferred) {
        List<String> installed = Font.getFamilies();
        if (preferred != null && !preferred.isBlank()) {
            String match = findFamily(installed, preferred);
            if (match != null) {
                return match;
            }
        }
        for (String candidate : PREFERRED_MONO_FONTS) {
            String match = findFamily(installed, candidate);
            if (match != null) {
                return match;
            }
        }
        String mono = findFamily(installed, "Monospaced");
        return mono != null ? mono : "Monospaced";
    }

    private static String findFamily(List<String> installed, String wanted) {
        String lower = wanted.toLowerCase(Locale.ROOT);
        for (String family : installed) {
            if (family.toLowerCase(Locale.ROOT).equals(lower)) {
                return family;
            }
        }
        return null;
    }

    private Node createLineNumber(int paragraphIndex) {
        Label label = new Label();
        label.getStyleClass().add("lineno");
        label.setAlignment(Pos.TOP_RIGHT);
        label.setMinWidth(Region.USE_PREF_SIZE);
        label.fontProperty().bind(editorFont);
        // 行号右侧补空格对齐到当前总行数的位数，保证所有行号等宽、正文左边缘对齐
        label.textProperty().bind(Bindings.createStringBinding(() -> {
            int total = Math.max(1, area.getParagraphs().size());
            int width = Integer.toString(total).length();
            return String.format("%" + width + "d", paragraphIndex + 1);
        }, area.lengthProperty()));
        return label;
    }

    // 文件只保存纯文本，菜单和快捷键共用同一套剪贴板操作。
    static final class FileCodeArea extends CodeArea {
        private static final KeyCombination COPY = new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN);
        private static final KeyCombination PASTE = new KeyCodeCombination(KeyCode.V, KeyCombination.SHORTCUT_DOWN);

        FileCodeArea() {
            addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                if (COPY.match(event)) {
                    event.consume();
                    copy();
                } else if (PASTE.match(event)) {
                    event.consume();
                    paste();
                }
            });
        }

        @Override
        public void copy() {
            String text = getSelectedText();
            if (text.isEmpty()) {
                return;
            }
            ClipboardContent content = new ClipboardContent();
            content.putString(text);
            Clipboard.getSystemClipboard().setContent(content);
        }

        @Override
        public void paste() {
            if (!isEditable()) {
                return;
            }
            String text = Clipboard.getSystemClipboard().getString();
            if (text != null && !text.isEmpty()) {
                replaceSelection(text.replace("\r\n", "\n").replace('\r', '\n'));
                requestFollowCaret();
            }
        }
    }

    private void installTabIndentHandler() {
        area.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() != KeyCode.TAB || event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
                return;
            }
            if (!area.isEditable()) {
                return;
            }
            IndexRange selection = area.getSelection();
            String oldText = area.getText();
            TextEdits.Result result = event.isShiftDown()
                    ? TextEdits.outdent(oldText, selection.getStart(), selection.getEnd(), INDENT_UNIT)
                    : TextEdits.indent(oldText, selection.getStart(), selection.getEnd(), INDENT_UNIT);
            if (!result.text().equals(oldText)) {
                area.replaceText(result.text());
            }
            area.selectRange(result.selectionStart(), result.selectionEnd());
            area.requestFollowCaret();
            event.consume();
        });
    }

    /**
     * 标签页关闭时释放延时任务。
     */
    public void dispose() {
        highlightDelay.stop();
    }
}
