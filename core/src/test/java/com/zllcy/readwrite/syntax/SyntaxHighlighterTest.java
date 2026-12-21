package com.zllcy.readwrite.syntax;

import com.zllcy.readwrite.model.Language;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyntaxHighlighterTest {

    @Test
    void spansAlwaysCoverWholeTextForEveryLanguage() {
        List<String> samples = List.of(
                "",
                "plain text only",
                "{\"a\": [1, true, null, \"s\"]}",
                "2024-05-20 12:34:56,789 ERROR main - failed\n\tat com.example.Foo.bar(Foo.java:10)\n",
                "\n\n",
                "尾部没有换行");
        for (Language language : Language.values()) {
            for (String sample : samples) {
                List<HighlightSpan> spans = SyntaxHighlighter.compute(sample, language);
                int cursor = 0;
                for (HighlightSpan span : spans) {
                    assertEquals(cursor, span.start(), language + " / " + sample);
                    if (!sample.isEmpty()) {
                        assertTrue(span.length() > 0, "不应出现零长度区间");
                    }
                    cursor = span.end();
                }
                assertEquals(sample.length(), cursor, language + " / " + sample);
            }
        }
    }

    @Test
    void plainLanguageProducesNoTokenClasses() {
        List<Set<String>> styles = styles("2024-05-20 ERROR {\"a\": 1}", Language.PLAIN);
        assertTrue(styles.stream().allMatch(Set::isEmpty));
    }

    @Test
    void highlightsJsonTokens() {
        String text = "{\"key\": \"value\", \"n\": 12.5e-3, \"ok\": true, \"bad\": TRUE}";
        List<Set<String>> styles = styles(text, Language.JSON);

        assertRange(styles, text, "{", "json-punct");
        assertRange(styles, text, "\"key\"", "json-key");
        assertRange(styles, text, "\"value\"", "json-string");
        assertRange(styles, text, "12.5e-3", "json-number");
        assertRange(styles, text, "true", "json-literal");
        assertRange(styles, text, "TRUE", "json-invalid");
        assertRange(styles, text, ":", "json-punct");
        assertRange(styles, text, ",", "json-punct");
        // 空白不带样式
        assertTrue(styles.get(text.indexOf(' ')).isEmpty());
    }

    @Test
    void highlightsNestedJsonAndLiterals() {
        String text = "{\"arr\": [-0, 1.5, false, null, {\"inner\": \"x\"}]}";
        List<Set<String>> styles = styles(text, Language.JSON);

        assertRange(styles, text, "\"arr\"", "json-key");
        assertRange(styles, text, "-0", "json-number");
        assertRange(styles, text, "1.5", "json-number");
        assertRange(styles, text, "false", "json-literal");
        assertRange(styles, text, "null", "json-literal");
        assertRange(styles, text, "\"inner\"", "json-key");
        assertRange(styles, text, "\"x\"", "json-string");
        assertRange(styles, text, "[", "json-punct");
        assertRange(styles, text, "]", "json-punct");
    }

    @Test
    void marksUnterminatedStringInvalidUpToLineEnd() {
        String text = "{\"a\": \"abc\n\"next\": 1}";
        List<Set<String>> styles = styles(text, Language.JSON);
        int start = text.indexOf('"', text.indexOf(':') + 1);
        int newline = text.indexOf('\n');

        for (int i = start; i < newline; i++) {
            assertEquals(Set.of("json-invalid"), styles.get(i), "index " + i);
        }
        assertEquals(Set.of(), styles.get(newline));
        assertRange(styles, text, "\"next\"", "json-key");
        assertRange(styles, text, "1", "json-number");
    }

    @Test
    void handlesEscapedQuotesInsideStrings() {
        String text = "{\"k\": \"a\\\"b\"}";
        List<Set<String>> styles = styles(text, Language.JSON);
        int start = text.indexOf("\"a");
        int end = start + "\"a\\\"b\"".length();
        for (int i = start; i < end; i++) {
            assertEquals(Set.of("json-string"), styles.get(i), "index " + i);
        }
    }

    @Test
    void marksUnterminatedStringEndingWithBackslashInvalid() {
        String text = "{\"k\": \"abc\\";
        List<Set<String>> styles = styles(text, Language.JSON);
        int start = text.indexOf("\"abc");
        for (int i = start; i < text.length(); i++) {
            assertEquals(Set.of("json-invalid"), styles.get(i), "index " + i);
        }
    }

    @Test
    void marksMalformedNumbersAndWordsInvalid() {
        String text = "[01, 123abc, foo]";
        List<Set<String>> styles = styles(text, Language.JSON);
        assertRange(styles, text, "01", "json-invalid");
        assertRange(styles, text, "123abc", "json-invalid");
        assertRange(styles, text, "foo", "json-invalid");
    }

    @Test
    void highlightsLogLevelsTimestampsAndExceptions() {
        String text = "2024-05-20 12:34:56,789 ERROR [main] com.example.App - failed\n"
                + "2024-05-20 12:34:56 INFO  main - started\n"
                + "12:35:01.5 WARN  pool - slow\n"
                + "12:35:02 DEBUG worker - detail\n"
                + "java.lang.IllegalStateException: boom\n"
                + "Caused by: java.lang.NullPointerException\n"
                + "\tat com.example.Foo.bar(Foo.java:10)\n"
                + "\t... 3 more\n";
        List<Set<String>> styles = styles(text, Language.LOG);

        assertRange(styles, text, "2024-05-20 12:34:56,789", "log-time");
        assertRange(styles, text, "ERROR", "log-error");
        assertRange(styles, text, "INFO", "log-info");
        assertRange(styles, text, "12:35:01.5", "log-time");
        assertRange(styles, text, "WARN", "log-warn");
        assertRange(styles, text, "12:35:02", "log-time");
        assertRange(styles, text, "DEBUG", "log-debug");
        assertRange(styles, text, "java.lang.IllegalStateException", "log-exception");
        assertRange(styles, text, "java.lang.NullPointerException", "log-exception");

        String stackLine = "\tat com.example.Foo.bar(Foo.java:10)";
        for (int i = 0; i < stackLine.length(); i++) {
            assertEquals(Set.of("log-stack"), styles.get(text.indexOf(stackLine) + i), "stack index " + i);
        }
        String moreLine = "\t... 3 more";
        for (int i = 0; i < moreLine.length(); i++) {
            assertEquals(Set.of("log-stack"), styles.get(text.indexOf(moreLine) + i), "more index " + i);
        }
    }

    @Test
    void logHighlightingDoesNotMatchWordsInsideIdentifiers() {
        String text = "INFOX something ERROR_CODE\n";
        List<Set<String>> styles = styles(text, Language.LOG);
        for (Set<String> style : styles) {
            assertFalse(style.contains("log-info"));
            assertFalse(style.contains("log-error"));
        }
    }

    @Test
    void highlightsChineseLogMessageWithoutBreakingCoverage() {
        String text = "2024-05-20 12:34:56,789 ERROR [主线程] 服务启动失败\n";
        List<Set<String>> styles = styles(text, Language.LOG);
        assertRange(styles, text, "2024-05-20 12:34:56,789", "log-time");
        assertRange(styles, text, "ERROR", "log-error");
        // 中文内容保持无样式
        int idx = text.indexOf("服务启动失败");
        for (int i = idx; i < idx + "服务启动失败".length(); i++) {
            assertTrue(styles.get(i).isEmpty(), "index " + i);
        }
    }

    @Test
    void disablesHighlightingBeyondMaximumLength() {
        int max = SyntaxHighlighter.MAX_HIGHLIGHT_LENGTH;
        assertTrue(SyntaxHighlighter.isHighlightEnabled("a".repeat(max), Language.LOG));
        assertFalse(SyntaxHighlighter.isHighlightEnabled("a".repeat(max + 1), Language.LOG));
        assertFalse(SyntaxHighlighter.isHighlightEnabled("a".repeat(10), Language.PLAIN));

        String hugeLog = "ERROR 2024-05-20 12:34:56\n".repeat(max / 20 + 1);
        assertFalse(SyntaxHighlighter.isHighlightEnabled(hugeLog, Language.LOG));
        List<HighlightSpan> spans = SyntaxHighlighter.compute(hugeLog, Language.LOG);
        assertEquals(hugeLog.length(), totalLength(spans));
        for (HighlightSpan span : spans) {
            assertTrue(span.styleClasses().isEmpty(), "超大文本应全部为纯样式");
        }

        String hugeJson = "{\"k\": [1, 2, 3]}".repeat(max / 10 + 1);
        assertFalse(SyntaxHighlighter.isHighlightEnabled(hugeJson, Language.JSON));
        List<HighlightSpan> jsonSpans = SyntaxHighlighter.compute(hugeJson, Language.JSON);
        assertEquals(hugeJson.length(), totalLength(jsonSpans));
        for (HighlightSpan span : jsonSpans) {
            assertTrue(span.styleClasses().isEmpty());
        }
    }

    private static List<Set<String>> styles(String text, Language language) {
        List<HighlightSpan> spans = SyntaxHighlighter.compute(text, language);
        assertEquals(text.length(), totalLength(spans));
        List<Set<String>> result = new ArrayList<>(text.length());
        for (HighlightSpan span : spans) {
            Set<String> style = new HashSet<>(span.styleClasses());
            for (int i = 0; i < span.length(); i++) {
                result.add(style);
            }
        }
        assertEquals(text.length(), result.size());
        return result;
    }

    private static int totalLength(List<HighlightSpan> spans) {
        int total = 0;
        for (HighlightSpan span : spans) {
            total += span.length();
        }
        return total;
    }

    private static void assertRange(List<Set<String>> styles, String text, String token, String expectedClass) {
        int index = text.indexOf(token);
        assertTrue(index >= 0, "测试文本中不应缺少片段：" + token);
        if (expectedClass == null) {
            return;
        }
        for (int i = index; i < index + token.length(); i++) {
            assertEquals(Set.of(expectedClass), styles.get(i), "片段 " + token + " 的 index " + i);
        }
    }
}
