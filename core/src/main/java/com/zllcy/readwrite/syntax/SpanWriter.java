package com.zllcy.readwrite.syntax;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 顺序写入、自动补齐未着色区间的 HighlightSpan 构建器，保证最终覆盖 [0, totalLength) 且长度与文本长度严格一致。
 */
final class SpanWriter {
    private static final List<String> NO_STYLE = List.of();

    private final List<HighlightSpan> spans = new ArrayList<>();
    private int pos;

    void plainUntil(int end) {
        if (end > pos) {
            spans.add(new HighlightSpan(pos, end, NO_STYLE));
            pos = end;
        }
    }

    /**
     * 为 [start, end) 区间设置样式类；区间不得与之前写入的样式重叠。
     */
    void style(int start, int end, String... styleClasses) {
        if (start > pos) {
            plainUntil(start);
        }
        if (start < pos) {
            throw new IllegalStateException("样式区间重叠：start=" + start + ", pos=" + pos);
        }
        if (end > start) {
            List<String> classes = styleClasses.length == 0 ? NO_STYLE : Arrays.asList(styleClasses);
            spans.add(new HighlightSpan(start, end, classes));
            pos = end;
        }
    }

    List<HighlightSpan> finish(int totalLength) {
        plainUntil(totalLength);
        if (pos != totalLength) {
            throw new IllegalStateException("样式总长度不匹配：pos=" + pos + ", length=" + totalLength);
        }
        // 空文本返回空列表，调用方以总长度 0 处理即可。
        return List.copyOf(spans);
    }
}
