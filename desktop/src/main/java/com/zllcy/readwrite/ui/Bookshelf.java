package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.config.AppPaths;
import com.zllcy.readwrite.library.BookText;
import com.zllcy.readwrite.library.Library;
import com.zllcy.readwrite.library.Library.Book;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.scene.image.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;

final class Bookshelf {
    private static final int PAGE = 30;
    private static final String[] COLORS = {"#36566b","#946047","#496e62","#65547b","#405383","#875064"};
    private final Stage window = new Stage();
    private final BorderPane root = new BorderPane();
    private final Properties prefs = new Properties();
    private final Path settings = AppPaths.home().resolve("bookshelf.properties");
    private final TextField search = new TextField();
    private final ToggleGroup filter = new ToggleGroup();
    private final ShelfNotice notice = new ShelfNotice(this::cancel);
    private final Label count = new Label();
    private final Label scanned = new Label();
    private final FlowPane grid = new FlowPane(24,24);
    private final ScrollPane scroll = new ScrollPane(grid);
    private final HBox pager = new HBox(4);
    private final VBox shelf = new VBox(18);
    private final StackPane shelfView = new StackPane(shelf, notice);
    private List<Book> local = List.of(), remote = List.of();
    private Map<java.net.URI,Library> dav = Map.of();
    private BookCovers covers = new BookCovers();
    private String password = "";
    private final Path index=settings.resolveSibling("bookshelf.idx");
    private final javafx.animation.Timeline timer=new javafx.animation.Timeline(
            new javafx.animation.KeyFrame(javafx.util.Duration.minutes(1),e -> checkSchedule()));
    private long lastScan, lastAttempt;
    private boolean configuring, restored;
    private boolean credentialError;
    private Thread worker;
    private Runnable savePosition;
    private int page;

    private Theme theme;

    Bookshelf(Stage owner, Theme theme) {
        // Windows hides the minimize button on owned JavaFX stages.
        owner.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, e -> window.close());
        window.getIcons().setAll(owner.getIcons());
        window.setTitle("我的书架 · ZLLCY READ WRITE");
        Scene scene = new Scene(root, 990, 720);
        window.setScene(scene);
        setTheme(theme);
        window.setOnShown(e -> {
            applyTitleBar();
            Platform.runLater(this::applyTitleBar);
        });
        window.setMinWidth(720);
        window.setMinHeight(480);
        try {
            if (Files.exists(settings)) try (var in = Files.newInputStream(settings)) { prefs.load(in); }
            try { password=ShelfSettings.password(prefs); }
            catch(IOException ex) { credentialError=true; notice.error(ex.getMessage()); }
        } catch (IOException ex) { notice.error(ex.getMessage()); }
        Label title = new Label("我的书架");
        title.getStyleClass().add("shelf-title");
        count.getStyleClass().add("shelf-count");
        search.setPromptText("搜索书名、作者或格式");
        search.textProperty().addListener(o -> reset());
        HBox tabs = new HBox(3, category("全部书籍","bookshelf"), category("最近阅读","history"),
                category("本地目录","folder"), category("WebDAV","cloud"));
        tabs.getStyleClass().add("shelf-tabs");
        filter.selectToggle(filter.getToggles().getFirst());
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        Button settingsButton = button("刮削设置", this::configure);
        settingsButton.setGraphic(Icons.icon("sliders",16));
        settingsButton.getStyleClass().add("shelf-command");
        Button refresh = button("重新刮削", this::scan);
        refresh.setGraphic(Icons.icon("refresh",17));
        refresh.getStyleClass().addAll("shelf-command","shelf-refresh");
        refresh.disableProperty().bind(notice.busy());
        scanned.getStyleClass().add("setting-note");
        HBox header = row(title, count, space, scanned, settingsButton, refresh);
        Button clear = button("", () -> { search.clear(); search.requestFocus(); });
        clear.setAccessibleText("清空搜索");
        clear.setGraphic(Icons.icon("close",14));
        clear.getStyleClass().add("icon-button");
        clear.visibleProperty().bind(search.textProperty().isNotEmpty());
        var magnifier=Icons.icon("search",16);
        StackPane box = new StackPane(search,magnifier,clear);
        box.getStyleClass().add("shelf-search");
        StackPane.setAlignment(magnifier,Pos.CENTER_LEFT);
        StackPane.setMargin(magnifier,new Insets(0,0,0,12));
        StackPane.setAlignment(clear,Pos.CENTER_RIGHT);
        StackPane.setMargin(clear,new Insets(0,5,0,0));
        box.setMinWidth(150);
        box.setPrefWidth(300);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        pager.getStyleClass().add("shelf-pager");
        pager.setAlignment(Pos.CENTER);
        pager.setMaxWidth(Region.USE_PREF_SIZE);
        pager.managedProperty().bind(pager.visibleProperty());
        shelf.setAlignment(Pos.TOP_CENTER);
        shelf.getChildren().addAll(header,row(tabs,gap,box),scroll,pager);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        scroll.getStyleClass().add("shelf-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        grid.setPadding(new Insets(12));
        grid.setAlignment(Pos.TOP_LEFT);
        grid.setMinWidth(0);
        grid.setPrefWrapLength(600);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color:-color-bg");
        StackPane.setAlignment(notice,Pos.BOTTOM_CENTER);
        StackPane.setMargin(notice,new Insets(0,0,64,0));
        root.setCenter(shelfView);
        timer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        window.setOnHidden(e -> { timer.stop(); cancel(); back(); notice.clear(); covers.invalidatePage(); });
        render();
    }

    void setTheme(Theme theme) {
        this.theme = theme;
        Theme.apply(window.getScene(), theme);
        applyTitleBar();
    }

    private void applyTitleBar() {
        if (window.isShowing()) WindowAppearance.apply(window, theme);
    }

    void show() {
        if (!window.isShowing()) {
            window.setMaximized(true);
            window.show();
            if (!restored) {
                restored=true;
                restoreIndex();
            }
            render();
            if (lastScan==0) autoScan();
            else checkSchedule();
            timer.playFromStart();
        }
        window.setIconified(false);
        window.toFront();
    }

    private String source() {
        return String.join("\0",value("local"),value("url"),value("path"),value("user"),value("sourceRevision"));
    }

    private void restoreIndex() {
        if (credentialError || !Files.isRegularFile(index)) return;
        try {
            var snapshot=Library.loadIndex(index,source(),value("url"),value("path"),value("user"),password);
            if (snapshot==null) return;
            local=snapshot.local();
            remote=snapshot.remote().books();
            dav=snapshot.remote().clients();
            lastScan=snapshot.time();
        } catch (Exception ignored) { /* Rebuild incompatible or incomplete indexes. */ }
    }

    private void completed(List<String> errors) {
        if (errors.isEmpty() && !credentialError) lastScan=System.currentTimeMillis();
        reset();
        scanStatus(credentialError?"请在刮削设置中重新输入 WebDAV 密码":"",errors);
        if (!errors.isEmpty() || credentialError) return;
        recent.clear();
        try {
            Library.saveIndex(index,source(),lastScan,local,new Library.Scan(remote,dav,List.of()));
        } catch (IOException ex) { notice.error("书架缓存保存失败 · "+ex.getMessage()); }
    }

    enum ScanUnit {
        MINUTES("分钟",1), HOURS("小时",60), DAYS("天",1440);

        final String label;
        final int factor;

        ScanUnit(String label,int factor) {
            this.label=label;
            this.factor=factor;
        }

        static ScanUnit display(int total) {
            if (total>0 && total%DAYS.factor==0) return DAYS;
            if (total>0 && total%HOURS.factor==0) return HOURS;
            return MINUTES;
        }

        int toMinutes(String text) {
            int n=minutes(text);
            return n<0 || n>525600/factor ? -1 : n*factor;
        }

        @Override public String toString() { return label; }
    }

    static int minutes(String text) {
        try {
            int n=Integer.parseInt(text.strip());
            return n>=0 && n<=525600?n:-1;
        } catch (NumberFormatException ex) { return -1; }
    }

    private int interval() { return Math.max(0,minutes(value("scanMinutes"))); }

    private void checkSchedule() {
        int period=interval();
        if (period>0 && !configuring && worker==null && savePosition==null && window.isShowing()
                && System.currentTimeMillis()-Math.max(lastScan,lastAttempt)>=period*60000L) autoScan();
    }

    private void autoScan() {
        if (!value("url").isBlank() && !credentialError) scan();
        else if (!value("local").isBlank()) scanLocal();
    }

    private ToggleButton category(String name,String icon) {
        ToggleButton tab=new ToggleButton(name,Icons.icon(icon,16));
        tab.setToggleGroup(filter);
        tab.setMinWidth(Region.USE_PREF_SIZE);
        tab.setOnAction(e -> {
            if (!tab.isSelected()) tab.setSelected(true);
            else reset();
        });
        return tab;
    }

    private static Button button(String name, Runnable action) {
        Button button = new Button(name);
        button.setOnAction(e -> action.run());
        return button;
    }

    private static HBox row(javafx.scene.Node... nodes) {
        HBox box = new HBox(12,nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private String value(String key) { return prefs.getProperty(key,""); }

    private void persist() {
        try {
            ShelfSettings.write(settings,prefs);
        } catch (IOException ex) { notice.error("保存书架失败 " + ex.getMessage()); }
    }

    private static HBox settingHeader(String icon,String title,Control action) {
        Label label=new Label(title,Icons.icon(icon,17));
        label.getStyleClass().add("setting-title");
        Region space=new Region();
        HBox.setHgrow(space,Priority.ALWAYS);
        return row(label,space,action);
    }

    private static VBox settingSection(javafx.scene.Node... children) {
        VBox box=new VBox(10,children);
        box.getStyleClass().add("setting-section");
        return box;
    }

    private static final class DirectoryFields extends VBox {
        private final List<TextField> inputs = new ArrayList<>();
        private final boolean local;

        DirectoryFields(String saved, boolean local) {
            super(8);
            this.local = local;
            Button add=button("＋ 添加目录", () -> addPath("").requestFocus());
            add.getStyleClass().add("setting-link");
            if (local) getChildren().add(settingHeader("folder","本地目录",add));
            else {
                Label roots=new Label("根目录");
                HBox.setHgrow(roots,Priority.ALWAYS);
                roots.setMaxWidth(Double.MAX_VALUE);
                getChildren().add(row(roots,add));
            }
            Library.directories(saved).forEach(this::addPath);
            if (inputs.isEmpty()) addPath("");
        }

        private TextField addPath(String path) {
            TextField input = new TextField(path);
            input.setPromptText(local ? "输入或选择目录，自动包含子目录" : "例如 /Books，全部留空时扫描服务根目录");
            HBox.setHgrow(input, Priority.ALWAYS);
            HBox line = row(input);
            if (local) {
                line.getChildren().add(button("浏览…", () -> {
                    File file = new DirectoryChooser().showDialog(getScene().getWindow());
                    if (file != null) input.setText(file.getAbsolutePath());
                }));
            }
            Button remove=button("", () -> {
                if (inputs.size() == 1) {
                    input.clear();
                    input.requestFocus();
                } else {
                    inputs.remove(input);
                    getChildren().remove(line);
                }
            });
            remove.setGraphic(Icons.icon("close",14));
            remove.setAccessibleText("移除目录");
            remove.setTooltip(new Tooltip("移除目录"));
            remove.getStyleClass().add("setting-remove");
            line.getChildren().add(remove);
            inputs.add(input);
            getChildren().add(line);
            return input;
        }

        String paths() {
            return String.join("\n", inputs.stream().map(TextField::getText).map(String::strip)
                    .filter(path -> !path.isEmpty()).distinct().toList());
        }
    }

    private void configure() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(window);
        dialog.setTitle("书架 · 刮削设置");
        var panel = dialog.getDialogPane();
        Theme.apply(panel, theme);
        panel.getStyleClass().add("shelf-settings");
        dialog.setOnShown(e -> {
            if (panel.getScene().getWindow() instanceof Stage stage) WindowAppearance.apply(stage,theme);
        });
        DirectoryFields folder = new DirectoryFields(value("local"), true);
        TextField url = new TextField(value("url"));
        url.setPromptText("https://example.com/dav/");
        DirectoryFields path = new DirectoryFields(value("path"), false);
        TextField user = new TextField(value("user"));
        user.setPromptText("用户名");
        PasswordField pass = new PasswordField();
        pass.setPromptText("密码");
        for (TextField field:List.of(user,pass)) {
            HBox.setHgrow(field,Priority.ALWAYS);
            field.setMaxWidth(Double.MAX_VALUE);
        }
        pass.setText(password);
        url.textProperty().addListener(o -> pass.clear());
        user.textProperty().addListener(o -> pass.clear());
        Label result = new Label();
        result.setWrapText(true);
        result.visibleProperty().bind(result.textProperty().isNotEmpty());
        result.managedProperty().bind(result.visibleProperty());
        Button test = new Button("测试连接");
        test.getStyleClass().add("setting-link");
        test.setOnAction(e -> {
            String address=url.getText(), dir=path.paths(), account=user.getText(), secret=pass.getText();
            test.setDisable(true);
            result.setText("连接中…");
            Thread.startVirtualThread(() -> {
                try {
                    var errors=Library.scanRemote(address,dir,account,secret,true).errors();
                    Platform.runLater(() -> result.setText(errors.isEmpty()?"所有目录连接成功":String.join("\n",errors)));
                } catch (Exception ex) {
                    Platform.runLater(() -> result.setText("连接失败 " + ex.getMessage()));
                } finally { Platform.runLater(() -> test.setDisable(false)); }
            });
        });
        int total=interval();
        ComboBox<ScanUnit> unit=new ComboBox<>();
        unit.getItems().setAll(ScanUnit.values());
        unit.setValue(ScanUnit.display(total));
        unit.setPrefWidth(88);
        TextField intervalField=new TextField(Integer.toString(total/unit.getValue().factor));
        intervalField.setPrefColumnCount(6);
        var selectedMinutes=javafx.beans.binding.Bindings.createIntegerBinding(
                () -> unit.getValue().toMinutes(intervalField.getText()),
                intervalField.textProperty(),unit.valueProperty());
        Label nextTime=new Label();
        nextTime.getStyleClass().add("setting-note");
        nextTime.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(() -> {
            int period=selectedMinutes.get();
            if (period<0) return "";
            if (period==0) return "自动扫描已关闭";
            long base=Math.max(lastScan,lastAttempt);
            if (base==0) return "下次扫描 · 等待首次刮削";
            long due=base+period*60000L;
            return due<=System.currentTimeMillis() ? "下次扫描 · 已到期"
                    : String.format("下次扫描 · %1$tF %1$tR",due);
        },selectedMinutes));
        Label hint=new Label();
        hint.getStyleClass().add("setting-note");
        hint.textProperty().bind(javafx.beans.binding.Bindings.when(selectedMinutes.lessThan(0))
                .then("请输入不超过 365 天的非负整数").otherwise("设为 0 关闭，最长 365 天"));
        intervalField.setMaxWidth(96);
        VBox fields = new VBox(0,
                settingSection(settingHeader("history","自动刮削",nextTime),
                        row(new Label("周期"),intervalField,unit,hint)),
                new Separator(),settingSection(folder),new Separator(),
                settingSection(settingHeader("cloud","WebDAV",test),
                        url,row(user,pass),path,result));
        fields.setPadding(new Insets(0,8,0,0));
        ScrollPane form = new ScrollPane(fields);
        form.setFitToWidth(true);
        form.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        form.setPrefViewportWidth(590);
        form.setPrefViewportHeight(Math.min(525, Screen.getPrimary().getVisualBounds().getHeight()-180));
        panel.setContent(form);
        ButtonType save = new ButtonType("保存并刮削",ButtonBar.ButtonData.OK_DONE);
        ButtonType only = new ButtonType("保存",ButtonBar.ButtonData.APPLY);
        panel.getButtonTypes().addAll(new ButtonType("取消",ButtonBar.ButtonData.CANCEL_CLOSE),only,save);
        for (var child:panel.getChildrenUnmodifiable()) {
            if (child instanceof ButtonBar bar) {
                bar.setButtonOrder("+CAO");
                bar.setButtonMinWidth(76);
            }
        }
        for (ButtonType type:panel.getButtonTypes()) panel.lookupButton(type).getStyleClass().add("shelf-command");
        panel.lookupButton(save).getStyleClass().add("shelf-refresh");
        for (ButtonType action:List.of(only,save)) {
            panel.lookupButton(action).disableProperty().bind(selectedMinutes.lessThan(0));
        }
        configuring=true;
        ButtonType choice;
        try { choice=dialog.showAndWait().orElse(ButtonType.CANCEL); }
        finally { configuring=false; }
        if (choice!=save && choice!=only) return;
        cancel();
        String dirs=folder.paths();
        String roots=path.paths();
        String address=url.getText().strip();
        String secret=address.isEmpty()?"":pass.getText();
        Properties next=new Properties();
        next.putAll(prefs);
        next.setProperty("scanMinutes",Integer.toString(selectedMinutes.get()));
        boolean localChanged=!dirs.equals(value("local"));
        boolean remoteChanged=!address.equals(value("url")) || !roots.equals(value("path"))
                || !user.getText().strip().equals(value("user")) || !secret.equals(password);
        if (localChanged || remoteChanged) next.setProperty("sourceRevision",UUID.randomUUID().toString());
        next.setProperty("local",dirs);
        next.setProperty("url",address);
        next.setProperty("path",roots);
        next.setProperty("user",user.getText().strip());
        try {
            if (!address.isEmpty()) new Library(address,"","","");
            ShelfSettings.setPassword(next,secret);
            ShelfSettings.write(settings,next);
        } catch(Exception ex) {
            notice.error("书源未保存 · "+ex.getMessage());
            return;
        }
        if (localChanged) local=List.of();
        if (remoteChanged) {
            remote = List.of(); dav = Map.of(); covers.invalidatePage(); covers=new BookCovers();
        }
        prefs.clear();
        prefs.putAll(next);
        password = secret;
        credentialError=false;
        if (localChanged || remoteChanged) {
            recent.clear();
            lastScan=lastAttempt=0;
        }
        search.clear();
        filter.selectToggle(filter.getToggles().getFirst());
        reset();
        if (choice==only) scanStatus("书源已保存，可点击重新刮削更新书架",List.of());
        else if (!value("local").isEmpty() || !value("url").isEmpty()) scan();
        else notice.info("尚未配置书源");
    }

    private void cancel() {
        if (worker != null) {
            worker.interrupt();
            worker = null;
            notice.info("已取消");
        }
    }

    private <T> void run(String message, Callable<T> task, Consumer<T> done) {
        cancel();
        notice.progress(message);
        worker = Thread.ofVirtual().unstarted(() -> {
            Thread current = Thread.currentThread();
            try {
                T result = task.call();
                Platform.runLater(() -> {
                    if (worker != current) return;
                    worker = null;
                    notice.clear();
                    done.accept(result);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    if (worker != current) return;
                    worker = null;
                    notice.error("操作失败 · " + ex.getMessage());
                });
            }
        });
        worker.start();
    }

    private void scanLocal() {
        lastAttempt=System.currentTimeMillis();
        String dir = value("local");
        run("正在刮削本地目录…", () -> Library.scanLocal(dir), result -> {
            if (result.errors().isEmpty() || local.isEmpty()) local=result.books();
            completed(result.errors());
        });
    }

    private void scanStatus(String summary,List<String> errors) {
        if (!errors.isEmpty()) notice.error(errors.size()+" 个目录刮削失败，悬停查看详情",String.join("\n",errors));
        else if (credentialError) notice.error(summary);
        else notice.success(summary.isEmpty()?"刮削完成":summary);
    }

    private void scan() {
        String dir=value("local"), address=value("url"), account=value("user"), path=value("path"), secret=password;
        if (address.isEmpty()) {
            if (dir.isEmpty()) configure(); else scanLocal();
            return;
        }
        lastAttempt=System.currentTimeMillis();
        record Result(Library.Scan files, Library.Scan online) {}
        run("正在刮削书架…", () -> {
            return new Result(Library.scanLocal(dir),Library.scanRemote(address,path,account,secret,false));
        }, result -> {
            if (result.files.errors().isEmpty() || local.isEmpty()) local=result.files.books();
            if (result.online.errors().isEmpty() || remote.isEmpty()) {
                dav=result.online.clients();
                covers.invalidatePage();
                covers=new BookCovers();
                remote=result.online.books();
            }
            var errors=new ArrayList<>(result.files.errors());
            errors.addAll(result.online.errors());
            completed(errors);
        });
    }

    private void reset() { page=0; render(); }

    private static String fileKey(Book book) {
        return java.text.Normalizer.normalize(book.name(),java.text.Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT);
    }

    static List<Book> allBooks(List<Book> local, List<Book> remote) {
        Set<String> localNames = new HashSet<>();
        for (Book book : local) localNames.add(fileKey(book));
        List<Book> result = new ArrayList<>(local);
        for (Book book : remote) {
            if (!localNames.contains(fileKey(book))) result.add(book);
        }
        return result;
    }

    private void render() {
        covers.invalidatePage();
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        int index = filter.getToggles().indexOf(filter.getSelectedToggle());
        List<Book> books = switch (index) {
            case 1 -> {
                // Reading history and bookmarks belong to each individual URI.
                List<Book> history = new ArrayList<>(local);
                history.addAll(remote);
                yield history;
            }
            case 2 -> new ArrayList<>(local);
            case 3 -> new ArrayList<>(remote);
            default -> allBooks(local,remote);
        };
        books.removeIf(b -> !(b.name()+" "+b.title()+" "+b.author()).toLowerCase(Locale.ROOT).contains(query)
                || (index==1 && value("time."+b.uri()).isBlank()));
        books.sort(index==1 ? Comparator.comparing((Book b)->value("time."+b.uri())).reversed()
                : Comparator.comparing(Book::title,String.CASE_INSENSITIVE_ORDER));
        count.setText(books.size()+" 本");
        scanned.setText(lastScan==0?"等待首次刮削":String.format("上次扫描 · %1$tF %1$tR",lastScan));
        grid.getChildren().clear();
        scroll.setFitToHeight(books.isEmpty());
        updatePager((books.size()+PAGE-1)/PAGE);
        if (books.isEmpty()) {
            Label hint = new Label(local.isEmpty() && remote.isEmpty() ? "从本地目录或 WebDAV 添加第一本书" : "没有匹配的书籍");
            hint.setStyle("-fx-font-size:18px");
            VBox empty = new VBox(16,hint,new Label("TXT   EPUB   MOBI   PDF   AZW3"),
                    button("配置书源",this::configure));
            empty.setAlignment(Pos.CENTER);
            scroll.setContent(empty);
        } else {
            scroll.setContent(grid);
        }
        for (int i=page*PAGE; i<Math.min(books.size(),(page+1)*PAGE); i++)
            grid.getChildren().add(card(books.get(i)));
        scroll.setVvalue(0);
    }

    private void updatePager(int pages) {
        page=Math.clamp(page,0,Math.max(0,pages-1));
        pager.getChildren().clear();
        pager.setVisible(pages>1);
        if (pages<=1) return;
        pageButton("‹",page-1,"上一页");
        int start=pages<=7 || page<4?1:page>=pages-4?pages-5:page-1;
        int end=pages<=7 || page>=pages-4?pages-2:page<4?4:page+1;
        for(int i=0;i<pages;i++) {
            if(i>0 && i<pages-1 && (i<start || i>end)) {
                if(i==1 || i==end+1) pager.getChildren().add(new Label("…"));
                continue;
            }
            pageButton(Integer.toString(i+1),i,"第 "+(i+1)+" 页");
        }
        pageButton("›",page+1,"下一页");
        pager.getChildren().getFirst().setDisable(page==0);
        pager.getChildren().getLast().setDisable(page==pages-1);
    }

    private void pageButton(String text,int target,String description) {
        Button control=button(text,()->{
            if(page==target) return;
            page=target;
            render();
        });
        control.setAccessibleText(description);
        if(text.equals("‹") || text.equals("›")) control.setStyle("-fx-font-size:19px;");
        control.setTooltip(new Tooltip(description));
        if(page==target) control.getStyleClass().add("current-page");
        pager.getChildren().add(control);
    }

    private VBox card(Book book) {
        Button cover = button(book.title(),()->open(book));
        cover.setMinSize(138,188);
        cover.setPrefSize(138,188);
        cover.setMaxSize(138,188);
        cover.setWrapText(true);
        cover.setAlignment(Pos.TOP_LEFT);
        cover.setTooltip(new Tooltip(book.uri().getPath()));
        String color = COLORS[Math.floorMod(book.title().hashCode(), COLORS.length)];
        cover.setStyle("-fx-background-color:"+color+";-fx-text-fill:white;-fx-font-size:17px;"
                +"-fx-font-weight:bold;-fx-padding:26 12 12 18;-fx-background-radius:3 8 8 3;"
                +"-fx-border-color:rgba(0,0,0,.16);-fx-border-width:0 0 0 7;-fx-cursor:hand;"
                +"-fx-effect:dropshadow(gaussian,rgba(0,0,0,.18),8,0,1,3)");
        String progress=value("progress."+book.uri());
        Label meta=new Label(book.type().toUpperCase(Locale.ROOT)+" · "+
                ("file".equals(book.uri().getScheme())?"本地":"WebDAV"));
        Label state=new Label(progress.isEmpty()?"未读":progress);
        state.setStyle("-fx-text-fill:-color-accent");
        StackPane art = new StackPane(cover);
        covers.attach(book, art, dav.get(book.uri()));
        Label caption = new Label(book.author().isEmpty() ? book.title() : book.title()+" · "+book.author());
        caption.setMaxWidth(138);
        caption.setTooltip(new Tooltip(caption.getText()));
        return new VBox(6,art,caption,meta,state);
    }

    private record Parsed(String version, ReadingPane.Document document) {}
    private volatile java.lang.ref.SoftReference<Parsed> recent=new java.lang.ref.SoftReference<>(null);

    private void open(Book book) {
        Library client = dav.get(book.uri());
        run("正在打开 "+book.name(),()->{
            boolean online = !"file".equals(book.uri().getScheme());
            boolean reusable=Set.of("mobi","azw3","txt").contains(book.type());
            String version="";
            if (reusable) {
                if (online) version=client.coverIdentity(book)+"\n"+client.coverVersion(book);
                else {
                    Path path=Path.of(book.uri());
                    version=Files.size(path)+"@"+Files.getLastModifiedTime(path);
                }
                Parsed cached=recent.get();
                if (cached!=null && cached.document().book().equals(book) && cached.version().equals(version))
                    return cached.document();
            }
            Path file = online ? client.download(book) : Path.of(book.uri());
            try {
                var loaded=ReadingPane.Document.load(file,book,online);
                if (reusable && !Thread.currentThread().isInterrupted()) {
                    // Text-only documents can outlive the downloaded temporary file.
                    var copy=new ReadingPane.Document(book,file,false,loaded.blocks(),loaded.outline(),loaded.ratios());
                    recent=new java.lang.ref.SoftReference<>(new Parsed(version,copy));
                }
                return loaded;
            } catch (Exception ex) {
                if (online) Files.deleteIfExists(file);
                throw ex;
            }
        }, document -> {
            prefs.setProperty("time."+book.uri(),Long.toString(System.currentTimeMillis()));
            ReadingPane reader = new ReadingPane(document, prefs, window, this::back, this::persist);
            savePosition=reader::close;
            root.setPadding(Insets.EMPTY);
            root.setCenter(reader);
            reader.start();
        });
    }

    private void back() {
        if (savePosition == null) return;
        cancel();
        savePosition.run();
        savePosition=null;
        persist();
        root.setPadding(new Insets(24));
        root.setCenter(shelfView);
        render();
    }

    static Image pdfPage(Path path, int page) throws IOException {
        return pdfPage(path,page,2400);
    }

    static Image pdfPage(Path path, int page, int maxSize) throws IOException {
        try (var pdf=Loader.loadPDF(path.toFile())) {
            return pdfPage(pdf,page,maxSize);
        }
    }

    static Image pdfPage(org.apache.pdfbox.pdmodel.PDDocument pdf, int page, int maxSize) throws IOException {
            var box=pdf.getPage(page).getCropBox();
            float dimension=Math.max(box.getWidth(),box.getHeight());
            if (!Float.isFinite(dimension) || dimension<=0) throw new IOException("PDF 页面尺寸无效");
            var renderer=new PDFRenderer(pdf);
            renderer.setSubsamplingAllowed(true);
            var bitmap=renderer.renderImage(page,Math.min(2.5f,maxSize/dimension));
            int w=bitmap.getWidth(), h=bitmap.getHeight();
            WritableImage image=new WritableImage(w,h);
            int[] pixels=bitmap.getRGB(0,0,w,h,null,0,w);
            image.getPixelWriter().setPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),pixels,0,w);
            return image;
    }

}
