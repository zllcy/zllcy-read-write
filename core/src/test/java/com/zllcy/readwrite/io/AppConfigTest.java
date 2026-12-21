package com.zllcy.readwrite.io;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppConfigTest {
    private MapConfigStore store;
    private AppConfig config;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        store = new MapConfigStore();
        config = new AppConfig(store);
    }

    @Test
    void providesSensibleDefaults() {
        assertEquals("light", config.getTheme());
        assertFalse(config.isWordWrap());
        assertTrue(config.isLineNumbers());
        assertEquals(14, config.getEditorFontSize());
        assertEquals("", config.getEditorFontFamily());
        assertEquals(2, config.getJsonIndent());
        assertFalse(config.isSidebarVisible());
        assertEquals(0.2, config.getSidebarDivider(), 1e-9);
        assertNull(config.getLastFolder());
        assertEquals(1200, config.getWindowWidth(), 1e-9);
        assertEquals(780, config.getWindowHeight(), 1e-9);
        assertFalse(config.isWindowMaximized());
        assertTrue(config.getRecentFiles().isEmpty());
    }

    @Test
    void persistsAppearanceAndViewOptions() {
        config.setTheme("dark");
        config.setWordWrap(true);
        config.setLineNumbers(false);
        config.setEditorFontSize(18);
        config.setEditorFontFamily("Consolas");
        config.setJsonIndent(4);
        config.flush();

        AppConfig reloaded = new AppConfig(store);
        assertEquals("dark", reloaded.getTheme());
        assertTrue(reloaded.isWordWrap());
        assertFalse(reloaded.isLineNumbers());
        assertEquals(18, reloaded.getEditorFontSize());
        assertEquals("Consolas", reloaded.getEditorFontFamily());
        assertEquals(4, reloaded.getJsonIndent());
    }

    @Test
    void normalizesNullAndInvalidValues() {
        config.setTheme(null);
        assertEquals("light", config.getTheme());
        config.setEditorFontFamily(null);
        assertEquals("", config.getEditorFontFamily());
        config.setJsonIndent(3);
        assertEquals(2, config.getJsonIndent());
        config.setJsonIndent(4);
        assertEquals(4, config.getJsonIndent());
        config.setJsonIndent(-4);
        assertEquals(2, config.getJsonIndent());
    }

    @Test
    void clampsFontSizeDividerAndWindowSize() {
        config.setEditorFontSize(100);
        assertEquals(48, config.getEditorFontSize());
        config.setEditorFontSize(1);
        assertEquals(8, config.getEditorFontSize());
        config.setEditorFontSize(20);
        assertEquals(20, config.getEditorFontSize());

        config.setSidebarDivider(0.9);
        assertEquals(0.45, config.getSidebarDivider(), 1e-9);
        config.setSidebarDivider(0.01);
        assertEquals(0.1, config.getSidebarDivider(), 1e-9);
        config.setSidebarDivider(0.3);
        assertEquals(0.3, config.getSidebarDivider(), 1e-9);

        // 模拟写入异常值后读取时的兜底
        store.put("window.width", "5000.0");
        store.put("window.height", "100.0");
        assertEquals(3840, config.getWindowWidth(), 1e-9);
        assertEquals(600, config.getWindowHeight(), 1e-9);
        config.setWindowWidth(1440);
        config.setWindowHeight(900);
        assertEquals(1440, config.getWindowWidth(), 1e-9);
        assertEquals(900, config.getWindowHeight(), 1e-9);
    }

    @Test
    void storesLastFolderAsNormalizedAbsolutePath() {
        Path relative = Path.of(".");
        config.setLastFolder(relative);
        assertEquals(relative.toAbsolutePath().normalize(), config.getLastFolder());

        config.setLastFolder(tempDir);
        assertEquals(tempDir.toAbsolutePath().normalize(), config.getLastFolder());

        config.setLastFolder(null);
        assertNull(config.getLastFolder());
    }

    @Test
    void recentFilesArePrependDedupedAndCapped() {
        for (int i = 0; i < 14; i++) {
            config.addRecentFile(tempDir.resolve("file-" + i + ".txt"));
        }
        List<Path> recent = config.getRecentFiles();
        assertEquals(12, recent.size());
        assertEquals(tempDir.resolve("file-13.txt"), recent.get(0));
        assertEquals(tempDir.resolve("file-2.txt"), recent.get(11));

        // 重复添加会移到最前且不产生重复项
        config.addRecentFile(tempDir.resolve("file-5.txt"));
        recent = config.getRecentFiles();
        assertEquals(12, recent.size());
        assertEquals(tempDir.resolve("file-5.txt"), recent.get(0));
        assertEquals(1, recent.stream().filter(p -> p.endsWith("file-5.txt")).count());

        // 通过带 "." 的等价路径添加也能识别为同一文件
        Path dotted = tempDir.resolve(".").resolve("file-5.txt");
        config.addRecentFile(dotted);
        recent = config.getRecentFiles();
        assertEquals(12, recent.size());
        assertEquals(1, recent.stream().filter(p -> p.getFileName().toString().equals("file-5.txt")).count());
        assertEquals(tempDir.resolve("file-5.txt"), recent.get(0));
    }

    @Test
    void removesAndClearsRecentFiles() {
        Path a = tempDir.resolve("a.txt");
        Path b = tempDir.resolve("b.txt");
        Path c = tempDir.resolve("c.txt");
        config.addRecentFile(a);
        config.addRecentFile(b);
        config.addRecentFile(c);
        assertEquals(List.of(c, b, a), config.getRecentFiles());

        config.removeRecentFile(b);
        assertEquals(List.of(c, a), config.getRecentFiles());

        // 移除不存在的项不改变列表
        config.removeRecentFile(tempDir.resolve("nope.txt"));
        assertEquals(List.of(c, a), config.getRecentFiles());

        config.clearRecentFiles();
        assertTrue(config.getRecentFiles().isEmpty());
        // 清空后仍可继续添加
        config.addRecentFile(a);
        assertEquals(List.of(a), config.getRecentFiles());
    }

    @Test
    void ignoresNullRecentInputs() {
        config.addRecentFile(null);
        config.removeRecentFile(null);
        assertTrue(config.getRecentFiles().isEmpty());
    }

    @Test
    void sidebarAndWindowStateRoundTrip() {
        config.setSidebarVisible(true);
        config.setWindowMaximized(true);
        assertEquals(true, new AppConfig(store).isSidebarVisible());
        assertEquals(true, new AppConfig(store).isWindowMaximized());
    }

    /** 测试用内存设置存储。 */
    private static final class MapConfigStore implements ConfigStore {
        private final Map<String, String> values = new HashMap<>();

        @Override
        public String get(String key, String defaultValue) {
            return values.getOrDefault(key, defaultValue);
        }

        @Override
        public void put(String key, String value) {
            values.put(key, value);
        }

        @Override
        public void remove(String key) {
            values.remove(key);
        }

        @Override
        public void flush() {
            // 内存存储无需持久化
        }
    }
}
