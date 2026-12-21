package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.model.Document;
import com.zllcy.readwrite.model.Language;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;

import java.nio.file.Path;
import java.util.ArrayList;

/**
 * 标签页内容容器：普通文档只显示编辑器；Markdown 文档支持仅编辑、编辑与预览并排、仅预览三种视图模式。
 */
public final class EditorContainer extends SplitPane {
    private final EditorView editor;
    private MarkdownPreview preview;
    private MarkdownViewMode viewMode = MarkdownViewMode.EDIT_ONLY;
    private double previewDivider = 0.55;

    public EditorContainer(EditorView editor) {
        this.editor = editor;
        setOrientation(Orientation.HORIZONTAL);
        getStyleClass().add("editor-container");
        setMinSize(0, 0);
        getItems().setAll(editor);
    }

    public EditorView editor() {
        return editor;
    }

    public MarkdownPreview previewOrNull() {
        return preview;
    }

    public MarkdownViewMode viewMode() {
        return viewMode;
    }

    /**
     * 按当前文档语言与指定的 Markdown 视图模式同步显示内容；非 Markdown 文档始终只显示编辑器。
     */
    public void updateMarkdownView(MarkdownViewMode mode) {
        Document document = editor.document();
        MarkdownViewMode effective = document.language() == Language.MARKDOWN && mode != null
                ? mode
                : MarkdownViewMode.EDIT_ONLY;
        viewMode = effective;
        switch (effective) {
            case EDIT_ONLY -> showEditorOnly();
            case SPLIT -> showSplit();
            case PREVIEW_ONLY -> showPreviewOnly();
        }
    }

    /**
     * 刷新已经显示的 Markdown 预览（分屏或仅预览模式）；仅编辑模式不做额外解析。
     */
    public void refreshMarkdownPreview() {
        if (preview == null || !getItems().contains(preview)) {
            return;
        }
        Document document = editor.document();
        if (document.language() != Language.MARKDOWN) {
            updateMarkdownView(MarkdownViewMode.EDIT_ONLY);
            return;
        }
        preview.setBaseDirectory(baseDirectory(document));
        preview.setMarkdown(editor.text());
    }

    /**
     * 将键盘焦点交给当前可见的内容：仅预览模式聚焦预览滚动面板，否则聚焦代码编辑区。
     */
    public void focusContent() {
        if (viewMode == MarkdownViewMode.PREVIEW_ONLY && preview != null && getItems().contains(preview)) {
            preview.requestFocus();
        } else {
            editor.codeArea().requestFocus();
        }
    }

    private void showEditorOnly() {
        rememberDividerIfSplit();
        showOnly(editor);
    }

    private void showSplit() {
        MarkdownPreview pane = preparePreview();
        if (getItems().size() == 2 && getItems().get(0) == editor && getItems().get(1) == pane) {
            return;
        }
        if (getItems().size() == 1 && getItems().get(0) == editor) {
            getItems().add(pane);
        } else if (getItems().size() == 1 && getItems().get(0) == pane) {
            getItems().add(0, editor);
        } else {
            getItems().setAll(editor, pane);
        }
        restoreDividerLater();
    }

    private void showPreviewOnly() {
        rememberDividerIfSplit();
        MarkdownPreview pane = preparePreview();
        showOnly(pane);
    }

    private void showOnly(Node keep) {
        if (getItems().size() == 1 && getItems().get(0) == keep) {
            return;
        }
        for (Node item : new ArrayList<>(getItems())) {
            if (item != keep) {
                getItems().remove(item);
            }
        }
        if (!getItems().contains(keep)) {
            getItems().add(keep);
        }
    }

    private MarkdownPreview preparePreview() {
        MarkdownPreview pane = ensurePreview();
        Document document = editor.document();
        pane.setBaseDirectory(baseDirectory(document));
        pane.setMarkdown(editor.text());
        return pane;
    }

    private void rememberDividerIfSplit() {
        if (getItems().size() == 2 && getItems().contains(editor)
                && preview != null && getItems().contains(preview)) {
            double[] positions = getDividerPositions();
            if (positions.length > 0 && positions[0] > 0.1 && positions[0] < 0.9) {
                previewDivider = positions[0];
            }
        }
    }

    private void restoreDividerLater() {
        double position = previewDivider;
        Platform.runLater(() -> {
            if (getItems().size() == 2 && getItems().get(0) == editor && getItems().get(1) == preview) {
                setDividerPositions(position);
            }
        });
    }

    private MarkdownPreview ensurePreview() {
        if (preview == null) {
            preview = new MarkdownPreview();
            preview.setMinWidth(0);
            preview.setFocusTraversable(true);
        }
        return preview;
    }

    private static Path baseDirectory(Document document) {
        Path path = document.path();
        return path == null ? null : path.getParent();
    }
}
