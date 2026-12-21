package com.zllcy.readwrite.syntax;

import com.zllcy.readwrite.model.Language;
import org.junit.jupiter.api.Test;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownHighlighterTest {

    @Test
    void recognizesMarkdownFileExtensions() {
        assertEquals(Language.MARKDOWN, Language.fromFileName("README.md"));
        assertEquals(Language.MARKDOWN, Language.fromFileName("笔记.MD"));
        assertEquals(Language.MARKDOWN, Language.fromFileName("guide.markdown"));
        assertEquals(Language.MARKDOWN, Language.fromPath(Paths.get("docs", "a.md")));
        assertEquals(Language.PLAIN, Language.fromFileName("a.mdx"));
        assertEquals("Markdown", Language.MARKDOWN.displayName());
    }

    @Test
    void highlightsCommonMarkdownConstructs() {
        String text = "# 标题\n\n"
                + "> 引用内容\n\n"
                + "- [x] 完成\n"
                + "1. 第一项\n\n"
                + "```java\n"
                + "int a = 1;\n"
                + "```\n\n"
                + "正文 `code` **粗体** *斜体* ~~删除~~ [链接](https://example.com) ![图](a.png) "
                + "<https://auto.example> https://bare.example/path。\\*转义\n"
                + "---\n"
                + "| a | b |\n"
                + "| --- | --- |\n";
        List<Set<String>> styles = styles(text, Language.MARKDOWN);

        assertExact(styles, text, "#", "md-heading", "md-h1", "md-heading-marker");
        assertExact(styles, text, "标题", "md-heading", "md-h1");
        assertExact(styles, text, ">", "md-quote-marker");
        assertExact(styles, text, "引用内容", "md-quote");
        assertExact(styles, text, "- ", "md-list-marker");
        assertExact(styles, text, "[x]", "md-task-marker");
        assertExact(styles, text, "完成", new String[0]);
        assertExact(styles, text, "1. ", "md-list-marker");
        assertExact(styles, text, "```java", "md-code-fence");
        assertExact(styles, text, "int a = 1;", "md-code");
        assertExact(styles, text, "`code`", "md-inline-code");
        assertExact(styles, text, "**粗体**", "md-bold");
        assertExact(styles, text, "*斜体*", "md-italic");
        assertExact(styles, text, "~~删除~~", "md-strike");
        assertExact(styles, text, "[链接](https://example.com)", "md-link");
        assertExact(styles, text, "![图](a.png)", "md-image");
        assertExact(styles, text, "<https://auto.example>", "md-link");
        assertExact(styles, text, "https://bare.example/path", "md-link");
        assertExact(styles, text, "\\*", "md-escape");
        assertExact(styles, text, "---", "md-hr");
        assertExact(styles, text, "| --- | --- |", "md-table-sep");
        // 句末标点不属于链接
        int period = text.indexOf("path") + "path".length();
        assertTrue(styles.get(period).isEmpty());
    }

    @Test
    void handlesMalformedAndIncompleteMarkdownWithoutOverlap() {
        List<String> samples = List.of(
                "",
                "**未闭合 `code [链接](",
                "```\n未闭合的代码块\n还是代码",
                "> > 嵌套引用\n>>>",
                "***粗斜*** ___粗斜___ _a_b_ snake_case_name",
                "\\",
                "![图](没有括号",
                "#",
                "#没有空格不是标题",
                "- ",
                "- [ ]",
                "---\n***\n___",
                "﻿# 带 BOM 的标题\n正文");
        for (String sample : samples) {
            List<Set<String>> styles = styles(sample, Language.MARKDOWN);
            assertEquals(sample.length(), styles.size());
        }
    }

    @Test
    void ignoresUnmatchedEmphasisAndInlineCode() {
        String text = "**bad *also bad `tick snake_case_word";
        List<Set<String>> styles = styles(text, Language.MARKDOWN);
        for (Set<String> style : styles) {
            assertTrue(style.isEmpty(), "不完整标记不应高亮：" + style);
        }
    }

    @Test
    void largeMarkdownDisablesHighlighting() {
        int max = SyntaxHighlighter.MAX_HIGHLIGHT_LENGTH;
        String huge = ("# 标题\n正文 **粗体**\n").repeat(max / 10 + 1);
        assertFalse(SyntaxHighlighter.isHighlightEnabled(huge, Language.MARKDOWN));
        List<HighlightSpan> spans = SyntaxHighlighter.compute(huge, Language.MARKDOWN);
        int total = 0;
        for (HighlightSpan span : spans) {
            total += span.length();
            assertTrue(span.styleClasses().isEmpty());
        }
        assertEquals(huge.length(), total);
    }

    private static List<Set<String>> styles(String text, Language language) {
        List<HighlightSpan> spans = SyntaxHighlighter.compute(text, language);
        List<Set<String>> result = new ArrayList<>(text.length());
        int cursor = 0;
        for (HighlightSpan span : spans) {
            assertEquals(cursor, span.start());
            Set<String> style = new HashSet<>(span.styleClasses());
            for (int i = 0; i < span.length(); i++) {
                result.add(style);
            }
            cursor = span.end();
        }
        assertEquals(text.length(), cursor);
        return result;
    }

    private static void assertExact(List<Set<String>> styles, String text, String token, String... expected) {
        int index = text.indexOf(token);
        assertTrue(index >= 0, "测试文本中缺少片段：" + token);
        Set<String> expectedSet = Set.of(expected);
        for (int i = index; i < index + token.length(); i++) {
            assertEquals(expectedSet, styles.get(i), "片段 " + token + " 的 index " + i);
        }
    }
}
