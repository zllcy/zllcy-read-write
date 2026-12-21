package com.zllcy.readwrite.markdown;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Markdown 块级元素。
 */
public sealed interface MarkdownBlock
        permits MarkdownBlock.Heading, MarkdownBlock.Paragraph, MarkdownBlock.CodeBlock,
        MarkdownBlock.BlockQuote, MarkdownBlock.ListBlock, MarkdownBlock.ListItem,
        MarkdownBlock.ThematicBreak, MarkdownBlock.Table {

    record Heading(int level, List<MarkdownInline> inlines) implements MarkdownBlock {
        public Heading {
            if (level < 1 || level > 6) {
                throw new IllegalArgumentException("标题级别必须在 1~6 之间：" + level);
            }
            inlines = inlines == null ? List.of() : List.copyOf(inlines);
        }
    }

    record Paragraph(List<MarkdownInline> inlines) implements MarkdownBlock {
        public Paragraph {
            inlines = inlines == null ? List.of() : List.copyOf(inlines);
        }
    }

    record CodeBlock(String language, String code) implements MarkdownBlock {
        public CodeBlock {
            language = language == null ? "" : language;
            code = code == null ? "" : code;
        }
    }

    record BlockQuote(List<MarkdownBlock> blocks) implements MarkdownBlock {
        public BlockQuote {
            blocks = blocks == null ? List.of() : List.copyOf(blocks);
        }
    }

    record ListBlock(boolean ordered, int startNumber, List<ListItem> items) implements MarkdownBlock {
        public ListBlock {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    record ListItem(boolean task, boolean checked, List<MarkdownBlock> blocks) implements MarkdownBlock {
        public ListItem {
            blocks = blocks == null ? List.of() : List.copyOf(blocks);
        }
    }

    record ThematicBreak() implements MarkdownBlock {
    }

    record Table(List<List<MarkdownInline>> header, List<List<List<MarkdownInline>>> rows)
            implements MarkdownBlock {
        public Table {
            header = copyRow(header);
            List<List<List<MarkdownInline>>> copiedRows = new ArrayList<>();
            if (rows != null) {
                for (List<List<MarkdownInline>> row : rows) {
                    copiedRows.add(copyRow(row));
                }
            }
            rows = Collections.unmodifiableList(copiedRows);
        }

        private static List<List<MarkdownInline>> copyRow(List<List<MarkdownInline>> source) {
            if (source == null) {
                return List.of();
            }
            List<List<MarkdownInline>> copy = new ArrayList<>(source.size());
            for (List<MarkdownInline> cell : source) {
                copy.add(cell == null ? List.of() : List.copyOf(cell));
            }
            return Collections.unmodifiableList(copy);
        }
    }
}
