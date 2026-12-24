package com.zllcy.readwrite.ui;

import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

import java.util.Map;

/**
 * 内置的 24x24 Material 风格矢量图标，颜色由 CSS（.icon 的 -fx-fill）控制。
 */
public final class Icons {
    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("file-plus",
                    "M14 2H6c-1.1 0-1.99.9-1.99 2L4 20c0 1.1.89 2 1.99 2H18c1.1 0 2-.9 2-2V8l-6-6zm2 14h-3v3h-2v-3H8v-2h3v-3h2v3h3v2zm-3-7V3.5L18.5 9H13z"),
            Map.entry("file",
                    "M6 2c-1.1 0-1.99.9-1.99 2L4 20c0 1.1.89 2 1.99 2H18c1.1 0 2-.9 2-2V8l-6-6H6zm7 7V3.5L18.5 9H13z"),
            Map.entry("folder-open",
                    "M20 6h-8l-2-2H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zm0 12H4V8h16v10z"),
            Map.entry("folder",
                    "M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z"),
            Map.entry("save",
                    "M17 3H5c-1.11 0-2 .9-2 2v14c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V7l-4-4zm-5 16c-1.66 0-3-1.34-3-3s1.34-3 3-3 3 1.34 3 3-1.34 3-3 3zm3-10H5V5h10v4z"),
            Map.entry("search",
                    "M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z"),
            Map.entry("replace",
                    "M11 6c1.38 0 2.63.56 3.54 1.46L12 10h6V4l-2.05 2.05C14.68 4.78 12.93 4 11 4c-3.53 0-6.43 2.61-6.92 6h2.02c.46-2.28 2.48-4 4.9-4zm0 12c-1.38 0-2.63-.56-3.54-1.46L10 14H4v6l2.05-2.05C7.32 19.22 9.07 20 11 20c3.53 0 6.43-2.61 6.92-6h-2.02c-.46 2.28-2.48 4-4.9 4z"),
            Map.entry("sidebar",
                    "M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H5V5h14v14z"),
            Map.entry("sidebar-fill",
                    "M7 7h4v10H7V7z"),
            Map.entry("close",
                    "M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"),
            Map.entry("chevron-up",
                    "M7.41 15.41 12 10.83l4.59 4.58L18 14l-6-6-6 6z"),
            Map.entry("chevron-down",
                    "M7.41 8.59 12 13.17l4.59-4.58L18 10l-6 6-6-6z"),
            Map.entry("refresh",
                    "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z"),
            Map.entry("plus",
                    "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"),
            Map.entry("check",
                    "M9 16.17 4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z"),
            Map.entry("sun",
                    "M6.76 4.84l-1.8-1.79-1.41 1.41 1.79 1.79 1.42-1.41zM4 10.5H1v2h3v-2zm9-9.95h-2V3.5h2V.55zm7.45 3.91l-1.41-1.41-1.79 1.79 1.41 1.41 1.79-1.79zm-3.21 13.7l1.79 1.8 1.41-1.41-1.8-1.79-1.4 1.4zM20 10.5v2h3v-2h-3zm-8-5c-3.31 0-6 2.69-6 6s2.69 6 6 6 6-2.69 6-6-2.69-6-6-6zm-1 16.95h2V19.5h-2v2.95zm-7.45-3.91l1.41 1.41 1.79-1.8-1.41-1.41-1.79 1.8z"),
            Map.entry("moon",
                    "M12 3a9 9 0 1 0 9 9c0-.46-.04-.92-.1-1.36a5.389 5.389 0 0 1-4.4 2.26 5.403 5.403 0 0 1-3.14-9.8c-.44-.06-.9-.1-1.36-.1z"),
            Map.entry("braces",
                    "M9 4c-2 0-3 1-3 3v3c0 1.1-.9 2-2 2 1.1 0 2 .9 2 2v3c0 2 1 3 3 3h1v-2h-1c-.6 0-1-.4-1-1v-3c0-1.3-.8-2.4-2-2.8v-.4c1.2-.4 2-1.5 2-2.8V7c0-.6.4-1 1-1h1V4H9zm6 0c2 0 3 1 3 3v3c0 1.1.9 2 2 2-1.1 0-2 .9-2 2v3c0 2-1 3-3 3h-1v-2h1c.6 0 1-.4 1-1v-3c0-1.3.8-2.4 2-2.8v-.4c-1.2-.4-2-1.5-2-2.8V7c0-.6-.4-1-1-1h-1V4h1z"),
            Map.entry("format-bold",
                    "M15.6 10.79c.97-.67 1.65-1.77 1.65-2.79 0-2.26-1.75-4-4-4H7v14h7.04c2.09 0 3.71-1.7 3.71-3.79 0-1.52-.86-2.82-2.15-3.42zM10 6.5h3c.83 0 1.5.67 1.5 1.5s-.67 1.5-1.5 1.5h-3v-3zm3.5 9H10v-3h3.5c.83 0 1.5.67 1.5 1.5s-.67 1.5-1.5 1.5z"),
            Map.entry("format-italic",
                    "M10 4v3h2.21l-3.42 8H6v3h8v-3h-2.21l3.42-8H18V4z"),
            Map.entry("format-strikethrough",
                    "M10 19h4v-3h-4v3zM5 4v3h5v3h4V7h5V4H5zM3 14h18v-2H3v2z"),
            Map.entry("code",
                    "M9.4 16.6 4.8 12l4.6-4.6L8 6l-6 6 6 6 1.4-1.4zm5.2 0 4.6-4.6-4.6-4.6L16 6l6 6-6 6-1.4-1.4z"),
            Map.entry("quote",
                    "M6 17h3l2-4V7H5v6h3l-2 4zm8 0h3l2-4V7h-6v6h3l-2 4z"),
            Map.entry("list-bullet",
                    "M4 10.5c-.83 0-1.5.67-1.5 1.5s.67 1.5 1.5 1.5 1.5-.67 1.5-1.5-.67-1.5-1.5-1.5zm0-6c-.83 0-1.5.67-1.5 1.5S3.17 7.5 4 7.5 5.5 6.83 5.5 6 4.83 4.5 4 4.5zm0 12c-.83 0-1.5.68-1.5 1.5s.68 1.5 1.5 1.5 1.5-.68 1.5-1.5-.67-1.5-1.5-1.5zM7 19h14v-2H7v2zm0-6h14v-2H7v2zm0-8v2h14V5H7z"),
            Map.entry("list-numbered",
                    "M2 17h2v.5H3v1h1v.5H2v1h3v-4H2v1zm1-9h1V4H2v1h1v3zm-1 3h1.8L2 13.1v.9h3v-1H3.2L5 10.9V10H2v1zm5-6v2h14V5H7zm0 14h14v-2H7v2zm0-6h14v-2H7v2z"),
            Map.entry("task-list",
                    "M22 7h-9v2h9V7zm0 8h-9v2h9v-2zM5.54 11 2 7.46l1.41-1.41 2.12 2.12 4.24-4.24 1.41 1.41L5.54 11zm0 8L2 15.46l1.41-1.41 2.12 2.12 4.24-4.24 1.41 1.41L5.54 19z"),
            Map.entry("link",
                    "M3.9 12c0-1.71 1.39-3.1 3.1-3.1h4V7H7c-2.76 0-5 2.24-5 5s2.24 5 5 5h4v-1.9H7c-1.71 0-3.1-1.39-3.1-3.1zM8 13h8v-2H8v2zm9-6h-4v1.9h4c1.71 0 3.1 1.39 3.1 3.1s-1.39 3.1-3.1 3.1h-4V17h4c2.76 0 5-2.24 5-5s-2.24-5-5-5z"),
            Map.entry("image",
                    "M21 19V5c0-1.1-.9-2-2-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zM8.5 13.5l2.5 3.01L14.5 12l4.5 6H5l3.5-4.5z"),
            Map.entry("table",
                    "M10 10.02h5V21h-5zM17 21h3c1.1 0 2-.9 2-2v-9h-5v11zm3-18H5c-1.1 0-2 .9-2 2v3h19V5c0-1.1-.9-2-2-2zM3 19c0 1.1.9 2 2 2h3V10H3v9z"),
            Map.entry("horizontal-rule",
                    "M4 11h16v2H4z"),
            Map.entry("history",
                    "M12 2a10 10 0 1 1-10 10h2a8 8 0 1 0 2-5.3L9 10H2V3l2.6 2.4A10 10 0 0 1 12 2ZM11 7h2v4.6l3.6 2.2-1 1.7L11 13Z"),
            Map.entry("cloud",
                    "M7 20a6 6 0 0 1-1.2-11.9A7 7 0 0 1 19 10a5 5 0 0 1-1 10ZM7 18h11a3 3 0 0 0 0-6h-1v-1a5 5 0 0 0-9.9-1H7a4 4 0 0 0 0 8Z"),
            Map.entry("sliders",
                    "M2 5h4V3h3v6H6V7H2zM11 5h11v2H11zM2 11h12v2H2zM16 9h3v2h3v2h-3v2h-3zM2 17h6v-2h3v6H8v-2H2zM13 17h9v2h-9z"),
            Map.entry("bookshelf",
                    "M2 4h4v14H2z M8 2h4v16H8z M13 5l4-1 4 13-4 1z M1 20h22v2H1z")
    );

    private Icons() {
    }

    /**
     * 创建指定尺寸的图标节点。返回的节点是 24x24 路径的等比缩放包装，可直接放入按钮 graphic。
     */
    public static Node icon(String name, double size) {
        String pathData = PATHS.get(name);
        if (pathData == null) {
            throw new IllegalArgumentException("未知图标：" + name);
        }
        double scale = size / 24.0;
        StackPane holder = new StackPane(createPath(pathData, scale));
        if ("sidebar".equals(name)) {
            // 在镂空的左侧栏位置叠加一个实心竖条，形成“侧边栏”图标
            holder.getChildren().add(createPath(PATHS.get("sidebar-fill"), scale));
        }
        holder.setMinSize(size, size);
        holder.setPrefSize(size, size);
        holder.setMaxSize(size, size);
        holder.setMouseTransparent(true);
        holder.getStyleClass().add("icon-holder");
        return holder;
    }

    private static SVGPath createPath(String pathData, double scale) {
        SVGPath path = new SVGPath();
        path.setContent(pathData);
        path.getStyleClass().add("icon");
        path.setScaleX(scale);
        path.setScaleY(scale);
        return path;
    }
}
