package com.zllcy.readwrite.syntax;

import com.zllcy.readwrite.model.Language;

import java.util.List;
import java.util.Objects;

/**
 * 语法高亮入口：按语言分派到具体高亮器，输出与界面无关的 {@link HighlightSpan} 列表。
 * 新增语言时在这里扩展即可；桌面端与 Android 端分别负责把样式类渲染到各自的编辑器控件。
 */
public final class SyntaxHighlighter {
    /** 超过该字符数的文档暂停语法高亮，避免超大日志/JSON 拖慢输入。 */
    public static final int MAX_HIGHLIGHT_LENGTH = 500_000;

    private SyntaxHighlighter() {
    }

    public static boolean isHighlightEnabled(String text, Language language) {
        return language != null && language != Language.PLAIN
                && text != null && text.length() <= MAX_HIGHLIGHT_LENGTH;
    }

    /**
     * 计算覆盖整个文本的高亮区间，按顺序连续覆盖 [0, text.length())；空文本返回空列表。
     */
    public static List<HighlightSpan> compute(String text, Language language) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(language, "language");
        if (!isHighlightEnabled(text, language)) {
            return plain(text);
        }
        return switch (language) {
            case JSON -> JsonHighlighter.compute(text);
            case LOG -> LogHighlighter.compute(text);
            case MARKDOWN -> MarkdownHighlighter.compute(text);
            case PLAIN -> plain(text);
        };
    }

    private static List<HighlightSpan> plain(String text) {
        SpanWriter writer = new SpanWriter();
        writer.plainUntil(text.length());
        return writer.finish(text.length());
    }
}
