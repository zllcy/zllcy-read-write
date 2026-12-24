package com.zllcy.readwrite.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * 没有打开任何标签页时显示的欢迎页：快捷操作与最近打开的文件。
 */
public final class WelcomePane extends StackPane {
    private static final int MAX_RECENT_SHOWN = 4;

    private final VBox recentBox = new VBox(6);
    private final Button clearButton = new Button("清除记录");
    private final Label emptyRecentLabel = new Label("暂无最近文件");
    private final Consumer<Path> onOpenRecent;

    public WelcomePane(Runnable onNew, Runnable onOpenFile, Runnable onOpenFolder, Runnable onBookshelf,
                       Consumer<Path> onOpenRecent, Runnable onClearRecent) {
        this.onOpenRecent = onOpenRecent;

        getStyleClass().add("welcome");
        setAlignment(Pos.CENTER);

        StackPane logo = new StackPane(AppIcon.imageView(76));
        logo.getStyleClass().add("welcome-logo");

        Label title = new Label(MainWindow.APP_NAME);
        title.getStyleClass().add("welcome-title");
        Label subtitle = new Label("本地文本中心 · 阅读 · 编辑 · 笔记");
        subtitle.getStyleClass().add("welcome-subtitle");
        Label badge = new Label("多格式支持");
        badge.getStyleClass().add("welcome-badge");

        Button newButton = actionButton("新建文件", "file-plus", "primary");
        newButton.setOnAction(e -> onNew.run());
        Button openFileButton = actionButton("打开文件", "folder-open", null);
        openFileButton.setOnAction(e -> onOpenFile.run());
        Button openFolderButton = actionButton("打开文件夹", "sidebar", null);
        openFolderButton.setOnAction(e -> onOpenFolder.run());
        Button bookshelfButton = actionButton("书架", "bookshelf", "shelf-action");
        bookshelfButton.setOnAction(e -> onBookshelf.run());
        HBox actions = new HBox(10, newButton, openFileButton, openFolderButton, bookshelfButton);
        actions.setAlignment(Pos.CENTER);
        actions.getStyleClass().add("welcome-actions");

        Label sectionTitle = new Label("最近打开");
        sectionTitle.getStyleClass().add("section-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        clearButton.getStyleClass().add("link-button");
        clearButton.setFocusTraversable(false);
        clearButton.setOnAction(e -> onClearRecent.run());
        HBox recentHeader = new HBox(8, sectionTitle, spacer, clearButton);
        recentHeader.setAlignment(Pos.CENTER_LEFT);

        emptyRecentLabel.getStyleClass().add("welcome-empty");

        VBox recentSection = new VBox(6, recentHeader, emptyRecentLabel, recentBox);
        recentSection.getStyleClass().add("welcome-recent");

        Label hint = new Label("提示：可以把文件或文件夹直接拖到窗口中打开");
        hint.getStyleClass().add("welcome-hint");

        VBox card = new VBox(0, logo, title, subtitle, badge, actions, recentSection, hint);
        card.getStyleClass().add("welcome-card");
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(580);
        card.setPrefWidth(560);
        card.setFillWidth(true);
        VBox.setMargin(recentSection, new Insets(28, 0, 0, 0));
        VBox.setMargin(hint, new Insets(22, 0, 0, 0));
        VBox.setMargin(badge, new Insets(12, 0, 0, 0));
        VBox.setMargin(actions, new Insets(26, 0, 0, 0));

        StackPane cardHolder = new StackPane(card);
        cardHolder.setAlignment(Pos.CENTER);
        cardHolder.setPadding(new Insets(20));
        cardHolder.getStyleClass().add("welcome-holder");

        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(cardHolder);
        scroll.getStyleClass().add("welcome-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setPannable(true);
        scroll.viewportBoundsProperty().addListener((obs, oldBounds, newBounds) ->
                cardHolder.setMinHeight(newBounds.getHeight()));

        getChildren().add(scroll);
        setRecentFiles(List.of());
    }

    private Button actionButton(String text, String iconName, String extraClass) {
        Button button = new Button(text);
        button.setGraphic(Icons.icon(iconName, 16));
        button.getStyleClass().add("welcome-action");
        if (extraClass != null) {
            button.getStyleClass().add(extraClass);
        }
        button.setGraphicTextGap(8);
        button.setMinWidth(108);
        button.setFocusTraversable(true);
        return button;
    }

    /**
     * 更新“最近打开”列表，已不存在的文件会被过滤掉。
     */
    public void setRecentFiles(List<Path> files) {
        recentBox.getChildren().clear();
        int shown = 0;
        if (files != null) {
            for (Path file : files) {
                if (shown >= MAX_RECENT_SHOWN) {
                    break;
                }
                if (file == null || !Files.isRegularFile(file)) {
                    continue;
                }
                recentBox.getChildren().add(createRecentItem(file));
                shown++;
            }
        }
        boolean hasRecent = shown > 0;
        emptyRecentLabel.setVisible(!hasRecent);
        emptyRecentLabel.setManaged(!hasRecent);
        clearButton.setVisible(hasRecent);
        clearButton.setManaged(hasRecent);
    }

    private Node createRecentItem(Path file) {
        Label name = new Label(file.getFileName() != null ? file.getFileName().toString() : file.toString());
        name.getStyleClass().add("recent-name");
        Label path = new Label(file.getParent() != null ? file.getParent().toString() : file.toString());
        path.getStyleClass().add("recent-path");
        path.setTextOverrun(OverrunStyle.CENTER_ELLIPSIS);
        path.setMaxWidth(440);
        VBox textBox = new VBox(2, name, path);
        textBox.setAlignment(Pos.CENTER_LEFT);

        Button button = new Button();
        button.setGraphic(textBox);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.getStyleClass().add("recent-item");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setTooltip(new Tooltip(file.toString()));
        button.setOnAction(e -> onOpenRecent.accept(file));
        return button;
    }
}
