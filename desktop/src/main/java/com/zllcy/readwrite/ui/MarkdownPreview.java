package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.markdown.MarkdownBlock;
import com.zllcy.readwrite.markdown.MarkdownInline;
import com.zllcy.readwrite.markdown.MarkdownParser;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Markdown 阅读预览：把 {@link MarkdownParser} 生成的 AST 渲染为 JavaFX 节点。
 * 只展示安全文本与本地图片，不加载远程资源，也不执行原始 HTML。
 */
public final class MarkdownPreview extends ScrollPane {
    /** 与语法高亮一致：超长文档暂停实时预览，避免输入卡顿。 */
    public static final int MAX_PREVIEW_LENGTH = 500_000;

    private final VBox content = new VBox();
    private Path baseDirectory;
    private String lastText;

    public MarkdownPreview() {
        getStyleClass().add("markdown-preview-pane");
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);

        content.getStyleClass().add("markdown-preview");
        content.setFillWidth(true);
        setContent(content);
    }

    /** Markdown 图片与相对链接的基准目录（通常是当前文件所在目录）。 */
    public void setBaseDirectory(Path baseDirectory) {
        if (!Objects.equals(this.baseDirectory, baseDirectory)) {
            this.baseDirectory = baseDirectory;
            // 基准目录变化会影响本地图片解析，下一次 setMarkdown 需要重新渲染。
            this.lastText = null;
        }
    }

    public void setMarkdown(String text) {
        String source = text == null ? "" : text;
        if (source.equals(lastText)) {
            return;
        }
        lastText = source;
        content.getChildren().clear();
        if (source.length() > MAX_PREVIEW_LENGTH) {
            Label hint = new Label("文档超过 " + (MAX_PREVIEW_LENGTH / 1000) + " 千字符，已暂停 Markdown 预览。");
            hint.getStyleClass().add("md-empty");
            hint.setWrapText(true);
            content.getChildren().add(hint);
            return;
        }
        List<MarkdownBlock> blocks = MarkdownParser.parse(source);
        if (blocks.isEmpty()) {
            Label hint = new Label("空的 Markdown 文档");
            hint.getStyleClass().add("md-empty");
            content.getChildren().add(hint);
            return;
        }
        for (MarkdownBlock block : blocks) {
            Node node = renderBlock(block);
            if (node != null) {
                content.getChildren().add(node);
            }
        }
    }

    private Node renderBlock(MarkdownBlock block) {
        if (block instanceof MarkdownBlock.Heading heading) {
            String levelClass = "md-h" + heading.level();
            TextFlow flow = inlineFlow(heading.inlines(), "md-heading-block", levelClass);
            flow.getStyleClass().add(levelClass);
            return flow;
        }
        if (block instanceof MarkdownBlock.Paragraph paragraph) {
            if (paragraph.inlines().isEmpty()) {
                return null;
            }
            return inlineFlow(paragraph.inlines(), "md-paragraph");
        }
        if (block instanceof MarkdownBlock.CodeBlock codeBlock) {
            VBox wrap = new VBox();
            wrap.getStyleClass().add("md-code-wrap");
            if (!codeBlock.language().isEmpty()) {
                Label language = new Label(codeBlock.language());
                language.getStyleClass().add("md-code-lang");
                wrap.getChildren().add(language);
            }
            Label code = new Label(codeBlock.code().isEmpty() ? " " : codeBlock.code());
            code.getStyleClass().add("md-code-block");
            code.setWrapText(true);
            code.setMaxWidth(Double.MAX_VALUE);
            wrap.getChildren().add(code);
            return wrap;
        }
        if (block instanceof MarkdownBlock.BlockQuote quote) {
            VBox box = new VBox();
            box.getStyleClass().add("md-blockquote");
            for (MarkdownBlock child : quote.blocks()) {
                Node node = renderBlock(child);
                if (node != null) {
                    box.getChildren().add(node);
                }
            }
            return box;
        }
        if (block instanceof MarkdownBlock.ListBlock list) {
            return renderList(list);
        }
        if (block instanceof MarkdownBlock.ThematicBreak) {
            Region rule = new Region();
            rule.getStyleClass().add("md-hr-block");
            rule.setMaxWidth(Double.MAX_VALUE);
            return rule;
        }
        if (block instanceof MarkdownBlock.Table table) {
            return renderTable(table);
        }
        return null;
    }

    private Node renderList(MarkdownBlock.ListBlock list) {
        VBox listBox = new VBox();
        listBox.getStyleClass().add("md-list");
        int number = list.startNumber();
        for (MarkdownBlock.ListItem item : list.items()) {
            HBox row = new HBox();
            row.getStyleClass().add("md-list-item");
            row.setAlignment(Pos.TOP_LEFT);

            Label marker = new Label();
            marker.getStyleClass().add("md-list-marker");
            marker.setMinWidth(22);
            if (item.task()) {
                marker.setText(item.checked() ? "☑" : "☐");
                marker.getStyleClass().add("md-task-marker");
            } else if (list.ordered()) {
                marker.setText(number + ".");
            } else {
                marker.setText("•");
            }
            if (list.ordered()) {
                number++;
            }

            VBox itemContent = new VBox();
            itemContent.getStyleClass().add("md-list-item-content");
            itemContent.setMaxWidth(Double.MAX_VALUE);
            for (MarkdownBlock child : item.blocks()) {
                Node node = renderBlock(child);
                if (node != null) {
                    itemContent.getChildren().add(node);
                }
            }
            HBox.setHgrow(itemContent, Priority.ALWAYS);
            row.getChildren().addAll(marker, itemContent);
            listBox.getChildren().add(row);
        }
        return listBox;
    }

    private Node renderTable(MarkdownBlock.Table table) {
        int columns = table.header().size();
        if (columns == 0) {
            return null;
        }
        GridPane grid = new GridPane();
        grid.getStyleClass().add("md-table");
        for (int col = 0; col < columns; col++) {
            ColumnConstraints constraints = new ColumnConstraints();
            constraints.setPercentWidth(100.0 / columns);
            constraints.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(constraints);
            TextFlow headCell = inlineFlow(table.header().get(col), "md-table-cell", "md-table-head-cell");
            headCell.setMaxWidth(Double.MAX_VALUE);
            grid.add(headCell, col, 0);
        }
        for (int row = 0; row < table.rows().size(); row++) {
            List<List<MarkdownInline>> cells = table.rows().get(row);
            for (int col = 0; col < columns; col++) {
                List<MarkdownInline> cellInlines = col < cells.size() ? cells.get(col) : List.of();
                TextFlow cell = inlineFlow(cellInlines, "md-table-cell");
                cell.setMaxWidth(Double.MAX_VALUE);
                grid.add(cell, col, row + 1);
            }
        }
        return grid;
    }

    private TextFlow inlineFlow(List<MarkdownInline> inlines, String... blockClasses) {
        TextFlow flow = new TextFlow();
        flow.getStyleClass().addAll(blockClasses);
        flow.setMaxWidth(Double.MAX_VALUE);
        for (MarkdownInline inline : inlines) {
            appendInline(flow, inline, List.of(), false, false, blockClasses);
        }
        return flow;
    }

    private void appendInline(TextFlow flow, MarkdownInline inline, List<String> inherited,
                              boolean strike, boolean underline, String... blockClasses) {
        if (inline instanceof MarkdownInline.Text text) {
            addText(flow, text.text(), inherited, strike, underline, blockClasses);
            return;
        }
        if (inline instanceof MarkdownInline.Code code) {
            List<String> styles = new ArrayList<>(inherited);
            styles.add("md-code-inline");
            addText(flow, code.text(), styles, strike, underline, blockClasses);
            return;
        }
        if (inline instanceof MarkdownInline.Emphasis emphasis) {
            List<String> styles = new ArrayList<>(inherited);
            if (emphasis.strong()) {
                styles.add("md-bold");
            }
            if (emphasis.italic()) {
                styles.add("md-italic");
            }
            for (MarkdownInline child : emphasis.children()) {
                appendInline(flow, child, styles, strike, underline, blockClasses);
            }
            return;
        }
        if (inline instanceof MarkdownInline.Strikethrough strikethrough) {
            for (MarkdownInline child : strikethrough.children()) {
                appendInline(flow, child, inherited, true, underline, blockClasses);
            }
            return;
        }
        if (inline instanceof MarkdownInline.LineBreak) {
            Text br = new Text("\n");
            br.getStyleClass().add("md-text");
            flow.getChildren().add(br);
            return;
        }
        if (inline instanceof MarkdownInline.Link link) {
            if (link.image()) {
                Node imageNode = tryLocalImage(link);
                if (imageNode != null) {
                    flow.getChildren().add(imageNode);
                    return;
                }
                String alt = plainText(link.children());
                List<String> styles = new ArrayList<>(inherited);
                styles.add("md-image");
                int before = flow.getChildren().size();
                addText(flow, "[图片" + (alt.isEmpty() ? "" : "：" + alt) + "]", styles, strike, underline,
                        blockClasses);
                attachLinkBehavior(flow, before, link.url());
                return;
            }
            List<String> styles = new ArrayList<>(inherited);
            styles.add("md-link");
            int before = flow.getChildren().size();
            if (link.children().isEmpty()) {
                addText(flow, link.url(), styles, strike, true, blockClasses);
            } else {
                for (MarkdownInline child : link.children()) {
                    appendInline(flow, child, styles, strike, true, blockClasses);
                }
            }
            attachLinkBehavior(flow, before, link.url());
        }
    }

    private void addText(TextFlow flow, String value, List<String> classes, boolean strike,
                         boolean underline, String... blockClasses) {
        if (value.isEmpty()) {
            return;
        }
        Text node = new Text(value);
        node.getStyleClass().add("md-text");
        node.getStyleClass().addAll(classes);
        if (blockClasses != null) {
            for (String blockClass : blockClasses) {
                if (blockClass != null && blockClass.length() == 5 && blockClass.startsWith("md-h")
                        && blockClass.charAt(4) >= '1' && blockClass.charAt(4) <= '6') {
                    node.getStyleClass().add(blockClass);
                }
            }
        }
        node.setStrikethrough(strike);
        node.setUnderline(underline);
        flow.getChildren().add(node);
    }

    private void attachLinkBehavior(TextFlow flow, int fromIndex, String url) {
        if (url == null || url.isEmpty()) {
            return;
        }
        Tooltip tooltip = new Tooltip(url);
        for (int i = fromIndex; i < flow.getChildren().size(); i++) {
            Node node = flow.getChildren().get(i);
            node.setCursor(javafx.scene.Cursor.HAND);
            node.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY) {
                    openLink(url);
                }
            });
            Tooltip.install(node, tooltip);
        }
    }

    private void openLink(String url) {
        try {
            String trimmed = url.trim();
            if (trimmed.startsWith("#")) {
                return;
            }
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme != null && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")
                    || scheme.equalsIgnoreCase("mailto"))) {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(uri);
                }
                return;
            }
            if (scheme == null && baseDirectory != null) {
                Path target = baseDirectory.resolve(trimmed).normalize();
                if (Files.isRegularFile(target) && Desktop.isDesktopSupported()
                        && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    Desktop.getDesktop().open(target.toFile());
                }
            }
        } catch (Exception ignored) {
            // 链接格式不合法或系统不支持打开时静默忽略，不影响阅读。
        }
    }

    private Node tryLocalImage(MarkdownInline.Link link) {
        String url = link.url().trim();
        if (url.isEmpty() || url.contains("://") || url.startsWith("data:")) {
            return null;
        }
        Path path = null;
        try {
            if (url.startsWith("file:")) {
                path = Paths.get(URI.create(url));
            } else if (baseDirectory != null) {
                path = baseDirectory.resolve(url).normalize();
            }
        } catch (RuntimeException e) {
            return null;
        }
        if (path == null || !Files.isRegularFile(path)) {
            return null;
        }
        try {
            Image image = new Image(path.toUri().toString());
            if (image.isError() || image.getWidth() <= 0) {
                return null;
            }
            ImageView view = new ImageView(image);
            view.getStyleClass().add("md-image-view");
            view.setPreserveRatio(true);
            view.setSmooth(true);
            view.setFitWidth(Math.min(560, Math.max(160, image.getWidth())));
            String alt = plainText(link.children());
            Tooltip.install(view, new Tooltip(alt.isEmpty() ? path.getFileName().toString() : alt));
            return view;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String plainText(List<MarkdownInline> inlines) {
        StringBuilder sb = new StringBuilder();
        for (MarkdownInline inline : inlines) {
            if (inline instanceof MarkdownInline.Text text) {
                sb.append(text.text());
            } else if (inline instanceof MarkdownInline.Code code) {
                sb.append(code.text());
            } else if (inline instanceof MarkdownInline.Emphasis emphasis) {
                sb.append(plainText(emphasis.children()));
            } else if (inline instanceof MarkdownInline.Strikethrough strike) {
                sb.append(plainText(strike.children()));
            } else if (inline instanceof MarkdownInline.Link link) {
                sb.append(plainText(link.children()));
            }
        }
        return sb.toString();
    }
}
