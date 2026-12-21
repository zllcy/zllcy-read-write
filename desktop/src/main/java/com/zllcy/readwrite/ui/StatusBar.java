package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.model.EncodingType;
import com.zllcy.readwrite.model.Language;
import com.zllcy.readwrite.model.LineEnding;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.function.Consumer;

/**
 * 底部状态栏：文件路径、光标位置、JSON 校验状态、换行符、编码与语言模式。
 */
public final class StatusBar extends HBox {
    private final Label pathLabel = new Label();
    private final Tooltip pathTooltip = new Tooltip();
    private final HBox detailsBox = new HBox();

    private final Label positionLabel = new Label();
    private final Label countsLabel = new Label();
    private final Label jsonLabel = new Label();
    private final MenuButton lineEndingButton = new MenuButton();
    private final MenuButton encodingButton = new MenuButton();
    private final Label languageLabel = new Label();

    public StatusBar(Consumer<LineEnding> onLineEndingSelected,
                     Consumer<EncodingType> onConvertEncoding,
                     Consumer<EncodingType> onReopenEncoding) {
        getStyleClass().add("status-bar");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(2);
        setPadding(new Insets(3, 10, 3, 12));

        pathLabel.getStyleClass().addAll("status-label", "status-path");
        pathLabel.setTextOverrun(javafx.scene.control.OverrunStyle.CENTER_ELLIPSIS);
        pathLabel.setMinWidth(0);
        pathLabel.setMaxWidth(Double.MAX_VALUE);
        pathLabel.setTooltip(pathTooltip);
        HBox.setHgrow(pathLabel, Priority.ALWAYS);

        positionLabel.getStyleClass().add("status-label");
        countsLabel.getStyleClass().add("status-label");
        jsonLabel.getStyleClass().add("status-label");
        languageLabel.getStyleClass().add("status-label");
        languageLabel.setMinWidth(Region.USE_PREF_SIZE);

        setupLineEndingButton(onLineEndingSelected);
        setupEncodingButton(onConvertEncoding, onReopenEncoding);

        detailsBox.setAlignment(Pos.CENTER_RIGHT);
        detailsBox.setSpacing(2);
        detailsBox.setMinWidth(Region.USE_PREF_SIZE);
        detailsBox.getChildren().addAll(positionLabel, countsLabel, jsonLabel,
                lineEndingButton, encodingButton, languageLabel);

        getChildren().addAll(pathLabel, detailsBox);
        setIdle();
    }

    private void setupLineEndingButton(Consumer<LineEnding> onSelected) {
        lineEndingButton.getStyleClass().add("status-button");
        lineEndingButton.setFocusTraversable(false);
        lineEndingButton.setTooltip(new Tooltip("换行符（保存时生效）"));
        for (LineEnding ending : LineEnding.values()) {
            String label = switch (ending) {
                case CRLF -> "CRLF（Windows）";
                case LF -> "LF（Unix / macOS）";
                case CR -> "CR（旧式 Mac）";
            };
            MenuItem item = new MenuItem(label);
            item.setOnAction(e -> onSelected.accept(ending));
            lineEndingButton.getItems().add(item);
        }
    }

    private void setupEncodingButton(Consumer<EncodingType> onConvert, Consumer<EncodingType> onReopen) {
        encodingButton.getStyleClass().add("status-button");
        encodingButton.setFocusTraversable(false);
        encodingButton.setTooltip(new Tooltip("文件编码：可重新解码或以新编码保存"));

        Menu reopenMenu = new Menu("以其他编码重新打开");
        for (EncodingType encoding : EncodingType.reopenOptions()) {
            MenuItem item = new MenuItem(encoding.displayName());
            item.setOnAction(e -> onReopen.accept(encoding));
            reopenMenu.getItems().add(item);
        }

        Menu convertMenu = new Menu("转换为编码（保存时生效）");
        for (EncodingType encoding : EncodingType.values()) {
            MenuItem item = new MenuItem(encoding.displayName());
            item.setOnAction(e -> onConvert.accept(encoding));
            convertMenu.getItems().add(item);
        }

        encodingButton.getItems().addAll(reopenMenu, new SeparatorMenuItem(), convertMenu);
    }

    public void setIdle() {
        pathLabel.setText("就绪");
        pathTooltip.setText("");
        detailsBox.setVisible(false);
        detailsBox.setManaged(false);
    }

    public void showDocument() {
        detailsBox.setVisible(true);
        detailsBox.setManaged(true);
    }

    public void setPath(String fullPath) {
        pathLabel.setText(fullPath);
        pathTooltip.setText(fullPath);
    }

    public void setPosition(int line, int column, int selectedChars) {
        String text = "行 " + line + "，列 " + column;
        if (selectedChars > 0) {
            text += "（已选 " + selectedChars + "）";
        }
        positionLabel.setText(text);
    }

    public void setCounts(int lines, int chars) {
        countsLabel.setText("共 " + lines + " 行 · " + chars + " 字符");
    }

    public void setEncoding(EncodingType encoding) {
        encodingButton.setText(encoding.displayName());
    }

    public void setLineEnding(LineEnding lineEnding) {
        lineEndingButton.setText(lineEnding.displayName());
    }

    public void setLanguage(Language language, boolean highlightSuspended) {
        if (highlightSuspended) {
            languageLabel.setText(language.displayName() + "（未高亮）");
            languageLabel.setTooltip(new Tooltip("文件超过 "
                    + (com.zllcy.readwrite.syntax.SyntaxHighlighter.MAX_HIGHLIGHT_LENGTH / 1000)
                    + " 千字符，已暂停语法高亮以保证输入流畅"));
        } else {
            languageLabel.setText(language.displayName());
            languageLabel.setTooltip(null);
        }
    }

    /**
     * 更新 JSON 实时校验状态；text 为 null 时隐藏该状态项。
     */
    public void setJsonStatus(String text, boolean error, String tooltip) {
        if (text == null) {
            jsonLabel.setVisible(false);
            jsonLabel.setManaged(false);
            jsonLabel.setText("");
            return;
        }
        jsonLabel.setVisible(true);
        jsonLabel.setManaged(true);
        jsonLabel.setText(text);
        jsonLabel.setTooltip(tooltip == null || tooltip.isBlank() ? null : new Tooltip(tooltip));
        jsonLabel.getStyleClass().removeAll("status-ok", "error-text");
        jsonLabel.getStyleClass().add(error ? "error-text" : "status-ok");
    }
}
