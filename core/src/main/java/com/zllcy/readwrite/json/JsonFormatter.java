package com.zllcy.readwrite.json;

import java.util.Objects;
import java.util.Optional;

/**
 * 自实现的 JSON 语法校验、格式化与压缩。
 * <p>
 * 不依赖第三方 JSON 库，完整保留原始键顺序、重复键、数字与字符串的字面写法。
 */
public final class JsonFormatter {
    /** 最大嵌套层级，防止畸形输入导致栈溢出。 */
    public static final int MAX_DEPTH = 1000;

    private JsonFormatter() {
    }

    /**
     * 以指定缩进（空格数）格式化 JSON。
     *
     * @throws JsonParseException 语法错误时抛出，包含行列位置
     */
    public static String format(String text, int indentSize) {
        if (indentSize < 1 || indentSize > 16) {
            throw new IllegalArgumentException("indentSize 必须在 1 到 16 之间");
        }
        Parser parser = new Parser(text == null ? "" : text, true, indentSize);
        return parser.parse();
    }

    /**
     * 压缩 JSON：移除所有 JSON 结构空白。
     *
     * @throws JsonParseException 语法错误时抛出
     */
    public static String minify(String text) {
        Parser parser = new Parser(text == null ? "" : text, false, 0);
        return parser.parse();
    }

    /**
     * 校验 JSON；合法时返回空，非法时返回错误详情。
     */
    public static Optional<JsonError> validateQuietly(String text) {
        try {
            new Parser(text == null ? "" : text, false, 0).parse();
            return Optional.empty();
        } catch (JsonParseException e) {
            return Optional.of(e.error());
        }
    }

    /**
     * 校验 JSON，非法时抛出异常。
     */
    public static void validate(String text) {
        new Parser(text == null ? "" : text, false, 0).parse();
    }

    private static final class Parser {
        private final String text;
        private final int length;
        private final boolean pretty;
        private final int indentSize;
        private final StringBuilder out;
        private int pos;

        Parser(String text, boolean pretty, int indentSize) {
            this.text = Objects.requireNonNull(text);
            this.length = text.length();
            this.pretty = pretty;
            this.indentSize = indentSize;
            this.out = new StringBuilder(text.length() + (pretty ? text.length() / 2 : 0));
        }

        String parse() {
            skipWhitespace();
            if (pos >= length) {
                throw errorAt(0, "JSON 内容为空");
            }
            parseValue(0);
            skipWhitespace();
            if (pos < length) {
                throw errorAt(pos, "JSON 值结束后存在多余内容 " + charDisplay(text.charAt(pos)));
            }
            return out.toString();
        }

        private void parseValue(int depth) {
            skipWhitespace();
            if (pos >= length) {
                throw errorAt(pos, "此处应为 JSON 值，但内容已结束");
            }
            char c = text.charAt(pos);
            switch (c) {
                case '{' -> parseObject(depth);
                case '[' -> parseArray(depth);
                case '"' -> {
                    int start = pos;
                    scanString();
                    out.append(text, start, pos);
                }
                case 't' -> expectWord("true");
                case 'f' -> expectWord("false");
                case 'n' -> expectWord("null");
                default -> {
                    if (c == '-' || isDigit(c)) {
                        scanNumber();
                    } else {
                        throw errorAt(pos, "此处应为 JSON 值，但遇到 " + charDisplay(c));
                    }
                }
            }
        }

        private void parseObject(int depth) {
            checkDepth(depth);
            pos++; // 跳过 '{'
            out.append('{');
            skipWhitespace();
            if (pos < length && text.charAt(pos) == '}') {
                pos++;
                out.append('}');
                return;
            }
            if (pretty) {
                out.append('\n');
            }

            int childDepth = depth + 1;
            while (true) {
                skipWhitespace();
                if (pos >= length) {
                    throw errorAt(pos, "对象未闭合，缺少右花括号 '}'");
                }
                char c = text.charAt(pos);
                if (c == '}') {
                    // 只有在上一个成员后跟了逗号才会走到这里
                    throw errorAt(pos, "对象末尾不允许多余的逗号");
                }
                if (c == ']') {
                    throw errorAt(pos, "对象中出现意外的 ']'，缺少右花括号 '}'");
                }
                appendIndent(childDepth);
                if (c != '"') {
                    throw errorAt(pos, "对象的键必须是双引号包裹的字符串，但遇到 " + charDisplay(c));
                }
                int keyStart = pos;
                scanString();
                out.append(text, keyStart, pos);

                skipWhitespace();
                if (pos >= length) {
                    throw errorAt(pos, "对象的键后缺少冒号 ':'");
                }
                if (text.charAt(pos) != ':') {
                    throw errorAt(pos, "对象的键后缺少冒号 ':'，但遇到 " + charDisplay(text.charAt(pos)));
                }
                pos++;
                out.append(pretty ? ": " : ":");

                parseValue(childDepth);

                skipWhitespace();
                if (pos >= length) {
                    throw errorAt(pos, "对象未闭合，缺少右花括号 '}'");
                }
                char sep = text.charAt(pos);
                if (sep == ',') {
                    pos++;
                    out.append(',');
                    if (pretty) {
                        out.append('\n');
                    }
                    skipWhitespace();
                    if (pos < length && text.charAt(pos) == '}') {
                        throw errorAt(pos, "对象末尾不允许多余的逗号");
                    }
                    if (pos >= length) {
                        throw errorAt(pos, "对象未闭合，缺少右花括号 '}'");
                    }
                } else if (sep == '}') {
                    pos++;
                    if (pretty) {
                        out.append('\n');
                        appendIndent(depth);
                    }
                    out.append('}');
                    return;
                } else {
                    throw errorAt(pos, "对象成员之间缺少逗号 ','（或缺少右花括号 '}'），但遇到 "
                            + charDisplay(sep));
                }
            }
        }

        private void parseArray(int depth) {
            checkDepth(depth);
            pos++; // 跳过 '['
            out.append('[');
            skipWhitespace();
            if (pos < length && text.charAt(pos) == ']') {
                pos++;
                out.append(']');
                return;
            }
            if (pretty) {
                out.append('\n');
            }

            int childDepth = depth + 1;
            while (true) {
                skipWhitespace();
                if (pos >= length) {
                    throw errorAt(pos, "数组未闭合，缺少右方括号 ']'");
                }
                char c = text.charAt(pos);
                if (c == ']') {
                    throw errorAt(pos, "数组末尾不允许多余的逗号");
                }
                if (c == '}') {
                    throw errorAt(pos, "数组中出现意外的 '}'，缺少右方括号 ']'");
                }
                appendIndent(childDepth);
                parseValue(childDepth);

                skipWhitespace();
                if (pos >= length) {
                    throw errorAt(pos, "数组未闭合，缺少右方括号 ']'");
                }
                char sep = text.charAt(pos);
                if (sep == ',') {
                    pos++;
                    out.append(',');
                    if (pretty) {
                        out.append('\n');
                    }
                    skipWhitespace();
                    if (pos < length && text.charAt(pos) == ']') {
                        throw errorAt(pos, "数组末尾不允许多余的逗号");
                    }
                    if (pos >= length) {
                        throw errorAt(pos, "数组未闭合，缺少右方括号 ']'");
                    }
                } else if (sep == ']') {
                    pos++;
                    if (pretty) {
                        out.append('\n');
                        appendIndent(depth);
                    }
                    out.append(']');
                    return;
                } else {
                    throw errorAt(pos, "数组元素之间缺少逗号 ','（或缺少右方括号 ']'），但遇到 "
                            + charDisplay(sep));
                }
            }
        }

        private void checkDepth(int depth) {
            if (depth >= MAX_DEPTH) {
                throw errorAt(pos, "JSON 嵌套层级过深（最多 " + MAX_DEPTH + " 层）");
            }
        }

        private void scanString() {
            int start = pos;
            pos++; // 跳过起始双引号
            while (pos < length) {
                char c = text.charAt(pos);
                if (c == '"') {
                    pos++;
                    return;
                }
                if (c == '\\') {
                    pos++;
                    if (pos >= length) {
                        throw errorAt(start, "字符串未闭合（缺少结束的双引号）");
                    }
                    char esc = text.charAt(pos);
                    switch (esc) {
                        case '"', '\\', '/', 'b', 'f', 'n', 'r', 't' -> pos++;
                        case 'u' -> {
                            for (int i = 1; i <= 4; i++) {
                                int idx = pos + i;
                                if (idx >= length || !isHexDigit(text.charAt(idx))) {
                                    throw errorAt(idx < length ? idx : length - 1,
                                            "无效的 Unicode 转义序列，\\u 后需要 4 位十六进制数");
                                }
                            }
                            pos += 5;
                        }
                        default -> throw errorAt(pos, "无效的转义序列 \\" + esc);
                    }
                } else if (c < 0x20) {
                    throw errorAt(pos, "字符串中不允许直接出现未转义的控制字符（如换行或制表符）");
                } else {
                    pos++;
                }
            }
            throw errorAt(start, "字符串未闭合（缺少结束的双引号）");
        }

        private void scanNumber() {
            int start = pos;
            if (text.charAt(pos) == '-') {
                pos++;
                if (pos >= length) {
                    throw errorAt(pos, "数字格式无效：负号后缺少数字");
                }
            }
            char c = text.charAt(pos);
            if (c == '0') {
                pos++;
                if (pos < length && isDigit(text.charAt(pos))) {
                    throw errorAt(pos, "数字格式无效：不允许前导零");
                }
            } else if (c >= '1' && c <= '9') {
                pos++;
                while (pos < length && isDigit(text.charAt(pos))) {
                    pos++;
                }
            } else {
                throw errorAt(pos, "数字格式无效：此处应为数字");
            }

            if (pos < length && text.charAt(pos) == '.') {
                pos++;
                int fracStart = pos;
                while (pos < length && isDigit(text.charAt(pos))) {
                    pos++;
                }
                if (pos == fracStart) {
                    throw errorAt(pos, "数字格式无效：小数点后缺少数字");
                }
            }

            if (pos < length && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                pos++;
                if (pos < length && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                    pos++;
                }
                int expStart = pos;
                while (pos < length && isDigit(text.charAt(pos))) {
                    pos++;
                }
                if (pos == expStart) {
                    throw errorAt(pos, "数字格式无效：指数部分缺少数字");
                }
            }
            out.append(text, start, pos);
        }

        private void expectWord(String word) {
            if (text.startsWith(word, pos)) {
                pos += word.length();
                out.append(word);
                return;
            }
            // 尽量给出更有帮助的错误位置：找到这个词的结尾
            int end = pos;
            while (end < length && Character.isLetter(text.charAt(end))) {
                end++;
            }
            String found = end > pos ? text.substring(pos, end) : String.valueOf(text.charAt(pos));
            throw errorAt(pos, "无效的字面量 '" + found + "'，此处应为 true、false 或 null");
        }

        private void skipWhitespace() {
            while (pos < length) {
                char c = text.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else if (pos == 0 && c == '﻿') {
                    pos++; // 容忍开头的 BOM 字符
                } else {
                    break;
                }
            }
        }

        private void appendIndent(int depth) {
            if (!pretty) {
                return;
            }
            int spaces = depth * indentSize;
            for (int i = 0; i < spaces; i++) {
                out.append(' ');
            }
        }

        private JsonParseException errorAt(int offset, String message) {
            int safeOffset = Math.max(0, Math.min(offset, length));
            int line = 1;
            int column = 1;
            for (int i = 0; i < safeOffset; i++) {
                if (text.charAt(i) == '\n') {
                    line++;
                    column = 1;
                } else {
                    column++;
                }
            }
            return new JsonParseException(new JsonError(line, column, safeOffset, message));
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private static boolean isHexDigit(char c) {
            return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
        }

        private static String charDisplay(char c) {
            if (c >= 0x20 && c != 0x7F) {
                return "'" + c + "'";
            }
            return String.format("U+%04X", (int) c);
        }
    }
}
