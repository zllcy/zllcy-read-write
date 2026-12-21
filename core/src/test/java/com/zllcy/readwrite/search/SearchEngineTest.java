package com.zllcy.readwrite.search;

import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchEngineTest {

    // ---------- compile ----------

    @Test
    void literalSearchTreatsSpecialCharactersLiterally() {
        Pattern pattern = SearchEngine.compile("a.b", false, false);
        String text = "a.b axb";
        assertEquals(1, SearchEngine.count(pattern, text));
        assertEquals(new SearchEngine.Match(0, 3), SearchEngine.next(pattern, text, 0));
        // 字面量模式下括号等正则元字符不会导致编译错误
        Pattern paren = SearchEngine.compile("(", false, false);
        assertEquals(1, SearchEngine.count(paren, "(x)"));
    }

    @Test
    void caseSensitivityIsRespected() {
        String text = "Hello HELLO hello";
        Pattern insensitive = SearchEngine.compile("hello", false, false);
        Pattern sensitive = SearchEngine.compile("hello", true, false);
        assertEquals(3, SearchEngine.count(insensitive, text));
        assertEquals(1, SearchEngine.count(sensitive, text));
        assertEquals(new SearchEngine.Match(12, 17), SearchEngine.next(sensitive, text, 0));
        // 非 ASCII 字母也支持大小写不敏感
        assertEquals(1, SearchEngine.count(SearchEngine.compile("ä", false, false), "Ä"));
    }

    @Test
    void invalidRegexThrowsPatternSyntaxException() {
        assertThrows(PatternSyntaxException.class, () -> SearchEngine.compile("(", true, true));
        assertThrows(PatternSyntaxException.class, () -> SearchEngine.compile("[a-", true, true));
    }

    // ---------- next / previous ----------

    @Test
    void nextDoesNotWrapAround() {
        Pattern pattern = SearchEngine.compile("abc", true, false);
        String text = "abc abc";
        assertEquals(new SearchEngine.Match(0, 3), SearchEngine.next(pattern, text, 0));
        assertEquals(new SearchEngine.Match(4, 7), SearchEngine.next(pattern, text, 1));
        assertEquals(new SearchEngine.Match(4, 7), SearchEngine.next(pattern, text, 4));
        assertNull(SearchEngine.next(pattern, text, 7));
        // 越界的 from 会被收敛到文本长度
        assertNull(SearchEngine.next(pattern, text, 99));
        assertEquals(new SearchEngine.Match(0, 3), SearchEngine.next(pattern, text, -5));
    }

    @Test
    void previousFindsLastMatchEndingBeforeOrAtFrom() {
        Pattern pattern = SearchEngine.compile("abc", true, false);
        String text = "abc abc";
        assertNull(SearchEngine.previous(pattern, text, 2));
        assertEquals(new SearchEngine.Match(0, 3), SearchEngine.previous(pattern, text, 3));
        assertEquals(new SearchEngine.Match(0, 3), SearchEngine.previous(pattern, text, 4));
        assertEquals(new SearchEngine.Match(4, 7), SearchEngine.previous(pattern, text, 7));
        assertEquals(new SearchEngine.Match(4, 7), SearchEngine.previous(pattern, text, 100));
    }

    @Test
    void regexDigitsNavigation() {
        Pattern pattern = SearchEngine.compile("\\d+", true, true);
        String text = "a12b345";
        assertEquals(2, SearchEngine.count(pattern, text));
        assertEquals(new SearchEngine.Match(1, 3), SearchEngine.next(pattern, text, 0));
        assertEquals(new SearchEngine.Match(4, 7), SearchEngine.next(pattern, text, 3));
        assertNull(SearchEngine.next(pattern, text, 7));
        assertEquals(new SearchEngine.Match(1, 3), SearchEngine.previous(pattern, text, 4));
        assertEquals(new SearchEngine.Match(4, 7), SearchEngine.previous(pattern, text, 7));
        assertEquals(0, SearchEngine.countBefore(pattern, text, 2));
        assertEquals(1, SearchEngine.countBefore(pattern, text, 3));
        assertEquals(1, SearchEngine.countBefore(pattern, text, 6));
        assertEquals(2, SearchEngine.countBefore(pattern, text, 7));
    }

    @Test
    void zeroLengthMatchesAreSkippedWhenNavigating() {
        Pattern stars = SearchEngine.compile("a*", true, true);
        assertEquals(0, SearchEngine.count(stars, "bbb"));
        assertNull(SearchEngine.next(stars, "bbb", 0));
        assertNull(SearchEngine.previous(stars, "bbb", 3));

        assertEquals(1, SearchEngine.count(stars, "baaac"));
        assertEquals(new SearchEngine.Match(1, 4), SearchEngine.next(stars, "baaac", 0));
        assertNull(SearchEngine.next(stars, "baaac", 4));
        assertEquals(new SearchEngine.Match(1, 4), SearchEngine.previous(stars, "baaac", 4));
        assertNull(SearchEngine.previous(stars, "baaac", 3));

        Pattern empty = SearchEngine.compile("", true, true);
        assertEquals(0, SearchEngine.count(empty, "abc"));
        assertNull(SearchEngine.next(empty, "abc", 0));
        assertNull(SearchEngine.previous(empty, "abc", 3));
    }

    @Test
    void searchOnEmptyTextReturnsNothing() {
        Pattern pattern = SearchEngine.compile("x", false, false);
        assertEquals(0, SearchEngine.count(pattern, ""));
        assertNull(SearchEngine.next(pattern, "", 0));
        assertNull(SearchEngine.previous(pattern, "", 0));
    }

    // ---------- expandReplacement ----------

    @Test
    void expandReplacementInLiteralModeReturnsReplacementAsIs() {
        Pattern pattern = SearchEngine.compile("user", true, false);
        String result = SearchEngine.expandReplacement(pattern, "user@host",
                new SearchEngine.Match(0, 4), "$1\\n", false);
        assertEquals("$1\\n", result);
    }

    @Test
    void expandReplacementInRegexModeSupportsGroupsAndEscapedDollar() {
        Pattern pattern = SearchEngine.compile("(\\w+)@(\\w+)", true, true);
        String text = "mail user@host now";
        SearchEngine.Match match = new SearchEngine.Match(5, 14);
        assertEquals(match, SearchEngine.next(pattern, text, 0));
        assertEquals("host.user", SearchEngine.expandReplacement(pattern, text, match, "$2.$1", true));
        assertEquals("user@host!", SearchEngine.expandReplacement(pattern, text, match, "$0!", true));
        assertEquals("$1", SearchEngine.expandReplacement(pattern, text, match, "\\$1", true));
        // 替换文本中不含分组引用时完整返回，不受匹配位置前文本影响
        assertEquals("X", SearchEngine.expandReplacement(pattern, text, match, "X", true));
    }

    @Test
    void expandReplacementRejectsInvalidGroupReference() {
        Pattern pattern = SearchEngine.compile("(a)(b)", true, true);
        String text = "ab";
        SearchEngine.Match match = new SearchEngine.Match(0, 2);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> SearchEngine.expandReplacement(pattern, text, match, "$3", true));
        assertTrue(error.getMessage().contains("分组引用"), error.getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> SearchEngine.expandReplacement(pattern, text, match, "x$", true));
    }

    @Test
    void expandReplacementThrowsWhenMatchNotFound() {
        Pattern pattern = SearchEngine.compile("ab", true, true);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> SearchEngine.expandReplacement(pattern, "abab", new SearchEngine.Match(1, 2), "x", true));
        assertTrue(error.getMessage().contains("未找到"), error.getMessage());
    }

    // ---------- replaceAll ----------

    @Test
    void replaceAllLiteralText() {
        Pattern pattern = SearchEngine.compile("a.b", true, false);
        assertEquals("X X axb", SearchEngine.replaceAll(pattern, "a.b a.b axb", "X", false));
        // 字面量模式下替换文本中的 $ 与 \ 原样输出
        Pattern b = SearchEngine.compile("b", true, false);
        assertEquals("a $1\\n c", SearchEngine.replaceAll(b, "a b c", "$1\\n", false));
    }

    @Test
    void replaceAllRegexWithGroups() {
        Pattern pattern = SearchEngine.compile("(\\d+)", true, true);
        assertEquals("a[1]b[22]c[333]", SearchEngine.replaceAll(pattern, "a1b22c333", "[$1]", true));
        Pattern swap = SearchEngine.compile("(\\w+)-(\\w+)", true, true);
        assertEquals("B:A", SearchEngine.replaceAll(swap, "A-B", "$2:$1", true));
    }

    @Test
    void replaceAllRegexSkipsZeroLengthMatches() {
        Pattern stars = SearchEngine.compile("a*", true, true);
        assertEquals("bXc", SearchEngine.replaceAll(stars, "baac", "X", true));
        Pattern xs = SearchEngine.compile("x*", true, true);
        assertEquals("abc", SearchEngine.replaceAll(xs, "abc", "X", true));
        Pattern empty = SearchEngine.compile("", true, true);
        assertEquals("abc", SearchEngine.replaceAll(empty, "abc", "X", true));
    }

    @Test
    void replaceAllRejectsInvalidGroupReferenceWithoutPartialResult() {
        Pattern pattern = SearchEngine.compile("(a)", true, true);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> SearchEngine.replaceAll(pattern, "a a", "$2", true));
        assertTrue(error.getMessage().contains("分组引用"), error.getMessage());
    }

    @Test
    void replaceAllWithoutMatchesReturnsOriginalText() {
        Pattern pattern = SearchEngine.compile("zzz", false, false);
        String text = "abc\ndef";
        assertEquals(text, SearchEngine.replaceAll(pattern, text, "X", false));
        assertEquals(text, SearchEngine.replaceAll(pattern, text, "X", true));
    }
}
