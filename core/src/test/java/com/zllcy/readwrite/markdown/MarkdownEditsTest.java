package com.zllcy.readwrite.markdown;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MarkdownEditsTest {
    private static MarkdownEdits.Result applyAndCheck(String text, MarkdownEdits.Result result) {
        String updated = result.applyTo(text);
        assertEquals(updated, updated.substring(0, result.replaceStart()) + result.replacement()
                + updated.substring(result.replaceStart() + result.replacement().length()));
        return result;
    }

    // ---------- 行内格式 ----------

    @Test
    void boldWrapsSelectionAndSelectsInnerText() {
        String text = "hello world";
        MarkdownEdits.Result result = applyAndCheck(text, MarkdownEdits.bold(text, 6, 11));
        assertEquals("hello **world**", result.applyTo(text));
        assertEquals(8, result.selectionStart());
        assertEquals(13, result.selectionEnd());
        assertEquals("world", result.applyTo(text).substring(result.selectionStart(), result.selectionEnd()));
    }

    @Test
    void boldTogglesOffWhenSelectionIsInsideOrIncludesMarkers() {
        String inside = "hello **world**";
        MarkdownEdits.Result a = MarkdownEdits.bold(inside, 8, 13);
        assertEquals("hello world", a.applyTo(inside));
        assertEquals(6, a.selectionStart());
        assertEquals(11, a.selectionEnd());

        String whole = "**hello**";
        MarkdownEdits.Result b = MarkdownEdits.bold(whole, 0, 9);
        assertEquals("hello", b.applyTo(whole));
        assertEquals(0, b.selectionStart());
        assertEquals(5, b.selectionEnd());
    }

    @Test
    void boldWithEmptySelectionInsertsPlaceholderAndRemovesEmptyPair() {
        String text = "abc";
        MarkdownEdits.Result insert = MarkdownEdits.bold(text, 1, 1);
        String updated = insert.applyTo(text);
        assertEquals("a**粗体文本**bc", updated);
        assertEquals("粗体文本", updated.substring(insert.selectionStart(), insert.selectionEnd()));

        MarkdownEdits.Result remove = MarkdownEdits.bold("****", 2, 2);
        assertEquals("", remove.applyTo("****"));
        assertEquals(0, remove.selectionStart());
    }

    @Test
    void italicOnBoldSelectionProducesBoldItalicInsteadOfUnwrappingOneStar() {
        String text = "**hello**";
        MarkdownEdits.Result result = MarkdownEdits.italic(text, 2, 7);
        assertEquals("***hello***", result.applyTo(text));

        String single = "*hello*";
        MarkdownEdits.Result off = MarkdownEdits.italic(single, 1, 6);
        assertEquals("hello", off.applyTo(single));
    }

    @Test
    void strikethroughAndInlineCodeWrapAndToggle() {
        String text = "abc";
        MarkdownEdits.Result strike = MarkdownEdits.strikethrough(text, 0, 3);
        assertEquals("~~abc~~", strike.applyTo(text));
        MarkdownEdits.Result strikeOff = MarkdownEdits.strikethrough("~~abc~~", 2, 5);
        assertEquals("abc", strikeOff.applyTo("~~abc~~"));

        MarkdownEdits.Result code = MarkdownEdits.inlineCode(text, 1, 1);
        String updated = code.applyTo(text);
        assertEquals("a`代码`bc", updated);
        assertEquals("代码", updated.substring(code.selectionStart(), code.selectionEnd()));
        MarkdownEdits.Result codeOff = MarkdownEdits.inlineCode("a`code`b", 2, 6);
        assertEquals("acodeb", codeOff.applyTo("a`code`b"));
    }

    @Test
    void linkAndImageInsertPlaceholdersOrUseSelectionAsLabel() {
        String text = "abc def";
        MarkdownEdits.Result withSelection = MarkdownEdits.link(text, 4, 7);
        String linked = withSelection.applyTo(text);
        assertEquals("abc [def](https://)", linked);
        assertEquals("https://", linked.substring(withSelection.selectionStart(), withSelection.selectionEnd()));

        MarkdownEdits.Result empty = MarkdownEdits.link("", 0, 0);
        String emptyLinked = empty.applyTo("");
        assertEquals("[链接文字](https://)", emptyLinked);
        assertEquals("链接文字", emptyLinked.substring(empty.selectionStart(), empty.selectionEnd()));

        MarkdownEdits.Result image = MarkdownEdits.image("", 0, 0);
        String imageText = image.applyTo("");
        assertEquals("![图片描述](图片路径)", imageText);
        assertEquals("图片描述", imageText.substring(image.selectionStart(), image.selectionEnd()));

        MarkdownEdits.Result imageSelection = MarkdownEdits.image("cat", 0, 3);
        String selectedImage = imageSelection.applyTo("cat");
        assertEquals("![cat](图片路径)", selectedImage);
        assertEquals("图片路径",
                selectedImage.substring(imageSelection.selectionStart(), imageSelection.selectionEnd()));
    }

    // ---------- 标题 / 引用 / 列表 ----------

    @Test
    void headingAddsReplacesAndTogglesPrefix() {
        String plain = "title";
        MarkdownEdits.Result add = MarkdownEdits.heading(plain, 0, 0, 1);
        assertEquals("# title", add.applyTo(plain));
        assertEquals(2, add.selectionStart());

        String second = "## title";
        MarkdownEdits.Result replace = MarkdownEdits.heading(second, 0, 0, 3);
        assertEquals("### title", replace.applyTo(second));
        assertEquals(4, replace.selectionStart());

        MarkdownEdits.Result toggle = MarkdownEdits.heading("### title", 0, 0, 3);
        assertEquals("title", toggle.applyTo("### title"));
        assertEquals(0, toggle.selectionStart());
    }

    @Test
    void headingOnMixedLinesNormalizesAllAndSkipsBlankLines() {
        String text = "# a\n\n## b";
        MarkdownEdits.Result result = MarkdownEdits.heading(text, 0, text.length(), 2);
        assertEquals("## a\n\n## b", result.applyTo(text));

        String same = "# a\n# b";
        MarkdownEdits.Result toggle = MarkdownEdits.heading(same, 0, same.length(), 1);
        assertEquals("a\nb", toggle.applyTo(same));
    }

    @Test
    void blockquoteAddsAndRemovesOnEachSelectedLine() {
        String text = "a\nb";
        MarkdownEdits.Result add = MarkdownEdits.blockquote(text, 0, text.length());
        assertEquals("> a\n> b", add.applyTo(text));
        assertEquals(2, add.selectionStart());
        assertEquals(7, add.selectionEnd());

        String quoted = "> a\n> b";
        MarkdownEdits.Result off = MarkdownEdits.blockquote(quoted, 0, quoted.length());
        assertEquals("a\nb", off.applyTo(quoted));

        MarkdownEdits.Result mixed = MarkdownEdits.blockquote("> a\nb", 0, 5);
        assertEquals("> a\n> b", mixed.applyTo("> a\nb"));
    }

    @Test
    void unorderedListAddsTogglesAndSkipsBlankLines() {
        String text = "a\n\nb";
        MarkdownEdits.Result add = MarkdownEdits.unorderedList(text, 0, text.length());
        assertEquals("- a\n\n- b", add.applyTo(text));

        String list = "- a\n- b";
        MarkdownEdits.Result off = MarkdownEdits.unorderedList(list, 0, list.length());
        assertEquals("a\nb", off.applyTo(list));

        MarkdownEdits.Result caret = MarkdownEdits.unorderedList("item", 0, 0);
        assertEquals("- item", caret.applyTo("item"));
        assertEquals(2, caret.selectionStart());
    }

    @Test
    void orderedListNumbersLinesAndReplacesOtherListMarkers() {
        String text = "a\nb";
        MarkdownEdits.Result add = MarkdownEdits.orderedList(text, 0, text.length());
        assertEquals("1. a\n2. b", add.applyTo(text));

        String bullets = "- a\n- b";
        MarkdownEdits.Result convert = MarkdownEdits.orderedList(bullets, 0, bullets.length());
        assertEquals("1. a\n2. b", convert.applyTo(bullets));

        String ordered = "1. a\n2. b";
        MarkdownEdits.Result off = MarkdownEdits.orderedList(ordered, 0, ordered.length());
        assertEquals("a\nb", off.applyTo(ordered));
    }

    @Test
    void taskListAddsConvertsAndToggles() {
        String text = "a\nb";
        MarkdownEdits.Result add = MarkdownEdits.taskList(text, 0, text.length());
        assertEquals("- [ ] a\n- [ ] b", add.applyTo(text));

        MarkdownEdits.Result fromBullet = MarkdownEdits.taskList("- a", 0, 1);
        assertEquals("- [ ] a", fromBullet.applyTo("- a"));

        MarkdownEdits.Result off = MarkdownEdits.taskList("- [x] done", 0, 1);
        assertEquals("done", off.applyTo("- [x] done"));

        String mixed = "- [x] a\nb";
        MarkdownEdits.Result keepChecked = MarkdownEdits.unorderedList(mixed, 0, mixed.length());
        assertEquals("- [x] a\n- b", keepChecked.applyTo(mixed));
    }

    @Test
    void lineEditsPreserveIndentation() {
        MarkdownEdits.Result heading = MarkdownEdits.heading("    title", 4, 4, 2);
        assertEquals("    ## title", heading.applyTo("    title"));
        assertEquals(7, heading.selectionStart());

        MarkdownEdits.Result bullet = MarkdownEdits.unorderedList("    item", 0, 0);
        assertEquals("    - item", bullet.applyTo("    item"));
    }

    // ---------- 块级插入 ----------

    @Test
    void emptyCodeBlockInsertsOnBlankLineOrBelowFilledLine() {
        MarkdownEdits.Result empty = MarkdownEdits.codeBlock("", 0, 0);
        String block = empty.applyTo("");
        assertEquals("```\n代码\n```", block);
        assertEquals("代码", block.substring(empty.selectionStart(), empty.selectionEnd()));

        MarkdownEdits.Result below = MarkdownEdits.codeBlock("abc", 0, 0);
        String belowText = below.applyTo("abc");
        assertEquals("abc\n```\n代码\n```", belowText);
        assertEquals("代码", belowText.substring(below.selectionStart(), below.selectionEnd()));
    }

    @Test
    void codeBlockWrapsSelectionAndSeparatesFromSurroundingText() {
        String fullLine = "print(1)";
        MarkdownEdits.Result wrap = MarkdownEdits.codeBlock(fullLine, 0, fullLine.length());
        assertEquals("```\nprint(1)\n```", wrap.applyTo(fullLine));
        assertEquals("print(1)",
                wrap.applyTo(fullLine).substring(wrap.selectionStart(), wrap.selectionEnd()));

        String withNewline = "a\nb\nc";
        MarkdownEdits.Result lineWithNewline = MarkdownEdits.codeBlock(withNewline, 2, 4);
        assertEquals("a\n```\nb\n```\nc", lineWithNewline.applyTo(withNewline));

        String midLine = "a x b";
        MarkdownEdits.Result mid = MarkdownEdits.codeBlock(midLine, 2, 3);
        assertEquals("a \n```\nx\n```\n b", mid.applyTo(midLine));
        assertEquals("x", mid.applyTo(midLine).substring(mid.selectionStart(), mid.selectionEnd()));
    }

    @Test
    void tableInsertsTemplateAndSelectsFirstHeaderCell() {
        MarkdownEdits.Result result = MarkdownEdits.table("", 0, 0);
        String text = result.applyTo("");
        assertEquals("| 列 1 | 列 2 | 列 3 |\n| --- | --- | --- |\n| 内容 | 内容 | 内容 |", text);
        assertEquals("列 1", text.substring(result.selectionStart(), result.selectionEnd()));

        MarkdownEdits.Result below = MarkdownEdits.table("intro", 2, 2);
        String belowText = below.applyTo("intro");
        assertEquals("intro\n" + text, belowText);
        assertEquals("列 1", belowText.substring(below.selectionStart(), below.selectionEnd()));
    }

    @Test
    void horizontalRuleInsertsOnBlankLineOrBelowFilledLine() {
        MarkdownEdits.Result empty = MarkdownEdits.horizontalRule("", 0, 0);
        assertEquals("---", empty.applyTo(""));
        assertEquals(3, empty.selectionStart());

        MarkdownEdits.Result below = MarkdownEdits.horizontalRule("abc", 0, 0);
        assertEquals("abc\n---", below.applyTo("abc"));
        assertEquals(7, below.selectionStart());
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> MarkdownEdits.heading("a", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> MarkdownEdits.heading("a", 0, 0, 7));
        assertThrows(IllegalArgumentException.class, () -> MarkdownEdits.bold(null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> MarkdownEdits.bold("a", -1, 0));
        assertThrows(IllegalArgumentException.class, () -> MarkdownEdits.bold("a", 1, 0));
        assertThrows(IllegalArgumentException.class, () -> MarkdownEdits.bold("a", 0, 2));
    }
}
