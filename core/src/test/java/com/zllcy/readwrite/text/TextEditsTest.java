package com.zllcy.readwrite.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TextEditsTest {
    private static final String UNIT = "    ";

    // ---------- indent ----------

    @Test
    void indentWithEmptySelectionInsertsOneUnitAtCaret() {
        TextEdits.Result result = TextEdits.indent("abc", 1, 1, UNIT);
        assertEquals("a    bc", result.text());
        assertEquals(5, result.selectionStart());
        assertEquals(5, result.selectionEnd());

        TextEdits.Result atEnd = TextEdits.indent("abc", 3, 3, "\t");
        assertEquals("abc\t", atEnd.text());
        assertEquals(4, atEnd.selectionStart());
        assertEquals(4, atEnd.selectionEnd());

        TextEdits.Result empty = TextEdits.indent("", 0, 0, UNIT);
        assertEquals(UNIT, empty.text());
        assertEquals(4, empty.selectionStart());
    }

    @Test
    void indentSingleLineSelectionOnlyTouchesThatLine() {
        TextEdits.Result result = TextEdits.indent("hello\nworld", 1, 3, UNIT);
        assertEquals("    hello\nworld", result.text());
        assertEquals(5, result.selectionStart());
        assertEquals(7, result.selectionEnd());
        assertEquals("el", result.text().substring(result.selectionStart(), result.selectionEnd()));
    }

    @Test
    void indentMultiLineSelectionShiftsIncludedLines() {
        TextEdits.Result result = TextEdits.indent("a\nb\nc", 0, 3, UNIT);
        assertEquals("    a\n    b\nc", result.text());
        assertEquals(4, result.selectionStart());
        assertEquals(11, result.selectionEnd());
        assertEquals("a\n    b", result.text().substring(result.selectionStart(), result.selectionEnd()));
    }

    @Test
    void indentSelectionEndingWithNewlineDoesNotIndentNextLine() {
        TextEdits.Result result = TextEdits.indent("a\nb\nc", 0, 4, UNIT);
        assertEquals("    a\n    b\nc", result.text());
        assertEquals(4, result.selectionStart());
        assertEquals(12, result.selectionEnd());
        assertEquals("a\n    b\n", result.text().substring(result.selectionStart(), result.selectionEnd()));
    }

    @Test
    void indentSelectionStartingInMiddleOfLineStillIndentsWholeLine() {
        TextEdits.Result result = TextEdits.indent("one\ntwo\nthree", 5, 9, UNIT);
        // 选区从第 2 行的 o 开始，覆盖 "wo\nt"
        assertEquals("one\n    two\n    three", result.text());
        assertEquals(9, result.selectionStart());
        assertEquals(17, result.selectionEnd());
        assertEquals("wo\n    t", result.text().substring(result.selectionStart(), result.selectionEnd()));
    }

    @Test
    void indentSelectionCoveringOnlyNewlineIndentsLineAbove() {
        TextEdits.Result result = TextEdits.indent("a\nb", 1, 2, UNIT);
        assertEquals("    a\nb", result.text());
        assertEquals(5, result.selectionStart());
        assertEquals(6, result.selectionEnd());
    }

    @Test
    void indentOnLastLineWithoutTrailingNewline() {
        TextEdits.Result result = TextEdits.indent("a\nb\nc", 4, 5, UNIT);
        assertEquals("a\nb\n    c", result.text());
        assertEquals(8, result.selectionStart());
        assertEquals(9, result.selectionEnd());
    }

    @Test
    void indentEmptyLinesBetweenSelectedLines() {
        TextEdits.Result result = TextEdits.indent("a\n\nb", 0, 4, UNIT);
        assertEquals("    a\n    \n    b", result.text());
    }

    // ---------- outdent ----------

    @Test
    void outdentRemovesSpacesAndTabs() {
        TextEdits.Result spaces = TextEdits.outdent("    a\n    b", 0, 11, UNIT);
        assertEquals("a\nb", spaces.text());
        assertEquals(0, spaces.selectionStart());
        assertEquals(3, spaces.selectionEnd());
        assertEquals("a\nb", spaces.text().substring(spaces.selectionStart(), spaces.selectionEnd()));

        TextEdits.Result mixed = TextEdits.outdent("\tabc\n  def", 0, 10, UNIT);
        assertEquals("abc\ndef", mixed.text());
        assertEquals(0, mixed.selectionStart());
        assertEquals(7, mixed.selectionEnd());
    }

    @Test
    void outdentRemovesAtMostOneIndentUnitOfSpaces() {
        TextEdits.Result result = TextEdits.outdent("        deep", 0, 12, UNIT);
        // 每行只移除一个缩进单元（4 个空格）
        assertEquals("    deep", result.text());
        assertEquals(0, result.selectionStart());
        assertEquals(8, result.selectionEnd());

        // 反缩进后再次反缩进
        TextEdits.Result second = TextEdits.outdent(result.text(), 0, 8, UNIT);
        assertEquals("deep", second.text());
    }

    @Test
    void outdentTabIsRemovedEvenIfIndentUnitIsSpaces() {
        TextEdits.Result result = TextEdits.outdent("\ta", 0, 2, UNIT);
        assertEquals("a", result.text());
        assertEquals(0, result.selectionStart());
        assertEquals(1, result.selectionEnd());
    }

    @Test
    void outdentLineWithoutIndentLeavesItUnchanged() {
        TextEdits.Result result = TextEdits.outdent("abc", 1, 1, UNIT);
        assertEquals("abc", result.text());
        assertEquals(1, result.selectionStart());
        assertEquals(1, result.selectionEnd());

        TextEdits.Result multi = TextEdits.outdent("    a\nb\n    c", 0, 13, UNIT);
        assertEquals("a\nb\nc", multi.text());
        assertEquals(0, multi.selectionStart());
        assertEquals(5, multi.selectionEnd());
    }

    @Test
    void outdentWithCaretOnlyRemovesIndentOnCurrentLine() {
        TextEdits.Result result = TextEdits.outdent("    abc", 6, 6, UNIT);
        assertEquals("abc", result.text());
        assertEquals(2, result.selectionStart());
        assertEquals(2, result.selectionEnd());

        TextEdits.Result caretInIndent = TextEdits.outdent("    abc", 2, 2, UNIT);
        assertEquals("abc", caretInIndent.text());
        assertEquals(0, caretInIndent.selectionStart());
        assertEquals(0, caretInIndent.selectionEnd());
    }

    @Test
    void outdentDoesNotTouchLineAfterTrailingSelectedNewline() {
        TextEdits.Result result = TextEdits.outdent("    a\n    b\n    c", 0, 12, UNIT);
        // 选区 0..12 覆盖到第二行行尾换行符，第三行不应被反缩进
        assertEquals("a\nb\n    c", result.text());
        assertEquals("a\nb\n", result.text().substring(result.selectionStart(), result.selectionEnd()));
    }

    @Test
    void outdentSelectionStartingInsideIndentClampsToLineStart() {
        TextEdits.Result result = TextEdits.outdent("    abc", 2, 5, UNIT);
        assertEquals("abc", result.text());
        assertEquals(0, result.selectionStart());
        assertEquals(1, result.selectionEnd());
        assertEquals("a", result.text().substring(result.selectionStart(), result.selectionEnd()));
    }

    @Test
    void outdentSelectionSpanningPartialFirstLineAndSecondLine() {
        TextEdits.Result result = TextEdits.outdent("    a\n    b", 5, 11, UNIT);
        assertEquals("a\nb", result.text());
        assertEquals(1, result.selectionStart());
        assertEquals(3, result.selectionEnd());
        assertEquals("\nb", result.text().substring(result.selectionStart(), result.selectionEnd()));
    }

    @Test
    void outdentLinesWithFewerSpacesThanIndentUnit() {
        TextEdits.Result result = TextEdits.outdent("  a\n b\nc", 0, 8, UNIT);
        assertEquals("a\nb\nc", result.text());
        assertEquals(0, result.selectionStart());
        assertEquals(5, result.selectionEnd());
    }

    @Test
    void outdentEmptyLinesAndEmptyTextAreSafe() {
        TextEdits.Result empty = TextEdits.outdent("", 0, 0, UNIT);
        assertEquals("", empty.text());
        assertEquals(0, empty.selectionStart());

        TextEdits.Result blankLines = TextEdits.outdent("    a\n\n    b", 0, 12, UNIT);
        assertEquals("a\n\nb", blankLines.text());
    }

    // ---------- round-trip ----------

    @Test
    void indentThenOutdentRestoresTextAndSelection() {
        String[] samples = {"a\nb\nc", "one\ntwo\nthree\nfour", "    indented\n  less\nx"};
        int[][] selections = {{0, 5}, {2, 14}, {1, 20}};
        for (int s = 0; s < samples.length; s++) {
            String text = samples[s];
            int start = Math.min(selections[s][0], text.length());
            int end = Math.min(selections[s][1], text.length());
            TextEdits.Result indented = TextEdits.indent(text, start, end, UNIT);
            TextEdits.Result restored = TextEdits.outdent(indented.text(),
                    indented.selectionStart(), indented.selectionEnd(), UNIT);
            assertEquals(text, restored.text(), "sample " + s);
        }

        TextEdits.Result whole = TextEdits.indent("a\nb\nc", 0, 5, UNIT);
        TextEdits.Result back = TextEdits.outdent(whole.text(), whole.selectionStart(), whole.selectionEnd(), UNIT);
        assertEquals("a\nb\nc", back.text());
        assertEquals(0, back.selectionStart());
        assertEquals(5, back.selectionEnd());
    }

    // ---------- validation ----------

    @Test
    void rejectsInvalidRangesAndNullText() {
        assertThrows(IllegalArgumentException.class, () -> TextEdits.indent(null, 0, 0, UNIT));
        assertThrows(IllegalArgumentException.class, () -> TextEdits.outdent(null, 0, 0, UNIT));
        assertThrows(IllegalArgumentException.class, () -> TextEdits.indent("abc", -1, 1, UNIT));
        assertThrows(IllegalArgumentException.class, () -> TextEdits.indent("abc", 2, 1, UNIT));
        assertThrows(IllegalArgumentException.class, () -> TextEdits.indent("abc", 0, 4, UNIT));
        assertThrows(IllegalArgumentException.class, () -> TextEdits.outdent("abc", 0, 4, UNIT));
        assertThrows(IllegalArgumentException.class, () -> TextEdits.outdent("abc", 3, 2, UNIT));
    }
}
