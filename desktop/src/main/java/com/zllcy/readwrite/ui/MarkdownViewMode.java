package com.zllcy.readwrite.ui;

/**
 * Markdown 文档的视图模式：仅编辑、编辑与预览并排、仅预览。
 */
public enum MarkdownViewMode {
    EDIT_ONLY("仅编辑"),
    SPLIT("编辑与预览"),
    PREVIEW_ONLY("仅预览");

    private final String displayName;

    MarkdownViewMode(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    /**
     * 按 仅编辑 → 编辑与预览 → 仅预览 → 仅编辑 的顺序循环切换。
     */
    public MarkdownViewMode next() {
        MarkdownViewMode[] modes = values();
        return modes[(ordinal() + 1) % modes.length];
    }
}
