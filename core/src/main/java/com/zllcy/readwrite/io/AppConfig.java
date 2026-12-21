package com.zllcy.readwrite.io;

import com.zllcy.readwrite.util.TextUtils;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 轻量持久化设置（主题、视图选项、最近文件、窗口状态等）。
 * 具体存储由 {@link ConfigStore} 注入：桌面端使用 JSON 文件实现，Android 端可使用 SharedPreferences 等实现。
 */
public final class AppConfig {
    private static final int MAX_RECENT = 12;

    private static final String KEY_THEME = "theme";
    private static final String KEY_WORD_WRAP = "view.wordWrap";
    private static final String KEY_LINE_NUMBERS = "view.lineNumbers";
    private static final String KEY_FONT_SIZE = "editor.fontSize";
    private static final String KEY_FONT_FAMILY = "editor.fontFamily";
    private static final String KEY_JSON_INDENT = "json.indent";
    private static final String KEY_SIDEBAR_VISIBLE = "sidebar.visible";
    private static final String KEY_SIDEBAR_DIVIDER = "sidebar.divider";
    private static final String KEY_LAST_FOLDER = "lastFolder";
    private static final String KEY_WINDOW_WIDTH = "window.width";
    private static final String KEY_WINDOW_HEIGHT = "window.height";
    private static final String KEY_WINDOW_MAXIMIZED = "window.maximized";
    private static final String KEY_RECENT_COUNT = "recent.count";
    private static final String KEY_RECENT_PREFIX = "recent.";

    private final ConfigStore store;

    public AppConfig(ConfigStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    // ---------- 外观与视图 ----------

    public String getTheme() {
        return store.get(KEY_THEME, "light");
    }

    public void setTheme(String themeId) {
        store.put(KEY_THEME, themeId == null ? "light" : themeId);
    }

    public boolean isWordWrap() {
        return getBoolean(KEY_WORD_WRAP, false);
    }

    public void setWordWrap(boolean value) {
        putBoolean(KEY_WORD_WRAP, value);
    }

    public boolean isLineNumbers() {
        return getBoolean(KEY_LINE_NUMBERS, true);
    }

    public void setLineNumbers(boolean value) {
        putBoolean(KEY_LINE_NUMBERS, value);
    }

    public int getEditorFontSize() {
        return clamp(getInt(KEY_FONT_SIZE, 14), 8, 48);
    }

    public void setEditorFontSize(int size) {
        store.put(KEY_FONT_SIZE, Integer.toString(clamp(size, 8, 48)));
    }

    /** 空字符串表示自动选择可用的等宽字体。 */
    public String getEditorFontFamily() {
        return store.get(KEY_FONT_FAMILY, "");
    }

    public void setEditorFontFamily(String family) {
        store.put(KEY_FONT_FAMILY, family == null ? "" : family);
    }

    public int getJsonIndent() {
        int value = getInt(KEY_JSON_INDENT, 2);
        return value == 4 ? 4 : 2;
    }

    public void setJsonIndent(int indent) {
        store.put(KEY_JSON_INDENT, Integer.toString(indent == 4 ? 4 : 2));
    }

    // ---------- 侧边栏与最近目录 ----------

    public boolean isSidebarVisible() {
        return getBoolean(KEY_SIDEBAR_VISIBLE, false);
    }

    public void setSidebarVisible(boolean value) {
        putBoolean(KEY_SIDEBAR_VISIBLE, value);
    }

    public double getSidebarDivider() {
        double value = getDouble(KEY_SIDEBAR_DIVIDER, 0.2);
        return Math.max(0.1, Math.min(0.45, value));
    }

    public void setSidebarDivider(double value) {
        store.put(KEY_SIDEBAR_DIVIDER, Double.toString(Math.max(0.1, Math.min(0.45, value))));
    }

    public Path getLastFolder() {
        String value = store.get(KEY_LAST_FOLDER, "");
        if (TextUtils.isBlank(value)) {
            return null;
        }
        try {
            return Paths.get(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public void setLastFolder(Path folder) {
        if (folder == null) {
            store.remove(KEY_LAST_FOLDER);
        } else {
            store.put(KEY_LAST_FOLDER, folder.toAbsolutePath().normalize().toString());
        }
    }

    // ---------- 窗口 ----------

    public double getWindowWidth() {
        return clamp(getDouble(KEY_WINDOW_WIDTH, 1200), 960, 3840);
    }

    public void setWindowWidth(double value) {
        store.put(KEY_WINDOW_WIDTH, Double.toString(value));
    }

    public double getWindowHeight() {
        return clamp(getDouble(KEY_WINDOW_HEIGHT, 780), 600, 2160);
    }

    public void setWindowHeight(double value) {
        store.put(KEY_WINDOW_HEIGHT, Double.toString(value));
    }

    public boolean isWindowMaximized() {
        return getBoolean(KEY_WINDOW_MAXIMIZED, false);
    }

    public void setWindowMaximized(boolean value) {
        putBoolean(KEY_WINDOW_MAXIMIZED, value);
    }

    // ---------- 最近文件 ----------

    public List<Path> getRecentFiles() {
        int count = Math.max(0, Math.min(MAX_RECENT, getInt(KEY_RECENT_COUNT, 0)));
        List<Path> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String value = store.get(KEY_RECENT_PREFIX + i, "");
            if (TextUtils.isBlank(value)) {
                continue;
            }
            try {
                result.add(Paths.get(value));
            } catch (RuntimeException ignored) {
                // 忽略损坏的历史记录
            }
        }
        return result;
    }

    public void addRecentFile(Path file) {
        if (file == null) {
            return;
        }
        Path normalized = file.toAbsolutePath().normalize();
        List<Path> recent = getRecentFiles();
        recent.removeIf(existing -> samePath(existing, normalized));
        recent.add(0, normalized);
        while (recent.size() > MAX_RECENT) {
            recent.remove(recent.size() - 1);
        }
        writeRecent(recent);
    }

    public void removeRecentFile(Path file) {
        if (file == null) {
            return;
        }
        Path normalized = file.toAbsolutePath().normalize();
        List<Path> recent = getRecentFiles();
        if (recent.removeIf(existing -> samePath(existing, normalized))) {
            writeRecent(recent);
        }
    }

    public void clearRecentFiles() {
        writeRecent(List.of());
    }

    private void writeRecent(List<Path> recent) {
        int oldCount = Math.max(0, Math.min(MAX_RECENT, getInt(KEY_RECENT_COUNT, 0)));
        for (int i = 0; i < oldCount; i++) {
            store.remove(KEY_RECENT_PREFIX + i);
        }
        store.put(KEY_RECENT_COUNT, Integer.toString(recent.size()));
        for (int i = 0; i < recent.size(); i++) {
            store.put(KEY_RECENT_PREFIX + i, recent.get(i).toString());
        }
    }

    private static boolean samePath(Path a, Path b) {
        Path na = a.toAbsolutePath().normalize();
        Path nb = b.toAbsolutePath().normalize();
        if (na.equals(nb)) {
            return true;
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        return windows && na.toString().equalsIgnoreCase(nb.toString());
    }

    public void flush() {
        store.flush();
    }

    // ---------- 类型转换 ----------

    private boolean getBoolean(String key, boolean defaultValue) {
        String raw = store.get(key, null);
        if ("true".equalsIgnoreCase(raw)) {
            return true;
        }
        if ("false".equalsIgnoreCase(raw)) {
            return false;
        }
        return defaultValue;
    }

    private void putBoolean(String key, boolean value) {
        store.put(key, Boolean.toString(value));
    }

    private int getInt(String key, int defaultValue) {
        String raw = store.get(key, null);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private double getDouble(String key, double defaultValue) {
        String raw = store.get(key, null);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
