package com.zllcy.readwrite.syntax;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 日志高亮：时间戳、日志级别、异常类名与堆栈行。
 */
final class LogHighlighter {
    private static final Pattern TIMESTAMP = Pattern.compile(
            "(?<!\\d)(?:\\d{4}[-/]\\d{2}[-/]\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}(?:[.,]\\d{1,9})?(?:Z|[+-]\\d{2}:?\\d{2})?"
                    + "|\\d{2}:\\d{2}:\\d{2}(?:[.,]\\d{1,9})?)(?!\\d)");

    private static final Pattern LEVEL = Pattern.compile(
            "\\b(TRACE|DEBUG|INFO|NOTICE|WARN|WARNING|ERROR|ERR|FATAL|CRITICAL|SEVERE)\\b");

    private static final Pattern EXCEPTION = Pattern.compile(
            "\\b(?:[A-Za-z_$][\\w$]*\\.)*[A-Z][A-Za-z0-9_$]*(?:Exception|Error|Throwable)\\b");

    private static final Pattern STACK_LINE = Pattern.compile(
            "^\\s+at\\s+[\\w$.<>]+.*$|^\\s*\\.\\.\\.\\s+\\d+\\s+more\\s*$");

    private LogHighlighter() {
    }

    static List<HighlightSpan> compute(String text) {
        SpanWriter writer = new SpanWriter();
        int n = text.length();
        int lineStart = 0;

        while (lineStart <= n) {
            int lineEnd = text.indexOf('\n', lineStart);
            if (lineEnd < 0) {
                lineEnd = n;
            }
            if (lineEnd > lineStart) {
                highlightLine(writer, text.substring(lineStart, lineEnd), lineStart);
            }
            if (lineEnd >= n) {
                break;
            }
            lineStart = lineEnd + 1;
        }
        return writer.finish(n);
    }

    private static void highlightLine(SpanWriter writer, String line, int lineStart) {
        int lineEnd = lineStart + line.length();

        if (STACK_LINE.matcher(line).matches()) {
            writer.style(lineStart, lineEnd, "log-stack");
            return;
        }

        List<Range> ranges = new ArrayList<>();
        collect(ranges, LEVEL, line, lineStart, 3, true);
        collect(ranges, EXCEPTION, line, lineStart, 2, false);
        collect(ranges, TIMESTAMP, line, lineStart, 1, false);

        ranges.sort(Comparator.comparingInt(Range::start).thenComparing(Comparator.comparingInt(Range::priority).reversed()));

        int cursor = lineStart;
        for (Range r : ranges) {
            if (r.start < cursor) {
                continue;
            }
            writer.style(r.start, r.end, r.styleClass);
            cursor = r.end;
        }
    }

    private static void collect(List<Range> ranges, Pattern pattern, String line, int offset,
                                int priority, boolean levelPattern) {
        Matcher matcher = pattern.matcher(line);
        while (matcher.find()) {
            if (matcher.end() <= matcher.start()) {
                continue;
            }
            String styleClass = levelPattern ? levelClass(matcher.group(1)) : styleClassFor(pattern);
            ranges.add(new Range(offset + matcher.start(), offset + matcher.end(), priority, styleClass));
        }
    }

    private static String styleClassFor(Pattern pattern) {
        if (pattern == EXCEPTION) {
            return "log-exception";
        }
        if (pattern == TIMESTAMP) {
            return "log-time";
        }
        return "log-info";
    }

    private static String levelClass(String level) {
        return switch (level) {
            case "ERROR", "ERR", "FATAL", "CRITICAL", "SEVERE" -> "log-error";
            case "WARN", "WARNING" -> "log-warn";
            case "INFO", "NOTICE" -> "log-info";
            case "DEBUG", "TRACE" -> "log-debug";
            default -> "log-info";
        };
    }

    private record Range(int start, int end, int priority, String styleClass) {
    }
}
