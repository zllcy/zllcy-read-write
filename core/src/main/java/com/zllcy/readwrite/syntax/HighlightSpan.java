package com.zllcy.readwrite.syntax;

import java.util.List;

/**
 * 与界面无关的语法高亮区间：[start, end) 内的文本使用 styleClasses 中的样式类
 * （例如 "json-key"、"log-error"），长度为 0 或样式为空表示普通文本。
 * 桌面端将其转换为 RichTextFX 的 StyleSpans，Android 端可映射为 Spannable。
 */
public record HighlightSpan(int start, int end, List<String> styleClasses) {

    public HighlightSpan {
        if (start < 0 || end < start) {
            throw new IllegalArgumentException("无效的高亮区间：start=" + start + ", end=" + end);
        }
        styleClasses = styleClasses == null ? List.of() : List.copyOf(styleClasses);
    }

    public int length() {
        return end - start;
    }

    public boolean styled() {
        return !styleClasses.isEmpty();
    }
}
