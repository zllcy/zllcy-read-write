package com.zllcy.readwrite.io;

import com.zllcy.readwrite.config.AppDataPaths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonFileConfigStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void appSettingsRoundTripThroughJsonFile() throws Exception {
        AppDataPaths paths = new AppDataPaths(tempDir);
        assertEquals(tempDir.toAbsolutePath().normalize().resolve("config.json"), paths.configFile());

        JsonFileConfigStore store = new JsonFileConfigStore(paths);
        AppConfig config = new AppConfig(store);
        config.setTheme("dark");
        config.setWordWrap(true);
        config.setLineNumbers(false);
        config.setEditorFontSize(18);
        config.setEditorFontFamily("Consolas");
        config.setJsonIndent(4);
        config.setSidebarVisible(true);
        config.setSidebarDivider(0.3);
        config.setLastFolder(tempDir.resolve("笔记 目录"));
        config.setWindowWidth(1280.0);
        config.setWindowHeight(800.5);
        config.setWindowMaximized(true);
        Path recentA = tempDir.resolve("a.json");
        Path recentB = tempDir.resolve("带 空格 与 中文.txt");
        config.addRecentFile(recentA);
        config.addRecentFile(recentB);
        config.flush();

        String json = new String(Files.readAllBytes(paths.configFile()), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"theme\": \"dark\""));
        assertTrue(json.contains("\"view.wordWrap\": true"));
        assertTrue(json.contains("\"view.lineNumbers\": false"));
        assertTrue(json.contains("\"editor.fontSize\": 18"));
        assertTrue(json.contains("\"window.width\": 1280.0"));
        assertTrue(json.contains("\"window.maximized\": true"));
        assertFalse(Files.exists(paths.configFile().resolveSibling("config.json.tmp")));

        AppConfig reloaded = new AppConfig(new JsonFileConfigStore(paths));
        assertEquals("dark", reloaded.getTheme());
        assertTrue(reloaded.isWordWrap());
        assertFalse(reloaded.isLineNumbers());
        assertEquals(18, reloaded.getEditorFontSize());
        assertEquals("Consolas", reloaded.getEditorFontFamily());
        assertEquals(4, reloaded.getJsonIndent());
        assertTrue(reloaded.isSidebarVisible());
        assertEquals(0.3, reloaded.getSidebarDivider(), 1e-9);
        assertEquals(tempDir.resolve("笔记 目录").toAbsolutePath().normalize(), reloaded.getLastFolder());
        assertEquals(1280.0, reloaded.getWindowWidth(), 1e-9);
        assertEquals(800.5, reloaded.getWindowHeight(), 1e-9);
        assertTrue(reloaded.isWindowMaximized());
        List<Path> recent = reloaded.getRecentFiles();
        assertEquals(2, recent.size());
        assertEquals(recentB.toAbsolutePath().normalize(), recent.get(0));
        assertEquals(recentA.toAbsolutePath().normalize(), recent.get(1));
    }

    @Test
    void putAndRemoveArePersistedImmediately() throws Exception {
        Path file = tempDir.resolve("config.json");
        JsonFileConfigStore store = new JsonFileConfigStore(file);
        assertFalse(Files.exists(file));

        store.put("theme", "dark");
        assertTrue(Files.isRegularFile(file));
        assertEquals("dark", new JsonFileConfigStore(file).get("theme", "light"));

        store.remove("theme");
        assertNull(new JsonFileConfigStore(file).get("theme", null));
    }

    @Test
    void corruptFileFallsBackToDefaults() throws Exception {
        Path file = tempDir.resolve("config.json");
        Files.write(file, "{ broken json".getBytes(StandardCharsets.UTF_8));

        JsonFileConfigStore store = new JsonFileConfigStore(file);
        assertNull(store.get("theme", null));

        store.put("theme", "light");
        assertEquals("light", new JsonFileConfigStore(file).get("theme", null));
    }

    @Test
    void ignoresNullAndUnsupportedNestedValues() throws Exception {
        Path file = tempDir.resolve("config.json");
        String content = "{\n"
                + "  \"theme\": \"dark\",\n"
                + "  \"view.lineNumbers\": null,\n"
                + "  \"editor.fontSize\": 16,\n"
                + "  \"custom\": {\"nested\": [1, true, \"x\"]},\n"
                + "  \"json.indent\": 4\n"
                + "}\n";
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));

        JsonFileConfigStore store = new JsonFileConfigStore(file);
        assertEquals("dark", store.get("theme", "light"));
        assertNull(store.get("view.lineNumbers", null));
        assertEquals("16", store.get("editor.fontSize", null));
        assertNull(store.get("custom", null));
        assertEquals("4", store.get("json.indent", null));

        AppConfig config = new AppConfig(store);
        assertEquals(16, config.getEditorFontSize());
        assertTrue(config.isLineNumbers());
        assertEquals(4, config.getJsonIndent());
    }

    @Test
    void escapesSpecialCharactersInStrings() throws Exception {
        Path file = tempDir.resolve("config.json");
        JsonFileConfigStore store = new JsonFileConfigStore(file);
        String special = "C:\\Users\\测试\\a \"b\" \n\t\u0001";
        store.put("special", special);

        String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertTrue(json.contains("\\\\"));
        assertTrue(json.contains("\\\""));
        assertTrue(json.contains("\\n"));
        assertTrue(json.contains("\\u0001"));

        JsonFileConfigStore reloaded = new JsonFileConfigStore(file);
        assertEquals(special, reloaded.get("special", null));
    }

    @Test
    void stringValuesThatLookLikeNumbersStayStringsWhenNotValidJsonNumbers() throws Exception {
        Path file = tempDir.resolve("config.json");
        JsonFileConfigStore store = new JsonFileConfigStore(file);
        store.put("zip", "0123");
        store.put("version", "1.0");
        store.put("empty", "");

        String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"zip\": \"0123\""));
        assertTrue(json.contains("\"version\": 1.0"));
        assertTrue(json.contains("\"empty\": \"\""));

        JsonFileConfigStore reloaded = new JsonFileConfigStore(file);
        assertEquals("0123", reloaded.get("zip", null));
        assertEquals("1.0", reloaded.get("version", null));
        assertEquals("", reloaded.get("empty", null));
    }
}
