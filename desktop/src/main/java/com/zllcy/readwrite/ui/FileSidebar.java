package com.zllcy.readwrite.ui;

import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * 左侧文件树侧边栏：打开文件夹、懒加载目录、双击打开文件、新建文件、刷新与常用右键操作。
 */
public final class FileSidebar extends VBox {
    private static final Set<String> IGNORED_DIRS = Set.of(
            ".git", ".svn", ".hg", ".idea", ".gradle", "node_modules", "target", "build", "out", "__pycache__", ".venv");

    private final Consumer<Path> onOpenFile;
    private final Runnable onOpenFolder;
    private final Consumer<Path> onNewFileRequested;
    private final Consumer<Path> onRevealRequested;

    private final Label titleLabel = new Label("文件");
    private final Button newFileButton = new Button();
    private final Button refreshButton = new Button();
    private final TreeView<Path> treeView = new TreeView<>();
    private final VBox emptyState = new VBox();
    private Path rootFolder;

    public FileSidebar(Consumer<Path> onOpenFile,
                       Runnable onOpenFolder,
                       Consumer<Path> onNewFileRequested,
                       Consumer<Path> onRevealRequested) {
        this.onOpenFile = onOpenFile;
        this.onOpenFolder = onOpenFolder;
        this.onNewFileRequested = onNewFileRequested;
        this.onRevealRequested = onRevealRequested;

        getStyleClass().add("file-sidebar");
        setMinWidth(180);
        setPrefWidth(270);
        setMaxWidth(420);

        titleLabel.getStyleClass().add("sidebar-title");
        titleLabel.setMaxWidth(Double.MAX_VALUE);
        titleLabel.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
        HBox.setHgrow(titleLabel, Priority.ALWAYS);

        newFileButton.setGraphic(Icons.icon("plus", 16));
        newFileButton.getStyleClass().add("icon-button");
        newFileButton.setTooltip(new Tooltip("在文件夹中新建文件"));
        newFileButton.setFocusTraversable(false);
        newFileButton.setOnAction(e -> {
            if (rootFolder != null) {
                onNewFileRequested.accept(rootFolder);
            }
        });

        refreshButton.setGraphic(Icons.icon("refresh", 15));
        refreshButton.getStyleClass().add("icon-button");
        refreshButton.setTooltip(new Tooltip("刷新文件树"));
        refreshButton.setFocusTraversable(false);
        refreshButton.setOnAction(e -> refresh());

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        HBox header = new HBox(4, titleLabel, newFileButton, refreshButton);
        header.getStyleClass().add("sidebar-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(8, 8, 8, 14));

        buildTreeView();
        buildEmptyState();

        StackPane content = new StackPane(treeView, emptyState);
        content.getStyleClass().add("sidebar-content");
        VBox.setVgrow(content, Priority.ALWAYS);

        getChildren().addAll(header, content);
        showEmptyState();
    }

    public Path rootFolder() {
        return rootFolder;
    }

    private void buildTreeView() {
        treeView.getStyleClass().add("folder-tree");
        treeView.setShowRoot(true);
        treeView.setCellFactory(view -> new PathTreeCell());

        treeView.addEventFilter(MouseEvent.MOUSE_CLICKED, event -> {
            if (event.getButton() != MouseButton.PRIMARY || event.getClickCount() != 2) {
                return;
            }
            TreeItem<Path> item = treeView.getSelectionModel().getSelectedItem();
            if (item == null || item.getValue() == null) {
                return;
            }
            Path path = item.getValue();
            if (Files.isDirectory(path)) {
                item.setExpanded(!item.isExpanded());
            } else {
                onOpenFile.accept(path);
            }
            event.consume();
        });

        treeView.setOnKeyPressed(event -> {
            if (event.getCode() != KeyCode.ENTER) {
                return;
            }
            TreeItem<Path> item = treeView.getSelectionModel().getSelectedItem();
            if (item == null || item.getValue() == null) {
                return;
            }
            if (Files.isDirectory(item.getValue())) {
                item.setExpanded(!item.isExpanded());
            } else {
                onOpenFile.accept(item.getValue());
            }
            event.consume();
        });

        treeView.setContextMenu(buildContextMenu());
    }

    private ContextMenu buildContextMenu() {
        MenuItem openItem = new MenuItem("打开");
        openItem.setOnAction(e -> {
            Path selected = selectedPath();
            if (selected != null && Files.isRegularFile(selected)) {
                onOpenFile.accept(selected);
            }
        });

        MenuItem newFileItem = new MenuItem("新建文件…");
        newFileItem.setOnAction(e -> {
            Path directory = targetDirectoryForNewFile();
            if (directory != null) {
                onNewFileRequested.accept(directory);
            }
        });

        MenuItem revealItem = new MenuItem("在资源管理器中显示");
        revealItem.setOnAction(e -> {
            Path selected = selectedPath();
            Path target = selected != null ? selected : rootFolder;
            if (target != null) {
                onRevealRequested.accept(target);
            }
        });

        MenuItem copyPathItem = new MenuItem("复制路径");
        copyPathItem.setOnAction(e -> {
            Path selected = selectedPath();
            Path target = selected != null ? selected : rootFolder;
            if (target != null) {
                ClipboardContent content = new ClipboardContent();
                content.putString(target.toString());
                Clipboard.getSystemClipboard().setContent(content);
            }
        });

        MenuItem refreshItem = new MenuItem("刷新");
        refreshItem.setOnAction(e -> refresh());

        ContextMenu menu = new ContextMenu(openItem, newFileItem, revealItem, copyPathItem,
                new SeparatorMenuItem(), refreshItem);
        menu.setOnShowing(e -> {
            Path selected = selectedPath();
            boolean hasRoot = rootFolder != null;
            openItem.setDisable(selected == null || !Files.isRegularFile(selected));
            newFileItem.setDisable(!hasRoot);
            revealItem.setDisable(!hasRoot);
            copyPathItem.setDisable(!hasRoot);
            refreshItem.setDisable(!hasRoot);
        });
        return menu;
    }

    private void buildEmptyState() {
        emptyState.getStyleClass().add("sidebar-empty");
        emptyState.setAlignment(Pos.CENTER);
        emptyState.setSpacing(10);
        emptyState.setPadding(new Insets(24));

        Node icon = Icons.icon("folder-open", 36);
        icon.getStyleClass().add("sidebar-empty-icon");
        Label hint = new Label("尚未打开文件夹");
        hint.getStyleClass().add("sidebar-empty-text");
        Button openButton = new Button("打开文件夹");
        openButton.getStyleClass().add("small-button");
        openButton.setOnAction(e -> onOpenFolder.run());
        emptyState.getChildren().addAll(icon, hint, openButton);
    }

    /**
     * 设置并显示文件夹根目录。传入 null 或非目录时清空。
     */
    public void setFolder(Path folder) {
        if (folder == null || !Files.isDirectory(folder)) {
            clearFolder();
            return;
        }
        rootFolder = folder.toAbsolutePath().normalize();
        String name = rootFolder.getFileName() != null ? rootFolder.getFileName().toString() : rootFolder.toString();
        titleLabel.setText(name);
        titleLabel.setTooltip(new Tooltip(rootFolder.toString()));

        PathTreeItem root = new PathTreeItem(rootFolder);
        root.setExpanded(true);
        treeView.setRoot(root);
        showTree();
    }

    public void refresh() {
        if (rootFolder != null) {
            setFolder(rootFolder);
        }
    }

    public void clearFolder() {
        rootFolder = null;
        titleLabel.setText("文件");
        titleLabel.setTooltip(null);
        treeView.setRoot(null);
        showEmptyState();
    }

    private void showTree() {
        treeView.setVisible(true);
        treeView.setManaged(true);
        emptyState.setVisible(false);
        emptyState.setManaged(false);
        newFileButton.setDisable(false);
        refreshButton.setDisable(false);
    }

    private void showEmptyState() {
        treeView.setVisible(false);
        treeView.setManaged(false);
        emptyState.setVisible(true);
        emptyState.setManaged(true);
        newFileButton.setDisable(true);
        refreshButton.setDisable(true);
    }

    private Path selectedPath() {
        TreeItem<Path> item = treeView.getSelectionModel().getSelectedItem();
        return item == null ? null : item.getValue();
    }

    private Path targetDirectoryForNewFile() {
        if (rootFolder == null) {
            return null;
        }
        Path selected = selectedPath();
        if (selected == null) {
            return rootFolder;
        }
        if (Files.isDirectory(selected)) {
            return selected;
        }
        Path parent = selected.getParent();
        return parent != null ? parent : rootFolder;
    }

    private static String nameOf(Path path) {
        Path fileName = path.getFileName();
        return fileName != null ? fileName.toString() : path.toString();
    }

    private static List<Path> listChildren(Path directory) {
        List<Path> entries = new ArrayList<>();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.forEach(path -> {
                String name = nameOf(path);
                if (Files.isDirectory(path) && IGNORED_DIRS.contains(name)) {
                    return;
                }
                entries.add(path);
            });
        } catch (IOException | SecurityException ignored) {
            // 无权限或目录已删除时展示为空
        }
        entries.sort(Comparator
                .comparing((Path p) -> !Files.isDirectory(p))
                .thenComparing(FileSidebar::nameOf, String.CASE_INSENSITIVE_ORDER));
        return entries;
    }

    /**
     * 懒加载目录节点。
     */
    private final class PathTreeItem extends TreeItem<Path> {
        private final boolean directory;
        private boolean loaded;

        PathTreeItem(Path path) {
            super(path);
            this.directory = Files.isDirectory(path);
        }

        @Override
        public boolean isLeaf() {
            return !directory;
        }

        @Override
        public ObservableList<TreeItem<Path>> getChildren() {
            if (!loaded) {
                loaded = true;
                if (directory) {
                    for (Path child : listChildren(getValue())) {
                        super.getChildren().add(new PathTreeItem(child));
                    }
                }
            }
            return super.getChildren();
        }
    }

    private final class PathTreeCell extends TreeCell<Path> {
        @Override
        protected void updateItem(Path item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setTooltip(null);
                return;
            }
            boolean directory = Files.isDirectory(item);
            Node icon = Icons.icon(directory ? "folder" : "file", 15);
            icon.getStyleClass().add(directory ? "tree-icon-folder" : "tree-icon-file");
            Label name = new Label(nameOf(item));
            name.getStyleClass().add("tree-label");
            name.setMaxWidth(170);
            HBox box = new HBox(6, icon, name);
            box.setAlignment(Pos.CENTER_LEFT);
            setText(null);
            setGraphic(box);
            setTooltip(new Tooltip(item.toString()));
        }
    }
}
