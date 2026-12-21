package com.zllcy.readwrite.syntax;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Markdown 源码高亮：标题、围栏代码块、引用、列表标记、强调、行内代码、链接、分隔线等。
 * 不要求 Markdown 严格合法，正在输入的不完整标记按普通文本处理。
 */
final class MarkdownHighlighter {
    private static final Pattern FENCE_OPEN = Pattern.compile("^ {0,3}(`{3,}|~{3,})(.*)$");
    private static final Pattern ATX_HEADING = Pattern.compile("^( {0,3})(#{1,6})(?:[ \\t]+(.*))?$");
    private static final Pattern THEMATIC_BREAK = Pattern.compile(
            "^ {0,3}(?:(?:-[ \\t]*){3,}|(?:\\*[ \\t]*){3,}|(?:_[ \\t]*){3,})$");
    private static final Pattern LIST_MARKER = Pattern.compile(
            "^( *)([-+*]|\\d{1,9}[.)])([ \\t]+)(\\[[ xX]\\][ \\t]+)?(.*)$");
    private static final Pattern TABLE_SEPARATOR = Pattern.compile(
            "^ {0,3}\\|?[ \\t]*:?-{3,}:?[ \\t]*(\\|[ \\t]*:?-{3,}:?[ \\t]*)*\\|?$");
    private static final Pattern AUTOLINK = Pattern.compile(
            "<(?:[A-Za-z][A-Za-z0-9+.-]{1,31}:[^\\s<>]+|[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})>");
    private static final Pattern HTML_TAG = Pattern.compile(
            "</?[A-Za-z][A-Za-z0-9-]*(?:\\s+[^<>]*)?/?>|<!--.*?-->");

    private MarkdownHighlighter() {
    }

    static List<HighlightSpan> compute(String text) {
        SpanWriter writer = new SpanWriter();
        int n = text.length();
        int lineStart = 0;
        char fenceChar = 0;
        int fenceLength = 0;

        while (lineStart <= n) {
            int lineEnd = text.indexOf('\n', lineStart);
            if (lineEnd < 0) {
                lineEnd = n;
            }
            int contentStart = lineStart;
            if (contentStart == 0 && contentStart < lineEnd && text.charAt(contentStart) == '\uFEFF') {
                contentStart++;
            }
            String line = text.substring(contentStart, lineEnd);

            if (fenceChar != 0) {
                if (isClosingFence(line, fenceChar, fenceLength)) {
                    styleLine(writer, contentStart, lineEnd, "md-code-fence");
                    fenceChar = 0;
                    fenceLength = 0;
                } else {
                    styleLine(writer, contentStart, lineEnd, "md-code");
                }
            } else {
                Matcher fence = FENCE_OPEN.matcher(line);
                if (fence.matches() && !(fence.group(1).charAt(0) == '`' && fence.group(2).contains("`"))) {
                    styleLine(writer, contentStart, lineEnd, "md-code-fence");
                    fenceChar = fence.group(1).charAt(0);
                    fenceLength = fence.group(1).length();
                } else {
                    highlightLine(writer, text, contentStart, lineEnd, line);
                }
            }

            if (lineEnd >= n) {
                break;
            }
            lineStart = lineEnd + 1;
        }
        return writer.finish(n);
    }

    private static void styleLine(SpanWriter writer, int start, int end, String... classes) {
        if (end > start) {
            writer.style(start, end, classes);
        }
    }

    private static void highlightLine(SpanWriter writer, String text, int lineStart, int lineEnd, String line) {
        if (line.isEmpty()) {
            return;
        }

        if (THEMATIC_BREAK.matcher(line).matches()) {
            styleLine(writer, lineStart, lineEnd, "md-hr");
            return;
        }

        Matcher heading = ATX_HEADING.matcher(line);
        if (heading.matches()) {
            int markerStart = lineStart + heading.start(2);
            int markerEnd = lineStart + heading.end(2);
            String levelClass = "md-h" + heading.group(2).length();
            writer.style(markerStart, markerEnd, "md-heading", levelClass, "md-heading-marker");
            if (markerEnd < lineEnd) {
                writer.style(markerEnd, lineEnd, "md-heading", levelClass);
            }
            return;
        }

        int quoteEnd = blockquotePrefixEnd(line);
        if (quoteEnd > 0) {
            writer.style(lineStart, lineStart + quoteEnd, "md-quote-marker");
            if (lineStart + quoteEnd < lineEnd) {
                writer.style(lineStart + quoteEnd, lineEnd, "md-quote");
            }
            return;
        }

        if (line.indexOf('|') >= 0 && TABLE_SEPARATOR.matcher(line).matches()) {
            styleLine(writer, lineStart, lineEnd, "md-table-sep");
            return;
        }

        Matcher list = LIST_MARKER.matcher(line);
        if (list.matches()) {
            int markerStart = lineStart + list.start(2);
            int markerTokenEnd = lineStart + list.end(3);
            // 列表项标记连同后面的空格一起着色；任务列表的复选框使用单独样式。
            writer.style(markerStart, markerTokenEnd, "md-list-marker");
            int contentStart;
            if (list.group(4) != null) {
                int boxStart = lineStart + list.start(4);
                writer.style(boxStart, boxStart + 3, "md-task-marker");
                int checkboxSpacesEnd = lineStart + list.end(4);
                writer.style(boxStart + 3, checkboxSpacesEnd, "md-list-marker");
                contentStart = checkboxSpacesEnd;
            } else {
                contentStart = markerTokenEnd;
            }
            if (contentStart < lineEnd) {
                highlightInline(writer, text, contentStart, lineEnd);
            }
            return;
        }

        highlightInline(writer, text, lineStart, lineEnd);
    }

    private static int blockquotePrefixEnd(String line) {
        int i = 0;
        int n = line.length();
        int limit = Math.min(3, n);
        while (i < limit && line.charAt(i) == ' ') {
            i++;
        }
        int end = -1;
        while (i < n && line.charAt(i) == '>') {
            i++;
            if (i < n && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) {
                i++;
            }
            end = i;
            int probe = i;
            while (probe < n && probe < i + 3 && line.charAt(probe) == ' ') {
                probe++;
            }
            if (probe < n && line.charAt(probe) == '>') {
                i = probe;
            } else {
                break;
            }
        }
        return end;
    }

    private static boolean isClosingFence(String line, char fenceChar, int fenceLength) {
        int i = 0;
        int n = line.length();
        while (i < n && i < 3 && line.charAt(i) == ' ') {
            i++;
        }
        int count = 0;
        while (i < n && line.charAt(i) == fenceChar) {
            count++;
            i++;
        }
        if (count < fenceLength) {
            return false;
        }
        while (i < n) {
            char c = line.charAt(i++);
            if (c != ' ' && c != '\t') {
                return false;
            }
        }
        return true;
    }

    /**
     * 扫描一行中的行内标记；未命中的字符保持普通样式（由 SpanWriter 自动补齐）。
     */
    private static void highlightInline(SpanWriter writer, String text, int start, int end) {
        int i = start;
        while (i < end) {
            char c = text.charAt(i);

            if (c == '\\' && i + 1 < end && isAsciiPunctuation(text.charAt(i + 1))) {
                writer.style(i, i + 2, "md-escape");
                i += 2;
                continue;
            }

            if (c == '`') {
                int runEnd = runEnd(text, i, end, '`');
                int runLength = runEnd - i;
                int close = findExactRun(text, runEnd, end, '`', runLength);
                if (close >= 0) {
                    writer.style(i, close + runLength, "md-inline-code");
                    i = close + runLength;
                } else {
                    i = runEnd;
                }
                continue;
            }

            if (c == '!' && i + 1 < end && text.charAt(i + 1) == '[') {
                int tokenEnd = linkEnd(text, i + 1, end);
                if (tokenEnd > 0) {
                    writer.style(i, tokenEnd, "md-image");
                    i = tokenEnd;
                    continue;
                }
            }
            if (c == '[') {
                int tokenEnd = linkEnd(text, i, end);
                if (tokenEnd > 0) {
                    writer.style(i, tokenEnd, "md-link");
                    i = tokenEnd;
                    continue;
                }
            }

            if (c == '<') {
                int tokenEnd = matchEnd(AUTOLINK, text, i, end);
                if (tokenEnd > 0) {
                    writer.style(i, tokenEnd, "md-link");
                    i = tokenEnd;
                    continue;
                }
                tokenEnd = matchEnd(HTML_TAG, text, i, end);
                if (tokenEnd > 0) {
                    writer.style(i, tokenEnd, "md-html");
                    i = tokenEnd;
                    continue;
                }
            }

            if (c == '~' && i + 1 < end && text.charAt(i + 1) == '~') {
                int close = text.indexOf("~~", i + 2);
                if (close >= 0 && close < end && close > i + 2) {
                    writer.style(i, close + 2, "md-strike");
                    i = close + 2;
                    continue;
                }
            }

            if (c == '*' || c == '_') {
                EmphasisSpan span = matchEmphasis(text, i, end, c);
                if (span != null) {
                    if (span.strong && span.italic) {
                        writer.style(i, span.end, "md-bold", "md-italic");
                    } else if (span.strong) {
                        writer.style(i, span.end, "md-bold");
                    } else {
                        writer.style(i, span.end, "md-italic");
                    }
                    i = span.end;
                    continue;
                }
                // 未闭合的强调标记整段跳过，避免把 ** 错误拆成两个单星号。
                int run = runEnd(text, i, end, c) - i;
                i += run > 1 ? run : 1;
                continue;
            }

            if ((c == 'h' || c == 'w') && startsWithUrl(text, i, end)) {
                int tokenEnd = i;
                while (tokenEnd < end && isUrlChar(text.charAt(tokenEnd))) {
                    tokenEnd++;
                }
                // 去掉句末的标点，避免把整句都当作链接。
                while (tokenEnd > i && isTrailingUrlPunctuation(text.charAt(tokenEnd - 1))) {
                    tokenEnd--;
                }
                writer.style(i, tokenEnd, "md-link");
                i = tokenEnd;
                continue;
            }

            i++;
        }
    }

    private static EmphasisSpan matchEmphasis(String text, int start, int end, char marker) {
        if (marker == '_' && start > 0) {
            char before = text.charAt(start - 1);
            if (Character.isLetterOrDigit(before)) {
                return null;
            }
        }
        int run = runEnd(text, start, end, marker) - start;
        if (run >= 3) {
            int close = findExactRun(text, start + 3, end, marker, 3);
            if (close >= 0 && close > start + 3) {
                return new EmphasisSpan(close + 3, true, true);
            }
        }
        if (run >= 2) {
            int close = findExactRun(text, start + 2, end, marker, 2);
            if (close >= 0 && close > start + 2) {
                return new EmphasisSpan(close + 2, true, false);
            }
        }
        if (run != 3) {
            // 单个 * 或 _：开头后不能紧跟空白，结尾前不能是空白。
            if (start + 1 < end && !Character.isWhitespace(text.charAt(start + 1))) {
                int close = findSingleMarker(text, start + 1, end, marker);
                if (close > start + 1) {
                    return new EmphasisSpan(close + 1, false, true);
                }
            }
        }
        return null;
    }

    private static int findSingleMarker(String text, int from, int end, char marker) {
        for (int i = from; i < end; i++) {
            if (text.charAt(i) == marker && !isEscaped(text, i)) {
                boolean nextSame = i + 1 < end && text.charAt(i + 1) == marker;
                boolean prevSame = i > from && text.charAt(i - 1) == marker;
                if (!nextSame && !prevSame) {
                    if (marker == '_' && i + 1 < end && Character.isLetterOrDigit(text.charAt(i + 1))) {
                        continue;
                    }
                    return i;
                }
            }
        }
        return -1;
    }

    private static int linkEnd(String text, int bracketStart, int end) {
        int depth = 0;
        int closeBracket = -1;
        for (int i = bracketStart; i < end; i++) {
            char c = text.charAt(i);
            if (c == '\\') {
                i++;
                continue;
            }
            if (c == '[') {
                depth++;
            } else if (c == ']') {
                depth--;
                if (depth == 0) {
                    closeBracket = i;
                    break;
                }
            }
        }
        if (closeBracket < 0 || closeBracket + 1 >= end || text.charAt(closeBracket + 1) != '(') {
            return -1;
        }
        int parenDepth = 0;
        for (int i = closeBracket + 1; i < end; i++) {
            char c = text.charAt(i);
            if (c == '\\') {
                i++;
                continue;
            }
            if (c == '(') {
                parenDepth++;
            } else if (c == ')') {
                parenDepth--;
                if (parenDepth == 0) {
                    return i + 1;
                }
            }
        }
        return -1;
    }

    private static int matchEnd(Pattern pattern, String text, int start, int end) {
        Matcher matcher = pattern.matcher(text);
        matcher.region(start, end);
        return matcher.lookingAt() ? matcher.end() : -1;
    }

    private static int findExactRun(String text, int from, int end, char marker, int length) {
        for (int i = from; i + length <= end; i++) {
            if (text.charAt(i) == marker && !isEscaped(text, i)) {
                boolean beforeSame = i > from && text.charAt(i - 1) == marker;
                boolean afterSame = i + length < end && text.charAt(i + length) == marker;
                if (!beforeSame && !afterSame) {
                    boolean all = true;
                    for (int k = 1; k < length; k++) {
                        if (text.charAt(i + k) != marker) {
                            all = false;
                            break;
                        }
                    }
                    if (all) {
                        return i;
                    }
                }
            }
        }
        return -1;
    }

    private static int runEnd(String text, int start, int end, char marker) {
        int i = start;
        while (i < end && text.charAt(i) == marker) {
            i++;
        }
        return i;
    }

    private static boolean startsWithUrl(String text, int index, int end) {
        if (index > 0) {
            char before = text.charAt(index - 1);
            if (Character.isLetterOrDigit(before) || before == '_' || before == '/') {
                return false;
            }
        }
        return text.startsWith("http://", index) || text.startsWith("https://", index)
                || text.startsWith("www.", index);
    }

    private static boolean isUrlChar(char c) {
        if (c <= 32 || c >= 127) {
            return false;
        }
        return c != '<' && c != '>' && c != '"' && c != '\'' && c != '`' && c != '\\'
                && c != ')' && c != ']';
    }

    private static boolean isTrailingUrlPunctuation(char c) {
        return c == '.' || c == ',' || c == ';' || c == ':' || c == '!' || c == '?' || c == '"' || c == '\'';
    }

    private static boolean isEscaped(String text, int index) {
        int backslashes = 0;
        for (int i = index - 1; i >= 0 && text.charAt(i) == '\\'; i--) {
            backslashes++;
        }
        return (backslashes & 1) == 1;
    }

    private record EmphasisSpan(int end, boolean strong, boolean italic) {
    }

    private static boolean isAsciiPunctuation(char c) {
        return (c >= '!' && c <= '/') || (c >= ':' && c <= '@')
                || (c >= '[' && c <= '`') || (c >= '{' && c <= '~');
    }
}
