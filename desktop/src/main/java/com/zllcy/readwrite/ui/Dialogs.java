package com.zllcy.readwrite.ui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;

import java.util.Optional;

/**
 * 统一风格（跟随主题）的对话框辅助方法，按钮文案使用中文。
 */
public final class Dialogs {
    /** 关闭未保存文件时的选择。 */
    public enum SaveChoice {
        SAVE, DISCARD, CANCEL
    }

    private Dialogs() {
    }

    public static void info(Window owner, Theme theme, String title, String header, String message) {
        showMessage(owner, theme, title, header, message, "info", null);
    }

    /** 带图标的提示框（例如“关于”对话框左侧的应用图标）。 */
    public static void info(Window owner, Theme theme, String title, String header, String message, Node graphic) {
        showMessage(owner, theme, title, header, message, "info", graphic);
    }

    public static void error(Window owner, Theme theme, String title, String header, String message) {
        showMessage(owner, theme, title, header, message, "error", null);
    }

    private static void showMessage(Window owner, Theme theme, String title, String header,
                                    String message, String kind, Node graphic) {
        Alert alert = new Alert(Alert.AlertType.NONE);
        alert.initOwner(owner);
        alert.initModality(Modality.APPLICATION_MODAL);
        alert.setTitle(title);
        alert.setGraphic(null);

        ButtonType ok = new ButtonType("确定", ButtonBar.ButtonData.OK_DONE);
        alert.getButtonTypes().setAll(ok);

        DialogPane pane = alert.getDialogPane();
        pane.setHeaderText(null);
        VBox content = buildContent(header, message, kind);
        if (graphic != null) {
            HBox row = new HBox(16, graphic, content);
            row.setAlignment(Pos.TOP_LEFT);
            pane.setContent(row);
        } else {
            pane.setContent(content);
        }
        Theme.apply(pane, theme);
        alert.showAndWait();
    }

    /**
     * 两按钮确认框，返回是否点击了确认按钮。
     */
    public static boolean confirm(Window owner, Theme theme, String title, String header, String message,
                                  String okText, String cancelText) {
        Alert alert = new Alert(Alert.AlertType.NONE);
        alert.initOwner(owner);
        alert.initModality(Modality.APPLICATION_MODAL);
        alert.setTitle(title);
        alert.setGraphic(null);

        ButtonType ok = new ButtonType(okText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(cancelText, ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(ok, cancel);

        DialogPane pane = alert.getDialogPane();
        pane.setHeaderText(null);
        pane.setContent(buildContent(header, message, "question"));
        Theme.apply(pane, theme);
        styleButtons(pane, ok, cancel);

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.OK_DONE;
    }

    /**
     * 关闭未保存文件时的三按钮提示框：保存 / 不保存 / 取消。
     */
    public static SaveChoice confirmSave(Window owner, Theme theme, String fileName) {
        Alert alert = new Alert(Alert.AlertType.NONE);
        alert.initOwner(owner);
        alert.initModality(Modality.APPLICATION_MODAL);
        alert.setTitle("未保存的更改");
        alert.setGraphic(null);

        ButtonType save = new ButtonType("保存", ButtonBar.ButtonData.YES);
        ButtonType discard = new ButtonType("不保存", ButtonBar.ButtonData.NO);
        ButtonType cancel = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(save, discard, cancel);

        DialogPane pane = alert.getDialogPane();
        pane.setHeaderText(null);
        pane.setContent(buildContent("是否保存对“" + fileName + "”的更改？",
                "如果不保存，你所做的更改将会丢失。", "question"));
        Theme.apply(pane, theme);
        styleButtons(pane, save, cancel);

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isEmpty()) {
            return SaveChoice.CANCEL;
        }
        ButtonBar.ButtonData data = result.get().getButtonData();
        if (data == ButtonBar.ButtonData.YES) {
            return SaveChoice.SAVE;
        }
        if (data == ButtonBar.ButtonData.NO) {
            return SaveChoice.DISCARD;
        }
        return SaveChoice.CANCEL;
    }

    /**
     * 单行文本输入框。取消或关闭窗口时返回空。
     */
    public static Optional<String> prompt(Window owner, Theme theme, String title, String header,
                                          String initialValue, String okText, String cancelText) {
        Dialog<String> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle(title);
        dialog.setGraphic(null);

        ButtonType ok = new ButtonType(okText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(cancelText, ButtonBar.ButtonData.CANCEL_CLOSE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().setAll(ok, cancel);
        pane.setHeaderText(null);

        Label headerLabel = new Label(header);
        headerLabel.getStyleClass().add("dialog-header");
        headerLabel.setWrapText(true);

        TextField field = new TextField(initialValue == null ? "" : initialValue);
        field.setPrefWidth(360);
        VBox.setVgrow(field, Priority.NEVER);

        VBox content = new VBox(12, headerLabel, field);
        content.setPadding(new Insets(4, 0, 0, 0));
        pane.setContent(content);

        Theme.apply(pane, theme);
        styleButtons(pane, ok, cancel);

        Node okButton = pane.lookupButton(ok);
        field.setOnAction(e -> {
            if (!okButton.isDisabled()) {
                ((Button) okButton).fire();
            }
        });
        Platform.runLater(() -> {
            field.requestFocus();
            field.selectAll();
        });

        dialog.setResultConverter(bt -> {
            if (bt == ok) {
                return field.getText();
            }
            return null;
        });
        return Optional.ofNullable(dialog.showAndWait().orElse(null));
    }

    private static VBox buildContent(String header, String message, String kind) {
        VBox box = new VBox(8);
        box.getStyleClass().add("dialog-content");
        if (header != null && !header.isBlank()) {
            Label headerLabel = new Label(header);
            headerLabel.getStyleClass().add("dialog-header");
            headerLabel.setWrapText(true);
            headerLabel.setMaxWidth(460);
            box.getChildren().add(headerLabel);
        }
        if (message != null && !message.isBlank()) {
            Label messageLabel = new Label(message);
            messageLabel.getStyleClass().add("dialog-message");
            if ("error".equals(kind)) {
                messageLabel.getStyleClass().add("dialog-message-error");
            }
            messageLabel.setWrapText(true);
            messageLabel.setMaxWidth(460);
            box.getChildren().add(messageLabel);
        }
        return box;
    }

    private static void styleButtons(DialogPane pane, ButtonType defaultButton, ButtonType cancelButton) {
        Node defaultNode = pane.lookupButton(defaultButton);
        if (defaultNode != null) {
            defaultNode.getStyleClass().add("primary");
            if (defaultNode instanceof Button button) {
                button.setDefaultButton(true);
            }
        }
        Node cancelNode = pane.lookupButton(cancelButton);
        if (cancelNode instanceof Button button) {
            button.setCancelButton(true);
        }
        // 使按钮区宽度跟随内容，避免长文本把按钮挤到屏幕外
        pane.setMinWidth(Region.USE_PREF_SIZE);
    }
}
