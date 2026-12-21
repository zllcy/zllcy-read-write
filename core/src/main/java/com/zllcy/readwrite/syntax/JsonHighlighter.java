package com.zllcy.readwrite.syntax;

import java.util.List;
import java.util.regex.Pattern;

/**
 * JSON 词法高亮：区分键、字符串值、数字、字面量、标点与非法片段。
 * 允许在语法不完整（正在输入）的文本上工作，不要求 JSON 合法。
 */
final class JsonHighlighter {
    private static final Pattern NUMBER_TOKEN = Pattern.compile(
            "-?(?:0|[1-9]\\d*)(?:\\.\\d+)?(?:[eE][+-]?\\d+)?");

    private JsonHighlighter() {
    }

    static List<HighlightSpan> compute(String text) {
        SpanWriter writer = new SpanWriter();
        int n = text.length();
        int i = 0;

        while (i < n) {
            char c = text.charAt(i);
            if (isWhitespace(c) || (i == 0 && c == '﻿')) {
                i++;
                continue;
            }

            if (c == '"') {
                int start = i;
                int end = scanStringEnd(text, i);
                boolean closed = end > start + 1 && text.charAt(end - 1) == '"' && !isUnterminatedNewline(text, start, end);
                if (!closed) {
                    writer.style(start, end, "json-invalid");
                    i = end;
                    continue;
                }
                int j = end;
                while (j < n && isWhitespace(text.charAt(j))) {
                    j++;
                }
                if (j < n && text.charAt(j) == ':') {
                    writer.style(start, end, "json-key");
                } else {
                    writer.style(start, end, "json-string");
                }
                i = end;
                continue;
            }

            if (c == '{' || c == '}' || c == '[' || c == ']' || c == ':' || c == ',') {
                writer.style(i, i + 1, "json-punct");
                i++;
                continue;
            }

            if (c == '-' || (c >= '0' && c <= '9')) {
                int end = i + 1;
                while (end < n && isNumberTokenChar(text.charAt(end))) {
                    end++;
                }
                if (NUMBER_TOKEN.matcher(text.substring(i, end)).matches()) {
                    writer.style(i, end, "json-number");
                } else {
                    writer.style(i, end, "json-invalid");
                }
                i = end;
                continue;
            }

            int literalEnd = matchLiteral(text, i);
            if (literalEnd > i) {
                writer.style(i, literalEnd, "json-literal");
                i = literalEnd;
                continue;
            }

            if (isWordChar(c)) {
                int end = i + 1;
                while (end < n && isWordChar(text.charAt(end))) {
                    end++;
                }
                writer.style(i, end, "json-invalid");
                i = end;
                continue;
            }

            writer.style(i, i + 1, "json-invalid");
            i++;
        }
        return writer.finish(n);
    }

    /**
     * 从起始引号扫描到闭合引号之后；若未闭合或遇到换行，则返回到该行结束或文本末尾。
     */
    private static int scanStringEnd(String text, int start) {
        int n = text.length();
        int i = start + 1;
        while (i < n) {
            char c = text.charAt(i);
            if (c == '\\') {
                if (i + 1 >= n) {
                    return n;
                }
                i += 2;
            } else if (c == '"') {
                return i + 1;
            } else if (c == '\n' || c == '\r') {
                return i;
            } else {
                i++;
            }
        }
        return n;
    }

    private static boolean isUnterminatedNewline(String text, int start, int end) {
        if (end <= start + 1) {
            return true;
        }
        // 正常闭合的字符串末尾一定是未转义的双引号；若扫描因换行停止，末尾不是双引号
        // 排除形如 "\" 的结尾（反斜杠被转义的情况由扫描逻辑保证）
        char last = text.charAt(end - 1);
        if (last != '"') {
            return true;
        }
        // 计算结尾双引号前连续反斜杠数量，偶数才是真正闭合
        int backslashes = 0;
        int k = end - 2;
        while (k > start && text.charAt(k) == '\\') {
            backslashes++;
            k--;
        }
        return backslashes % 2 == 1;
    }

    private static int matchLiteral(String text, int i) {
        for (String literal : new String[]{"true", "false", "null"}) {
            if (text.startsWith(literal, i)) {
                int end = i + literal.length();
                if (end >= text.length() || !isWordChar(text.charAt(end))) {
                    return end;
                }
            }
        }
        return -1;
    }

    private static boolean isWhitespace(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r';
    }

    private static boolean isNumberTokenChar(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                || c == '.' || c == '+' || c == '-' || c == '_';
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }
}
