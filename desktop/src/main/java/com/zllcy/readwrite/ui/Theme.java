package com.zllcy.readwrite.ui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.net.URL;
import java.util.Locale;

/**
 * 浅色 / 深色主题。布局样式在 app.css，配色与语法着色在 light.css / dark.css。
 */
public enum Theme {
    LIGHT("light", "浅色", "/css/light.css", Color.rgb(37, 99, 235, 0.055)),
    DARK("dark", "深色", "/css/dark.css", Color.rgb(255, 255, 255, 0.045));

    private static final String APP_CSS = resource("/css/app.css");

    private final String id;
    private final String displayName;
    private final String cssPath;
    private final Color lineHighlightColor;

    Theme(String id, String displayName, String cssPath, Color lineHighlightColor) {
        this.id = id;
        this.displayName = displayName;
        this.cssPath = cssPath;
        this.lineHighlightColor = lineHighlightColor;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public Color lineHighlightColor() {
        return lineHighlightColor;
    }

    public String cssUrl() {
        return resource(cssPath);
    }

    public static String appCssUrl() {
        return APP_CSS;
    }

    public static Theme fromId(String id) {
        if (id != null && id.toLowerCase(Locale.ROOT).equals(DARK.id)) {
            return DARK;
        }
        return LIGHT;
    }

    public static void apply(Scene scene, Theme theme) {
        scene.getStylesheets().setAll(APP_CSS, theme.cssUrl());
    }

    public static void apply(DialogPane pane, Theme theme) {
        if (!pane.getStyleClass().contains("root")) {
            pane.getStyleClass().add("root");
        }
        if (!pane.getStyleClass().contains("app-dialog")) {
            pane.getStyleClass().add("app-dialog");
        }
        pane.getStylesheets().setAll(APP_CSS, theme.cssUrl());
        // 弹框是独立窗口，原生标题栏需要在窗口显示后单独应用主题。
        pane.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                applyWindowAppearanceLater(newScene, theme);
            }
        });
        if (pane.getScene() != null) {
            applyWindowAppearanceLater(pane.getScene(), theme);
        }
    }

    private static void applyWindowAppearanceLater(Scene scene, Theme theme) {
        Platform.runLater(() -> {
            Window window = scene.getWindow();
            if (window instanceof Stage stage) {
                WindowAppearance.apply(stage, theme);
            }
        });
    }

    private static String resource(String path) {
        URL url = Theme.class.getResource(path);
        if (url == null) {
            throw new IllegalStateException("缺少样式资源：" + path);
        }
        return url.toExternalForm();
    }
}
