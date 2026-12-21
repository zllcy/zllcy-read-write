package com.zllcy.readwrite.markdown;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownParserTest {

    @Test
    void parsesHeadingsParagraphsAndThematicBreaks() {
        String text = "# 一级\n\n"
                + "标题二\n---\n\n"
                + "## 二级 ##\n"
                + "正文第一行\n"
                + "正文第二行\n\n"
                + "第三段\n\n"
                + "***\n";
        List<MarkdownBlock> blocks = MarkdownParser.parse(text);
        assertEquals(6, blocks.size());

        MarkdownBlock.Heading h1 = assertInstanceOf(MarkdownBlock.Heading.class, blocks.get(0));
        assertEquals(1, h1.level());
        assertPlainText(h1.inlines(), "一级");

        MarkdownBlock.Heading h2 = assertInstanceOf(MarkdownBlock.Heading.class, blocks.get(1));
        assertEquals(2, h2.level());
        assertPlainText(h2.inlines(), "标题二");

        MarkdownBlock.Heading h3 = assertInstanceOf(MarkdownBlock.Heading.class, blocks.get(2));
        assertEquals(2, h3.level());
        assertPlainText(h3.inlines(), "二级");

        MarkdownBlock.Paragraph p1 = assertInstanceOf(MarkdownBlock.Paragraph.class, blocks.get(3));
        assertPlainText(p1.inlines(), "正文第一行 正文第二行");

        MarkdownBlock.Paragraph p2 = assertInstanceOf(MarkdownBlock.Paragraph.class, blocks.get(4));
        assertPlainText(p2.inlines(), "第三段");

        assertInstanceOf(MarkdownBlock.ThematicBreak.class, blocks.get(5));
    }

    @Test
    void parsesFencedCodeBlocks() {
        String text = "```java extra\n"
                + "int a = 1;\n"
                + "```\n\n"
                + "~~~\n"
                + "plain\n"
                + "still code";
        List<MarkdownBlock> blocks = MarkdownParser.parse(text);
        assertEquals(2, blocks.size());

        MarkdownBlock.CodeBlock java = assertInstanceOf(MarkdownBlock.CodeBlock.class, blocks.get(0));
        assertEquals("java", java.language());
        assertEquals("int a = 1;", java.code());

        MarkdownBlock.CodeBlock plain = assertInstanceOf(MarkdownBlock.CodeBlock.class, blocks.get(1));
        assertEquals("", plain.language());
        assertEquals("plain\nstill code", plain.code());
    }

    @Test
    void parsesNestedListsAndTaskItems() {
        String text = "- 一\n"
                + "  - 嵌套\n"
                + "- [x] 完成\n"
                + "- [ ] 待办\n\n"
                + "3. 第三项\n"
                + "4. 第四项\n";
        List<MarkdownBlock> blocks = MarkdownParser.parse(text);
        assertEquals(2, blocks.size());

        MarkdownBlock.ListBlock first = assertInstanceOf(MarkdownBlock.ListBlock.class, blocks.get(0));
        assertFalse(first.ordered());
        assertEquals(3, first.items().size());

        MarkdownBlock.ListItem item0 = first.items().get(0);
        assertFalse(item0.task());
        assertEquals(2, item0.blocks().size());
        assertInstanceOf(MarkdownBlock.Paragraph.class, item0.blocks().get(0));
        MarkdownBlock.ListBlock nested = assertInstanceOf(MarkdownBlock.ListBlock.class, item0.blocks().get(1));
        assertEquals(1, nested.items().size());
        assertPlainText(((MarkdownBlock.Paragraph) nested.items().get(0).blocks().get(0)).inlines(), "嵌套");

        MarkdownBlock.ListItem item1 = first.items().get(1);
        assertTrue(item1.task());
        assertTrue(item1.checked());
        assertPlainText(((MarkdownBlock.Paragraph) item1.blocks().get(0)).inlines(), "完成");

        MarkdownBlock.ListItem item2 = first.items().get(2);
        assertTrue(item2.task());
        assertFalse(item2.checked());

        MarkdownBlock.ListBlock ordered = assertInstanceOf(MarkdownBlock.ListBlock.class, blocks.get(1));
        assertTrue(ordered.ordered());
        assertEquals(3, ordered.startNumber());
        assertEquals(2, ordered.items().size());
    }

    @Test
    void parsesBlockQuotesRecursively() {
        String text = "> 第一行\n"
                + "> > 嵌套\n"
                + "\n"
                + "普通段落";
        List<MarkdownBlock> blocks = MarkdownParser.parse(text);
        assertEquals(2, blocks.size());

        MarkdownBlock.BlockQuote quote = assertInstanceOf(MarkdownBlock.BlockQuote.class, blocks.get(0));
        assertEquals(2, quote.blocks().size());
        MarkdownBlock.Paragraph p = assertInstanceOf(MarkdownBlock.Paragraph.class, quote.blocks().get(0));
        assertPlainText(p.inlines(), "第一行");
        MarkdownBlock.BlockQuote nested = assertInstanceOf(MarkdownBlock.BlockQuote.class, quote.blocks().get(1));
        MarkdownBlock.Paragraph nestedP = assertInstanceOf(MarkdownBlock.Paragraph.class, nested.blocks().get(0));
        assertPlainText(nestedP.inlines(), "嵌套");

        assertInstanceOf(MarkdownBlock.Paragraph.class, blocks.get(1));
    }

    @Test
    void parsesTables() {
        String text = "| 名称 | 值 |\n"
                + "| --- | :---: |\n"
                + "| A | **1** |\n"
                + "| B | `x` |\n\n"
                + "表后段落";
        List<MarkdownBlock> blocks = MarkdownParser.parse(text);
        assertEquals(2, blocks.size());

        MarkdownBlock.Table table = assertInstanceOf(MarkdownBlock.Table.class, blocks.get(0));
        assertEquals(2, table.header().size());
        assertPlainText(table.header().get(0), "名称");
        assertEquals(2, table.rows().size());
        assertPlainText(table.rows().get(0).get(0), "A");
        MarkdownInline.Emphasis bold = assertInstanceOf(MarkdownInline.Emphasis.class, table.rows().get(0).get(1).get(0));
        assertTrue(bold.strong());
        assertPlainText(bold.children(), "1");
        MarkdownInline.Code code = assertInstanceOf(MarkdownInline.Code.class, table.rows().get(1).get(1).get(0));
        assertEquals("x", code.text());

        assertInstanceOf(MarkdownBlock.Paragraph.class, blocks.get(1));
    }

    @Test
    void parsesInlineFormatting() {
        String text = "**粗体** *斜体* ***粗斜*** ~~删除~~ `代码` "
                + "[链接](https://example.com \"标题\") ![图](a.png) "
                + "<https://auto.example> <b>原样文本</b> \\*转义";
        List<MarkdownInline> inlines = MarkdownParser.parseInline(text);

        List<MarkdownInline> meaningful = inlines.stream()
                .filter(node -> !(node instanceof MarkdownInline.Text t && t.text().isBlank()))
                .toList();
        assertEquals(9, meaningful.size());

        MarkdownInline.Emphasis bold = assertInstanceOf(MarkdownInline.Emphasis.class, meaningful.get(0));
        assertTrue(bold.strong());
        assertFalse(bold.italic());
        assertPlainText(bold.children(), "粗体");

        MarkdownInline.Emphasis italic = assertInstanceOf(MarkdownInline.Emphasis.class, meaningful.get(1));
        assertFalse(italic.strong());
        assertTrue(italic.italic());
        assertPlainText(italic.children(), "斜体");

        MarkdownInline.Emphasis both = assertInstanceOf(MarkdownInline.Emphasis.class, meaningful.get(2));
        assertTrue(both.strong());
        assertTrue(both.italic());
        assertPlainText(both.children(), "粗斜");

        MarkdownInline.Strikethrough strike = assertInstanceOf(MarkdownInline.Strikethrough.class, meaningful.get(3));
        assertPlainText(strike.children(), "删除");

        MarkdownInline.Code code = assertInstanceOf(MarkdownInline.Code.class, meaningful.get(4));
        assertEquals("代码", code.text());

        MarkdownInline.Link link = assertInstanceOf(MarkdownInline.Link.class, meaningful.get(5));
        assertEquals("https://example.com", link.url());
        assertFalse(link.image());
        assertPlainText(link.children(), "链接");

        MarkdownInline.Link image = assertInstanceOf(MarkdownInline.Link.class, meaningful.get(6));
        assertEquals("a.png", image.url());
        assertTrue(image.image());
        assertPlainText(image.children(), "图");

        MarkdownInline.Link autolink = assertInstanceOf(MarkdownInline.Link.class, meaningful.get(7));
        assertEquals("https://auto.example", autolink.url());
        assertPlainText(autolink.children(), "https://auto.example");

        MarkdownInline.Text trailing = assertInstanceOf(MarkdownInline.Text.class, meaningful.get(8));
        assertTrue(trailing.text().contains("<b>原样文本</b>"));
        assertTrue(trailing.text().endsWith("*转义"));

        // 转义后的星号不应被当成强调标记；前面所有强调均已按预期解析完成。
        long emphasisCount = inlines.stream().filter(node -> node instanceof MarkdownInline.Emphasis).count();
        assertEquals(3, emphasisCount);
    }

    @Test
    void parsesHardAndSoftLineBreaks() {
        List<MarkdownInline> soft = MarkdownParser.parseInline("第一行\n第二行");
        assertPlainText(soft, "第一行 第二行");

        List<MarkdownInline> hardSpaces = MarkdownParser.parseInline("第一行  \n第二行");
        assertEquals(3, hardSpaces.size());
        assertPlainText(List.of(hardSpaces.get(0)), "第一行");
        assertInstanceOf(MarkdownInline.LineBreak.class, hardSpaces.get(1));
        assertPlainText(List.of(hardSpaces.get(2)), "第二行");

        List<MarkdownInline> hardBackslash = MarkdownParser.parseInline("第一行\\\n第二行");
        assertEquals(3, hardBackslash.size());
        assertInstanceOf(MarkdownInline.LineBreak.class, hardBackslash.get(1));
    }

    @Test
    void handlesEmptyBomAndUnclosedSyntax() {
        assertTrue(MarkdownParser.parse("").isEmpty());
        assertTrue(MarkdownParser.parse(null).isEmpty());

        List<MarkdownBlock> bom = MarkdownParser.parse("\uFEFF# 标题");
        MarkdownBlock.Heading heading = assertInstanceOf(MarkdownBlock.Heading.class, bom.get(0));
        assertPlainText(heading.inlines(), "标题");

        List<MarkdownBlock> broken = MarkdownParser.parse("**未闭合 [链接]( 没有闭合 `code");
        MarkdownBlock.Paragraph paragraph = assertInstanceOf(MarkdownBlock.Paragraph.class, broken.get(0));
        StringBuilder collected = new StringBuilder();
        for (MarkdownInline inline : paragraph.inlines()) {
            if (inline instanceof MarkdownInline.Text t) {
                collected.append(t.text());
            }
        }
        assertTrue(collected.toString().contains("**未闭合"));
        assertTrue(collected.toString().contains("`code"));
    }

    @Test
    void parsesLinksWithNestedBracketsAndParentheses() {
        List<MarkdownInline> inlines = MarkdownParser.parseInline("[a [b]](https://example.com/a_(b))");
        MarkdownInline.Link link = assertInstanceOf(MarkdownInline.Link.class, inlines.get(0));
        assertEquals("https://example.com/a_(b)", link.url());
        assertPlainText(link.children(), "a [b]");
    }

    private static void assertPlainText(List<MarkdownInline> inlines, String expected) {
        StringBuilder sb = new StringBuilder();
        for (MarkdownInline inline : inlines) {
            MarkdownInline.Text text = assertInstanceOf(MarkdownInline.Text.class, inline);
            sb.append(text.text());
        }
        assertEquals(expected, sb.toString());
    }
}
