package com.zllcy.readwrite.model;

import java.nio.file.Path;
import java.util.Locale;

/**
 * 编辑器支持的语言模式；后续新增语言在此基础上扩展。
 */
public enum Language {
    PLAIN("纯文本"),
    JSON("JSON"),
    LOG("日志"),
    MARKDOWN("Markdown");

    private final String displayName;

    Language(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public static Language fromFileName(String fileName) {
        if (fileName == null) {
            return PLAIN;
        }
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".json")) {
            return JSON;
        }
        if (lower.endsWith(".log")) {
            return LOG;
        }
        if (lower.endsWith(".md") || lower.endsWith(".markdown")) {
            return MARKDOWN;
        }
        return PLAIN;
    }

    public static Language fromPath(Path path) {
        if (path == null || path.getFileName() == null) {
            return PLAIN;
        }
        return fromFileName(path.getFileName().toString());
    }
}
