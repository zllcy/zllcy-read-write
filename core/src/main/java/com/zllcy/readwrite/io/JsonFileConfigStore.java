package com.zllcy.readwrite.io;

import com.zllcy.readwrite.config.AppDataPaths;
import com.zllcy.readwrite.util.TextUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 基于单个 JSON 文件的设置存储（桌面端默认位于 {@code ~/.zllcy-read-write/config.json}）。
 * <p>
 * 文件内容为扁平 JSON 对象，键与 {@link AppConfig} 使用的一致；布尔值、数字按原类型写出，
 * 其余值写成字符串，便于直接查看和手动修改。每次修改后立即以“临时文件 + 原子替换”方式落盘。
 */
public final class JsonFileConfigStore implements ConfigStore {

    private final Path file;
    private final Map<String, String> values = new LinkedHashMap<>();
    private final Object lock = new Object();

    public JsonFileConfigStore(Path file) {
        this.file = Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
        load();
    }

    public JsonFileConfigStore(AppDataPaths paths) {
        this(Objects.requireNonNull(paths, "paths").configFile());
    }

    public Path file() {
        return file;
    }

    @Override
    public String get(String key, String defaultValue) {
        synchronized (lock) {
            return values.getOrDefault(key, defaultValue);
        }
    }

    @Override
    public void put(String key, String value) {
        if (key == null) {
            return;
        }
        synchronized (lock) {
            values.put(key, value == null ? "" : value);
            save();
        }
    }

    @Override
    public void remove(String key) {
        if (key == null) {
            return;
        }
        synchronized (lock) {
            if (values.remove(key) != null) {
                save();
            }
        }
    }

    @Override
    public void flush() {
        synchronized (lock) {
            save();
        }
    }

    private void load() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            byte[] bytes = Files.readAllBytes(file);
            String text = new String(bytes, StandardCharsets.UTF_8);
            if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
                text = text.substring(1);
            }
            Map<String, String> parsed = parseObject(text);
            synchronized (lock) {
                values.clear();
                values.putAll(parsed);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("无法读取设置文件 " + file + "，将使用默认设置：" + e.getMessage());
        }
    }

    private void save() {
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = file.resolveSibling(file.getFileName().toString() + ".tmp");
            byte[] bytes = toJson(values).getBytes(StandardCharsets.UTF_8);
            Files.write(temp, bytes);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            System.err.println("无法保存设置文件 " + file + "：" + e.getMessage());
        }
    }

    private static String toJson(Map<String, String> values) {
        StringBuilder out = new StringBuilder();
        out.append("{\n");
        int index = 0;
        int size = values.size();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            out.append("  ");
            appendString(out, entry.getKey());
            out.append(": ");
            appendValue(out, entry.getValue());
            if (++index < size) {
                out.append(',');
            }
            out.append('\n');
        }
        out.append("}\n");
        return out.toString();
    }

    private static void appendValue(StringBuilder out, String value) {
        if (value == null) {
            out.append("null");
        } else if ("true".equals(value) || "false".equals(value)) {
            out.append(value);
        } else if (isJsonNumber(value)) {
            out.append(value);
        } else {
            appendString(out, value);
        }
    }

    private static void appendString(StringBuilder out, String value) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append("\\u");
                        appendHex4(out, c);
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    private static void appendHex4(StringBuilder out, int value) {
        String hex = Integer.toHexString(value);
        for (int i = hex.length(); i < 4; i++) {
            out.append('0');
        }
        out.append(hex);
    }

    private static boolean isJsonNumber(String value) {
        if (TextUtils.isBlank(value)) {
            return false;
        }
        int length = value.length();
        int i = 0;
        if (value.charAt(i) == '-') {
            i++;
            if (i >= length) {
                return false;
            }
        }
        char first = value.charAt(i);
        if (first == '0') {
            i++;
        } else if (first >= '1' && first <= '9') {
            i++;
            while (i < length && isDigit(value.charAt(i))) {
                i++;
            }
        } else {
            return false;
        }
        if (i < length && value.charAt(i) == '.') {
            i++;
            int start = i;
            while (i < length && isDigit(value.charAt(i))) {
                i++;
            }
            if (i == start) {
                return false;
            }
        }
        if (i < length && (value.charAt(i) == 'e' || value.charAt(i) == 'E')) {
            i++;
            if (i < length && (value.charAt(i) == '+' || value.charAt(i) == '-')) {
                i++;
            }
            int start = i;
            while (i < length && isDigit(value.charAt(i))) {
                i++;
            }
            if (i == start) {
                return false;
            }
        }
        return i == length;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static Map<String, String> parseObject(String text) {
        Cursor cursor = new Cursor(text);
        cursor.skipWhitespace();
        if (cursor.peek() != '{') {
            throw new IllegalArgumentException("设置文件的根节点必须是 JSON 对象");
        }
        cursor.next();
        Map<String, String> result = new LinkedHashMap<>();
        cursor.skipWhitespace();
        if (cursor.peek() == '}') {
            cursor.next();
            cursor.skipWhitespace();
            cursor.expectEnd();
            return result;
        }
        while (true) {
            cursor.skipWhitespace();
            String key = cursor.readString();
            cursor.skipWhitespace();
            cursor.expect(':');
            cursor.skipWhitespace();
            char c = cursor.peek();
            if (c == '"') {
                result.put(key, cursor.readString());
            } else if (c == 't') {
                cursor.expectWord("true");
                result.put(key, "true");
            } else if (c == 'f') {
                cursor.expectWord("false");
                result.put(key, "false");
            } else if (c == 'n') {
                cursor.expectWord("null");
            } else if (c == '-' || isDigit(c)) {
                result.put(key, cursor.readNumber());
            } else if (c == '{' || c == '[') {
                // 兼容手动编辑时加入的嵌套值：忽略而不是让整份设置失效。
                cursor.skipValue();
            } else {
                throw new IllegalArgumentException("键 " + key + " 的值不合法");
            }
            cursor.skipWhitespace();
            char separator = cursor.peek();
            if (separator == ',') {
                cursor.next();
            } else if (separator == '}') {
                cursor.next();
                break;
            } else {
                throw new IllegalArgumentException("JSON 对象缺少逗号或结束括号");
            }
        }
        cursor.skipWhitespace();
        cursor.expectEnd();
        return result;
    }

    private static final class Cursor {
        private final String text;
        private int pos;

        Cursor(String text) {
            this.text = text;
        }

        boolean atEnd() {
            return pos >= text.length();
        }

        char peek() {
            return atEnd() ? '\0' : text.charAt(pos);
        }

        char next() {
            if (atEnd()) {
                throw new IllegalArgumentException("JSON 内容意外结束");
            }
            return text.charAt(pos++);
        }

        void skipWhitespace() {
            while (!atEnd()) {
                char c = text.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        void expect(char expected) {
            char actual = next();
            if (actual != expected) {
                throw new IllegalArgumentException("JSON 语法错误：应为 '" + expected + "'，实际为 '" + actual + "'");
            }
        }

        void expectWord(String word) {
            if (!text.startsWith(word, pos)) {
                throw new IllegalArgumentException("JSON 语法错误：应为 " + word);
            }
            pos += word.length();
        }

        void expectEnd() {
            if (!atEnd()) {
                throw new IllegalArgumentException("JSON 根对象之后存在多余内容");
            }
        }

        String readString() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (true) {
                char c = next();
                if (c == '"') {
                    return out.toString();
                }
                if (c == '\\') {
                    char escaped = next();
                    switch (escaped) {
                        case '"' -> out.append('"');
                        case '\\' -> out.append('\\');
                        case '/' -> out.append('/');
                        case 'b' -> out.append('\b');
                        case 'f' -> out.append('\f');
                        case 'n' -> out.append('\n');
                        case 'r' -> out.append('\r');
                        case 't' -> out.append('\t');
                        case 'u' -> out.append((char) readHex4());
                        default -> throw new IllegalArgumentException("JSON 字符串包含非法转义 \\" + escaped);
                    }
                } else if (c < 0x20) {
                    throw new IllegalArgumentException("JSON 字符串包含未转义的控制字符");
                } else {
                    out.append(c);
                }
            }
        }

        int readHex4() {
            int value = 0;
            for (int i = 0; i < 4; i++) {
                char c = next();
                int digit;
                if (c >= '0' && c <= '9') {
                    digit = c - '0';
                } else if (c >= 'a' && c <= 'f') {
                    digit = c - 'a' + 10;
                } else if (c >= 'A' && c <= 'F') {
                    digit = c - 'A' + 10;
                } else {
                    throw new IllegalArgumentException("JSON 字符串包含非法的 \\u 转义");
                }
                value = value * 16 + digit;
            }
            return value;
        }

        String readNumber() {
            int start = pos;
            if (peek() == '-') {
                pos++;
            }
            while (!atEnd()) {
                char c = text.charAt(pos);
                if (isDigit(c) || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
                    pos++;
                } else {
                    break;
                }
            }
            String token = text.substring(start, pos);
            if (!isJsonNumber(token)) {
                throw new IllegalArgumentException("JSON 数字格式不合法：" + token);
            }
            return token;
        }

        void skipValue() {
            skipWhitespace();
            char c = peek();
            if (c == '"') {
                readString();
                return;
            }
            if (c == '{' || c == '[') {
                int depth = 0;
                while (!atEnd()) {
                    char ch = next();
                    if (ch == '"') {
                        pos--;
                        readString();
                    } else if (ch == '{' || ch == '[') {
                        depth++;
                    } else if (ch == '}' || ch == ']') {
                        depth--;
                        if (depth == 0) {
                            return;
                        }
                    }
                }
                throw new IllegalArgumentException("JSON 嵌套值未闭合");
            }
            if (c == 't') {
                expectWord("true");
                return;
            }
            if (c == 'f') {
                expectWord("false");
                return;
            }
            if (c == 'n') {
                expectWord("null");
                return;
            }
            if (c == '-' || isDigit(c)) {
                readNumber();
                return;
            }
            throw new IllegalArgumentException("JSON 值不合法");
        }
    }
}
