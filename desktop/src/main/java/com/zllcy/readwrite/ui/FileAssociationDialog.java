package com.zllcy.readwrite.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 文件关联设置对话框：勾选需要关联到 ZLLCY READ WRITE 的文本文件后缀。 */
public final class FileAssociationDialog {
    private FileAssociationDialog() {
    }

    public static void show(Window owner, Theme theme) {
        if (!FileAssociations.isSupported()) {
            Dialogs.info(owner, theme, "文件关联", null, "仅 Windows 支持文件关联设置。");
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("文件关联");
        dialog.setGraphic(null);

        VBox content = new VBox(12);
        content.setPrefWidth(520);

        Label title = new Label("文件关联");
        title.getStyleClass().add("dialog-header");
        Label subtitle = new Label("勾选要关联的后缀（仅影响当前用户，无需管理员权限）");
        subtitle.getStyleClass().add("dialog-message");
        subtitle.setWrapText(true);

        Map<String, CheckBox> boxes = new LinkedHashMap<>();
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(10);
        grid.getStyleClass().add("assoc-grid");
        int columns = 3;
        for (int c = 0; c < columns; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / columns);
            grid.getColumnConstraints().add(cc);
        }
        Set<String> associated = FileAssociations.associatedExtensions();
        boolean noneAssociated = associated.isEmpty();
        List<String> exts = FileAssociations.extensions();
        for (int i = 0; i < exts.size(); i++) {
            String ext = exts.get(i);
            CheckBox cb = new CheckBox("." + ext);
            cb.setMaxWidth(Double.MAX_VALUE);
            // 尚未关联任何后缀时默认全选，方便一键建立关联。
            cb.setSelected(noneAssociated || associated.contains(ext));
            boxes.put(ext, cb);
            grid.add(cb, i % columns, i / columns);
        }

        CheckBox selectAll = new CheckBox("全选");
        Label countLabel = new Label();
        countLabel.getStyleClass().add("dialog-message");
        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        HBox topRow = new HBox(8, selectAll, topSpacer, countLabel);
        topRow.setAlignment(Pos.CENTER_LEFT);

        boolean[] syncing = {false};
        Runnable updateSummary = () -> {
            int selected = 0;
            for (CheckBox cb : boxes.values()) {
                if (cb.isSelected()) {
                    selected++;
                }
            }
            int total = boxes.size();
            syncing[0] = true;
            selectAll.setIndeterminate(selected > 0 && selected < total);
            selectAll.setSelected(selected == total);
            syncing[0] = false;
            countLabel.setText("已选 " + selected + " 项 · 当前已关联 "
                    + FileAssociations.associatedCount() + " 项");
        };
        for (CheckBox cb : boxes.values()) {
            cb.selectedProperty().addListener((obs, old, value) -> {
                if (!syncing[0]) {
                    updateSummary.run();
                }
            });
        }
        selectAll.selectedProperty().addListener((obs, old, value) -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            for (CheckBox cb : boxes.values()) {
                cb.setSelected(value);
            }
            syncing[0] = false;
            updateSummary.run();
        });
        updateSummary.run();

        Label hint = new Label("关联后双击这些文件将直接以 " + MainWindow.APP_NAME
                + " 打开，并使用本程序的文件图标；取消关联时尽量恢复之前的默认程序。");
        hint.getStyleClass().add("dialog-message");
        hint.setWrapText(true);

        Label status = new Label("");
        status.getStyleClass().add("dialog-message");
        status.setWrapText(true);
        status.setMinHeight(18);

        Button linkBtn = new Button("关联所选", Icons.icon("check", 14));
        linkBtn.getStyleClass().add("primary");
        Button unlinkBtn = new Button("取消所选关联", Icons.icon("close", 14));
        HBox actions = new HBox(10, linkBtn, unlinkBtn);
        actions.setAlignment(Pos.CENTER_LEFT);

        Runnable syncToRegistry = () -> {
            Set<String> current = FileAssociations.associatedExtensions();
            syncing[0] = true;
            for (Map.Entry<String, CheckBox> entry : boxes.entrySet()) {
                entry.getValue().setSelected(current.contains(entry.getKey()));
            }
            syncing[0] = false;
            updateSummary.run();
        };

        linkBtn.setOnAction(e -> {
            List<String> selected = selectedExtensions(boxes);
            if (selected.isEmpty()) {
                status.setText("请先勾选后缀。");
                return;
            }
            try {
                int count = FileAssociations.register(selected);
                syncToRegistry.run();
                status.setText("已关联 " + count + " 个后缀，并设为默认打开程序。");
            } catch (Exception ex) {
                status.setText("关联失败：" + ex.getMessage());
            }
        });
        unlinkBtn.setOnAction(e -> {
            List<String> selected = selectedExtensions(boxes);
            if (selected.isEmpty()) {
                status.setText("请先勾选后缀。");
                return;
            }
            try {
                int count = FileAssociations.unregister(selected);
                syncToRegistry.run();
                status.setText(count > 0
                        ? "已取消 " + count + " 个后缀关联，并恢复原默认程序。"
                        : "所选后缀未关联到 " + MainWindow.APP_NAME + "。");
            } catch (Exception ex) {
                status.setText("取消关联失败：" + ex.getMessage());
            }
        });

        content.getChildren().addAll(title, subtitle, topRow, grid, hint, status, actions);
        dialog.getDialogPane().setContent(content);
        ButtonType close = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(close);
        Theme.apply(dialog.getDialogPane(), theme);
        dialog.showAndWait();
    }

    private static List<String> selectedExtensions(Map<String, CheckBox> boxes) {
        return boxes.entrySet().stream()
                .filter(entry -> entry.getValue().isSelected())
                .map(Map.Entry::getKey)
                .toList();
    }
}
