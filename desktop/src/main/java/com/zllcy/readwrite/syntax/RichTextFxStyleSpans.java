package com.zllcy.readwrite.syntax;

import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

import java.util.Collection;
import java.util.List;

/**
 * 将核心层与界面无关的高亮区间转换为 RichTextFX 的 {@link StyleSpans}，供桌面端 CodeArea 使用。
 */
public final class RichTextFxStyleSpans {

    private RichTextFxStyleSpans() {
    }

    public static StyleSpans<Collection<String>> from(List<HighlightSpan> spans) {
        if (spans == null || spans.isEmpty()) {
            return StyleSpans.<Collection<String>>singleton(List.of(), 0);
        }
        StyleSpansBuilder<Collection<String>> builder = new StyleSpansBuilder<>();
        for (HighlightSpan span : spans) {
            if (span.length() > 0) {
                builder.add(span.styleClasses(), span.length());
            }
        }
        return builder.create();
    }
}
