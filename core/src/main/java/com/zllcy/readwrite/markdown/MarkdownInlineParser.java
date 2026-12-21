package com.zllcy.readwrite.markdown;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Markdown 行内标记解析：转义、行内代码、强调、删除线、链接 / 图片、自动链接与换行。
 */
final class MarkdownInlineParser {
    private static final Pattern AUTOLINK = Pattern.compile(
            "<(?:([A-Za-z][A-Za-z0-9+.-]{1,31}:[^\\s<>]+)|([A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}))>");

    private MarkdownInlineParser() {
    }

    static List<MarkdownInline> parse(String text, int depth) {
        List<MarkdownInline> out = new ArrayList<>();
        if (depth > 16) {
            addText(out, text);
            return out;
        }
        StringBuilder buffer = new StringBuilder();
        int i = 0;
        int n = text.length();
        while (i < n) {
            char c = text.charAt(i);

            if (c == '\n') {
                // 段落内换行前的行尾空格不保留；两个以上空格或行尾反斜杠表示硬换行。
                while (buffer.length() > 0 && buffer.charAt(buffer.length() - 1) == ' ') {
                    buffer.setLength(buffer.length() - 1);
                }
                flush(out, buffer);
                boolean hard = false;
                int trailingSpaces = 0;
                int k = i - 1;
                while (k >= 0 && text.charAt(k) == ' ') {
                    trailingSpaces++;
                    k--;
                }
                if (trailingSpaces >= 2) {
                    hard = true;
                }
                if (k >= 0 && text.charAt(k) == '\\' && trailingSpaces == 0 && !isEscaped(text, k)) {
                    // 反斜杠位于行尾时表示硬换行，去掉已写入的反斜杠。
                    removeTrailingBackslash(out);
                    hard = true;
                }
                out.add(hard ? new MarkdownInline.LineBreak() : new MarkdownInline.Text(" "));
                i++;
                while (i < n && (text.charAt(i) == ' ' || text.charAt(i) == '\t')) {
                    i++;
                }
                continue;
            }

            if (c == '\\' && i + 1 < n && isAsciiPunctuation(text.charAt(i + 1))) {
                buffer.append(text.charAt(i + 1));
                i += 2;
                continue;
            }

            if (c == '`') {
                int runEnd = i;
                while (runEnd < n && text.charAt(runEnd) == '`') {
                    runEnd++;
                }
                int runLength = runEnd - i;
                int close = findExactBacktickRun(text, runEnd, runLength);
                if (close >= 0) {
                    flush(out, buffer);
                    String code = text.substring(runEnd, close).replace('\n', ' ');
                    if (code.length() >= 2 && code.startsWith(" ") && code.endsWith(" ")
                            && !isAllSpaces(code)) {
                        code = code.substring(1, code.length() - 1);
                    }
                    out.add(new MarkdownInline.Code(code));
                    i = close + runLength;
                } else {
                    buffer.append(text, i, runEnd);
                    i = runEnd;
                }
                continue;
            }

            if ((c == '[' || (c == '!' && i + 1 < n && text.charAt(i + 1) == '['))) {
                boolean image = c == '!';
                int bracketStart = image ? i + 1 : i;
                int closeBracket = findMatching(text, bracketStart, '[', ']');
                if (closeBracket > bracketStart && closeBracket + 1 < n && text.charAt(closeBracket + 1) == '(') {
                    int closeParen = findMatching(text, closeBracket + 1, '(', ')');
                    if (closeParen > closeBracket + 1) {
                        flush(out, buffer);
                        String label = text.substring(bracketStart + 1, closeBracket);
                        String destination = parseDestination(text.substring(closeBracket + 2, closeParen));
                        out.add(new MarkdownInline.Link(parse(label, depth + 1), destination, image));
                        i = closeParen + 1;
                        continue;
                    }
                }
                buffer.append(c);
                i++;
                continue;
            }

            if (c == '<') {
                Matcher matcher = AUTOLINK.matcher(text);
                matcher.region(i, n);
                if (matcher.lookingAt()) {
                    flush(out, buffer);
                    String url = matcher.group(1);
                    String email = matcher.group(2);
                    String target = url != null ? url : "mailto:" + email;
                    String label = url != null ? url : email;
                    out.add(new MarkdownInline.Link(List.of(new MarkdownInline.Text(label)), target, false));
                    i = matcher.end();
                    continue;
                }
            }

            if (c == '~' && i + 1 < n && text.charAt(i + 1) == '~') {
                int close = text.indexOf("~~", i + 2);
                if (close > i + 2 && !isEscaped(text, close)) {
                    String inner = text.substring(i + 2, close);
                    if (!inner.trim().isEmpty()) {
                        flush(out, buffer);
                        out.add(new MarkdownInline.Strikethrough(parse(inner, depth + 1)));
                        i = close + 2;
                        continue;
                    }
                }
            }

            if (c == '*' || c == '_') {
                EmphasisMatch match = matchEmphasis(text, i, c, depth);
                if (match != null) {
                    flush(out, buffer);
                    out.add(new MarkdownInline.Emphasis(match.strong, match.italic,
                            parse(text.substring(match.innerStart, match.innerEnd), depth + 1)));
                    i = match.end;
                    continue;
                }
            }

            buffer.append(c);
            i++;
        }
        flush(out, buffer);
        return out;
    }

    private static EmphasisMatch matchEmphasis(String text, int start, char marker, int depth) {
        if (depth > 16) {
            return null;
        }
        int n = text.length();
        if (start > 0 && marker == '_') {
            char before = text.charAt(start - 1);
            if (Character.isLetterOrDigit(before)) {
                return null;
            }
        }
        if (start + 1 < n && text.charAt(start + 1) == marker) {
            boolean triple = start + 2 < n && text.charAt(start + 2) == marker;
            if (triple) {
                int close = findExactRun(text, start + 3, marker, 3);
                if (close > start + 3) {
                    return new EmphasisMatch(close + 3, start + 3, close, true, true);
                }
            }
            int close = findExactRun(text, start + 2, marker, 2);
            if (close > start + 2) {
                return new EmphasisMatch(close + 2, start + 2, close, true, false);
            }
            if (triple) {
                int closeTriple = findExactRun(text, start + 3, marker, 3);
                if (closeTriple > start + 3) {
                    return new EmphasisMatch(closeTriple + 3, start + 3, closeTriple, true, true);
                }
            }
            return null;
        }
        if (start + 1 >= n || Character.isWhitespace(text.charAt(start + 1))) {
            return null;
        }
        int close = findSingleMarker(text, start + 1, marker);
        if (close > start + 1) {
            return new EmphasisMatch(close + 1, start + 1, close, false, true);
        }
        return null;
    }

    private static int findExactRun(String text, int from, char marker, int length) {
        int n = text.length();
        for (int i = from; i + length <= n; i++) {
            if (text.charAt(i) != marker || isEscaped(text, i)) {
                continue;
            }
            boolean all = true;
            for (int k = 1; k < length; k++) {
                if (text.charAt(i + k) != marker) {
                    all = false;
                    break;
                }
            }
            if (!all) {
                continue;
            }
            boolean prevSame = i > 0 && text.charAt(i - 1) == marker;
            boolean nextSame = i + length < n && text.charAt(i + length) == marker;
            if (!prevSame && !nextSame) {
                if (marker == '_' && i + length < n && Character.isLetterOrDigit(text.charAt(i + length))) {
                    continue;
                }
                return i;
            }
        }
        return -1;
    }

    private static int findSingleMarker(String text, int from, char marker) {
        int n = text.length();
        for (int i = from; i < n; i++) {
            if (text.charAt(i) != marker || isEscaped(text, i)) {
                continue;
            }
            boolean nextSame = i + 1 < n && text.charAt(i + 1) == marker;
            boolean prevSame = i > from && text.charAt(i - 1) == marker;
            if (nextSame || prevSame) {
                continue;
            }
            if (marker == '_' && i + 1 < n && Character.isLetterOrDigit(text.charAt(i + 1))) {
                continue;
            }
            if (i > from && Character.isWhitespace(text.charAt(i - 1))) {
                continue;
            }
            return i;
        }
        return -1;
    }

    private static int findExactBacktickRun(String text, int from, int length) {
        int n = text.length();
        for (int i = from; i + length <= n; i++) {
            if (text.charAt(i) != '`') {
                continue;
            }
            int runEnd = i;
            while (runEnd < n && text.charAt(runEnd) == '`') {
                runEnd++;
            }
            if (runEnd - i == length) {
                return i;
            }
            i = runEnd - 1;
        }
        return -1;
    }

    private static int findMatching(String text, int start, char open, char close) {
        int depth = 0;
        int n = text.length();
        for (int i = start; i < n; i++) {
            char c = text.charAt(i);
            if (c == '\\') {
                i++;
                continue;
            }
            if (c == open) {
                depth++;
            } else if (c == close) {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static String parseDestination(String raw) {
        String value = raw.trim();
        if (value.startsWith("<")) {
            int end = value.indexOf('>');
            if (end > 0) {
                return value.substring(1, end);
            }
        }
        int space = -1;
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                space = i;
                break;
            }
        }
        String url = space >= 0 ? value.substring(0, space) : value;
        return unescape(url);
    }

    private static String unescape(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length() && isAsciiPunctuation(value.charAt(i + 1))) {
                sb.append(value.charAt(++i));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static void flush(List<MarkdownInline> out, StringBuilder buffer) {
        if (buffer.length() > 0) {
            addText(out, buffer.toString());
            buffer.setLength(0);
        }
    }

    private static void addText(List<MarkdownInline> out, String text) {
        if (text.isEmpty()) {
            return;
        }
        if (!out.isEmpty() && out.get(out.size() - 1) instanceof MarkdownInline.Text previous) {
            out.set(out.size() - 1, new MarkdownInline.Text(previous.text() + text));
        } else {
            out.add(new MarkdownInline.Text(text));
        }
    }

    private static void removeTrailingBackslash(List<MarkdownInline> out) {
        if (out.isEmpty()) {
            return;
        }
        MarkdownInline last = out.get(out.size() - 1);
        if (last instanceof MarkdownInline.Text text && text.text().endsWith("\\")) {
            String value = text.text();
            String trimmed = value.substring(0, value.length() - 1);
            if (trimmed.isEmpty()) {
                out.remove(out.size() - 1);
            } else {
                out.set(out.size() - 1, new MarkdownInline.Text(trimmed));
            }
        }
    }

    private static boolean isAllSpaces(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) != ' ') {
                return false;
            }
        }
        return true;
    }

    private static boolean isEscaped(String text, int index) {
        int backslashes = 0;
        for (int i = index - 1; i >= 0 && text.charAt(i) == '\\'; i--) {
            backslashes++;
        }
        return (backslashes & 1) == 1;
    }

    private static boolean isAsciiPunctuation(char c) {
        return (c >= '!' && c <= '/') || (c >= ':' && c <= '@')
                || (c >= '[' && c <= '`') || (c >= '{' && c <= '~');
    }

    private record EmphasisMatch(int end, int innerStart, int innerEnd, boolean strong, boolean italic) {
    }
}
