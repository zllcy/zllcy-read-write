package com.zllcy.readwrite.markdown;

import java.util.List;
import java.util.Objects;

/**
 * Markdown 行内元素，供桌面端预览渲染与后续 Android 端复用。
 */
public sealed interface MarkdownInline
        permits MarkdownInline.Text, MarkdownInline.Code, MarkdownInline.Emphasis,
        MarkdownInline.Strikethrough, MarkdownInline.Link, MarkdownInline.LineBreak {

    record Text(String text) implements MarkdownInline {
        public Text {
            text = text == null ? "" : text;
        }
    }

    record Code(String text) implements MarkdownInline {
        public Code {
            text = text == null ? "" : text;
        }
    }

    record Emphasis(boolean strong, boolean italic, List<MarkdownInline> children) implements MarkdownInline {
        public Emphasis {
            children = children == null ? List.of() : List.copyOf(children);
        }
    }

    record Strikethrough(List<MarkdownInline> children) implements MarkdownInline {
        public Strikethrough {
            children = children == null ? List.of() : List.copyOf(children);
        }
    }

    record Link(List<MarkdownInline> children, String url, boolean image) implements MarkdownInline {
        public Link {
            children = children == null ? List.of() : List.copyOf(children);
            url = url == null ? "" : url;
        }
    }

    record LineBreak() implements MarkdownInline {
    }
}
