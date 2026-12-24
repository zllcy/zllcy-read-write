package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.library.BookText;
import com.zllcy.readwrite.library.BookText.Block;
import com.zllcy.readwrite.library.Library.Book;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.skin.*;
import javafx.scene.image.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.apache.pdfbox.Loader;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;

final class ReadingPane extends BorderPane {
    record Entry(int index,String label,int depth) {
        Entry(int index,String label) { this(index,label,0); }
        @Override public String toString() { return label; }
    }

    record Document(Book book,Path file,boolean temporary,List<Block> blocks,List<Entry> outline,
                    List<Double> ratios) {
        boolean pdf() { return !ratios.isEmpty(); }
        int size() { return pdf()?ratios.size():blocks.size(); }

        int chapterAt(int position) {
            int low=0, high=outline.size();
            while(low<high) {
                int mid=(low+high)>>>1;
                if(outline.get(mid).index()<=position) low=mid+1;
                else high=mid;
            }
            return low-1;
        }

        private static void collect(org.apache.pdfbox.pdmodel.PDDocument pdf,
                org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode parent,
                List<Entry> entries,int depth) {
            if(depth>12) return;
            for(var item:parent.children()) {
                try {
                    var page=item.findDestinationPage(pdf);
                    int index=page==null?-1:pdf.getPages().indexOf(page);
                    String title=item.getTitle();
                    if(index>=0 && title!=null && !title.isBlank())
                        entries.add(new Entry(index,title.strip(),depth));
                } catch(IOException ignored) { /* Skip broken destinations. */ }
                if(item.hasChildren()) collect(pdf,item,entries,depth+1);
            }
        }

        static Document load(Path file,Book book,boolean temporary) throws Exception {
            List<Entry> outline=new ArrayList<>();
            List<Double> ratios=new ArrayList<>();
            List<Block> blocks=List.of();
            if (book.type().equals("pdf")) {
                try (var pdf=Loader.loadPDF(file.toFile())) {
                    var pages=pdf.getPages();
                    for (var page:pages) {
                        var box=page.getCropBox();
                        double ratio=box.getHeight()/(double)box.getWidth();
                        if (page.getRotation()%180!=0) ratio=1/ratio;
                        ratios.add(Double.isFinite(ratio)?Math.clamp(ratio,0.1,10):1.4);
                    }
                    if (ratios.isEmpty()) throw new IOException("PDF 没有可阅读的页面");
                    var toc=pdf.getDocumentCatalog().getDocumentOutline();
                    if (toc!=null) collect(pdf,toc,outline,0);
                    outline.sort(Comparator.comparingInt(Entry::index));
                }
            } else {
                blocks=BookText.blocks(file,book.type());
                int base=blocks.stream().mapToInt(Block::heading).filter(h->h>0).min().orElse(1);
                for (int i=0;i<blocks.size();i++) {
                    var block=blocks.get(i);
                    if (block.heading()>0) outline.add(new Entry(i,block.text(),block.heading()-base));
                }
            }
            int count=ratios.isEmpty()?blocks.size():ratios.size();
            if (outline.isEmpty()) {
                int step=ratios.isEmpty()?Math.max(1,count/20):10;
                for (int i=0;i<count;i+=step)
                    outline.add(new Entry(i,ratios.isEmpty()?(100L*i/count)+"%  "+blocks.get(i).text():"第 "+(i+1)+" 页"));
            }
            return new Document(book,file,temporary,blocks,outline,ratios);
        }
    }

    private static class ReadingSkin<T> extends ListViewSkin<T> {
        ReadingSkin(ListView<T> list) { super(list); }
        VirtualFlow<ListCell<T>> flow() { return getVirtualFlow(); }
    }

    private final Document doc;
    private final Properties prefs;
    private final String id;
    private final Stage window;
    private final Runnable back, persist;
    private final ListView<Integer> body=new ListView<>();
    private final ListView<Entry> contents=new ListView<>();
    private final Slider progress=new Slider();
    private final Label location=new Label();
    private final Label chapter=new Label();
    private final PauseTransition checkpoint=new PauseTransition(Duration.seconds(1));
    private final PauseTransition resize=new PauseTransition(Duration.millis(130));
    private final ExecutorService decode=Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("reader-images").factory());
    private final Map<Integer,Image> images=new LinkedHashMap<>(12,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer,Image> eldest) {
            return size()>(doc.pdf()?4:12);
        }
    };
    private final ReadingSkin<Integer> skin;
    private final ReadingSkin<Entry> outlineSkin=new ReadingSkin<>(contents);
    private final Button mark=new Button();
    private final Button mode=new Button();
    private final TreeSet<Integer> bookmarks=new TreeSet<>();
    private final VBox sidebar=new VBox(10);
    private final HBox header=new HBox(8),footer=new HBox(12);
    private final TextField query=new TextField();
    private final ToggleGroup sections=new ToggleGroup();
    private final ToggleButton directory=new ToggleButton("目录");
    private final ToggleButton search=new ToggleButton("搜索");
    private String section="目录";
    private int activeChapter=-1;
    private boolean restoreSidebar;
    private boolean paged, focus, adjusting, started;
    private volatile boolean closed;
    private int current, font, spacing, column, paper;
    private double fraction;
    private long lastWheel;

    ReadingPane(Document doc,Properties prefs,Stage window,Runnable back,Runnable persist) {
        this.doc=doc;
        this.prefs=prefs;
        this.window=window;
        this.back=back;
        this.persist=persist;
        id=doc.book().uri().toString();
        font=setting("font",20,14,36);
        spacing=setting("spacing",8,2,20);
        column=setting(doc.pdf()?"pdfWidth":"width",doc.pdf()?900:760,doc.pdf()?40:440,1600);
        paper=setting("paper",0,0,3);
        paged=doc.pdf() || Boolean.parseBoolean(prefs.getProperty("reader.paged","true"));
        int legacy=setting("page."+id,1,1,Integer.MAX_VALUE)-1;
        int fallback=legacy;
        if (!doc.pdf()) {
            long chars=0;
            fallback=0;
            while (fallback<doc.size()-1 && chars<legacy*2000L)
                chars+=doc.blocks().get(fallback++).text().length()+1;
        }
        current=setting("at."+id,fallback,0,doc.size()-1);
        fraction=setting("offset."+id,0,0,999)/1000.0;
        for(String v:prefs.getProperty("marks."+id,"").split(",")) {
            try { int i=Integer.parseInt(v); if(i>=0 && i<doc.size()) bookmarks.add(i); }
            catch(NumberFormatException ignored) {}
        }
        getStyleClass().add("reading");
        body.getStyleClass().add("reading-body");
        body.setFocusTraversable(true);
        body.setCellFactory(list -> new PageCell());
        updatePageItems();
        skin=new ReadingSkin<>(body);
        body.setSkin(skin);
        setCenter(body);
        buildBars();
        buildSidebar();
        palette();
        checkpoint.setOnFinished(e->save());
        resize.setOnFinished(e->reflow());
        body.widthProperty().addListener(o->resize.playFromStart());
        body.heightProperty().addListener(o->resize.playFromStart());
        skin.flow().positionProperty().addListener(o->{
            if (!adjusting && started && !closed) Platform.runLater(this::track);
        });
        addEventFilter(KeyEvent.KEY_PRESSED,this::key);
        body.addEventFilter(ScrollEvent.SCROLL,e->{
            if (e.isControlDown()) {
                scale(e.getDeltaY()>0?1:-1);
                e.consume();
            } else if (paged && e.getDeltaY()!=0) {
                long now=System.nanoTime();
                if (!e.isInertia() && now-lastWheel>180_000_000L) {
                    turn(e.getDeltaY()<0?1:-1);
                    lastWheel=now;
                }
                e.consume();
            }
        });
        body.setOnMouseClicked(e->{
            if (e.getButton()!=MouseButton.PRIMARY || !e.isStillSincePress()) return;
            for (Node n=(Node)e.getTarget();n!=null;n=n.getParent()) if(n instanceof ScrollBar)return;
            if (e.getX()<body.getWidth()*.18) turn(-1);
            else if (e.getX()>body.getWidth()*.82) turn(1);
            else toggleFocus();
        });
    }

    private int setting(String key,int initial,int min,int max) {
        try { return Math.clamp(Integer.parseInt(prefs.getProperty(key,""+initial)),min,max); }
        catch(NumberFormatException ignored) { return min; }
    }

    private Button action(String text,Runnable fn) {
        Button button=new Button(text);
        button.setOnAction(e->fn.run());
        button.setFocusTraversable(false);
        button.setMinWidth(Region.USE_PREF_SIZE);
        return button;
    }

    private void buildBars() {
        Label title=new Label(doc.book().title());
        title.setMaxWidth(Double.MAX_VALUE);
        title.setStyle("-fx-font-weight:bold;-fx-font-size:15px");
        HBox.setHgrow(title,Priority.ALWAYS);
        header.getStyleClass().add("reader-bar");
        footer.getStyleClass().add("reader-bar");
        sidebar.getStyleClass().add("reader-bar");
        mode.setText(paged?(doc.pdf()?"整页":"翻页"):"滚动");
        mode.setTooltip(new Tooltip("切换滚动 / 翻页模式"));
        mode.setOnAction(e->setPaged(!paged));
        mark.setOnAction(e->{
            if (!bookmarks.add(current)) bookmarks.remove(current);
            refreshSidebar();
            display();
            save();
        });
        MenuButton settings=new MenuButton(doc.pdf()?"缩放":"排版");
        if (doc.pdf()) {
            settings.getItems().addAll(item("适合整页",()->setPaged(true)),new SeparatorMenuItem());
        } else {
            settings.getItems().addAll(item("增大字号",()->scale(1)),item("减小字号",()->scale(-1)),
                    item("增加行距",()->lineSpace(2)),item("减小行距",()->lineSpace(-2)),new SeparatorMenuItem());
        }
        settings.getItems().addAll(item(doc.pdf()?"放大":"加宽版心",()->width(80)),
                item(doc.pdf()?"缩小":"收窄版心",()->width(-80)),new SeparatorMenuItem());
        String[] palettes={"跟随应用","暖纸","浅绿","夜间"};
        for(int i=0;i<palettes.length;i++){
            int choice=i;
            settings.getItems().add(item(palettes[i],()->{paper=choice;palette();}));
        }
        header.getChildren().addAll(action("‹ 书架",back),action("目录",this::toggleSidebar),title,
                mark,mode,settings,action("专注",this::toggleFocus),action("全屏",this::fullscreen));
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(10,16,10,16));
        progress.setMin(0);
        progress.setMax(Math.max(1,doc.size()-1));
        progress.setDisable(doc.size()==1);
        progress.setBlockIncrement(1);
        progress.setOnMouseReleased(e->jump((int)Math.round(progress.getValue()),0));
        progress.setOnKeyReleased(e->jump((int)Math.round(progress.getValue()),0));
        HBox.setHgrow(progress,Priority.ALWAYS);
        progress.setMaxWidth(Double.MAX_VALUE);
        chapter.setMaxWidth(180);
        chapter.setMinWidth(0);
        location.setMinWidth(Region.USE_PREF_SIZE);
        location.setOnMouseClicked(e->goTo());
        location.setTooltip(new Tooltip(doc.pdf()?"跳转页码":"跳转百分比"));
        footer.getChildren().addAll(action("‹",()->turn(-1)),chapter,progress,location,action("›",()->turn(1)));
        footer.setPadding(new Insets(8,16,8,16));
        footer.setAlignment(Pos.CENTER);
        setTop(header);
        setBottom(footer);
        display();
    }

    private MenuItem item(String name,Runnable fn) {
        MenuItem item=new MenuItem(name);
        item.setOnAction(e->fn.run());
        return item;
    }

    private void palette() {
        String[] colors={"-color-surface","-reader-paper","#e7efdf","#202327"};
        String[] ink={"-color-text","#423929","#263e35","#d6d9dd"};
        setStyle("-reader-paper:#f6efdf;-reading-bg:"+colors[paper]+";-reading-ink:"+ink[paper]+";");
        prefs.setProperty("paper",""+paper);
    }

    private void buildSidebar() {
        HBox tabs=new HBox(3);
        tabs.getStyleClass().add("reader-tabs");
        for(ToggleButton tab:List.of(directory,new ToggleButton("书签"),search)) {
            if(doc.pdf() && tab==search) continue;
            tab.setToggleGroup(sections);
            tab.setMaxWidth(Double.MAX_VALUE);
            tab.setPrefWidth(0);
            tab.setMinWidth(48);
            HBox.setHgrow(tab,Priority.ALWAYS);
            tab.setOnAction(e->selectSection(tab));
            tabs.getChildren().add(tab);
        }
        directory.setSelected(true);
        query.setPromptText("筛选章节");
        query.textProperty().addListener(o->refreshSidebar());
        contents.getStyleClass().add("reader-outline");
        contents.setSkin(outlineSkin);
        contents.setFixedCellSize(40);
        contents.setCellFactory(v->new ListCell<>(){
            final Label title=new Label();
            final Label position=new Label();
            final HBox line=new HBox(8,title,position);
            {
                line.setAlignment(Pos.CENTER_LEFT);
                title.setMaxWidth(Double.MAX_VALUE);
                title.setMinWidth(0);
                HBox.setHgrow(title,Priority.ALWAYS);
                position.setMinWidth(Region.USE_PREF_SIZE);
                position.getStyleClass().add("outline-position");
                line.prefWidthProperty().bind(widthProperty().subtract(24));
                setOnMouseClicked(e->{
                    if(!isEmpty() && e.getButton()==MouseButton.PRIMARY) {
                        jump(getItem().index(),0);
                        body.requestFocus();
                    }
                });
            }
            @Override protected void updateItem(Entry entry,boolean empty) {
                super.updateItem(entry,empty);
                setGraphic(empty?null:line);
                setTooltip(empty?null:new Tooltip(entry.label()));
                if(empty)return;
                title.setText(entry.label().replace('\n',' '));
                title.setStyle(entry.depth()==0?"-fx-font-weight:bold;":"");
                line.setPadding(new Insets(0,0,0,Math.min(3,entry.depth())*12));
                position.setText(doc.pdf()?""+(entry.index()+1):
                        Math.round(100.0*entry.index()/Math.max(1,doc.size()-1))+"%");
            }
        });
        VBox.setVgrow(contents,Priority.ALWAYS);
        sidebar.getStyleClass().add("reader-sidebar");
        sidebar.setPadding(new Insets(12));
        sidebar.setPrefWidth(286);
        sidebar.setMinWidth(218);
        sidebar.getChildren().addAll(tabs,query,contents);
        setLeft(sidebar);
        refreshSidebar();
    }

    private void selectSection(ToggleButton tab) {
        tab.setSelected(true);
        section=tab.getText();
        query.setPromptText(tab==directory?"筛选章节":tab==search?"搜索正文":"筛选书签");
        if(query.getText().isEmpty()) refreshSidebar(); else query.clear();
        if(tab==search) query.requestFocus();
    }

    private void refreshSidebar() {
        String q=query.getText().strip().toLowerCase(Locale.ROOT);
        List<Entry> entries=new ArrayList<>();
        switch(section) {
            case "目录" -> entries.addAll(doc.outline());
            case "书签" -> bookmarks.forEach(i->entries.add(new Entry(i,doc.pdf()?"第 "+(i+1)+" 页":doc.blocks().get(i).text())));
            default -> {
                if(!q.isEmpty()) for(int i=0;i<doc.size() && entries.size()<300;i++) {
                    String line=doc.blocks().get(i).text();
                    int hit=line.toLowerCase(Locale.ROOT).indexOf(q);
                    if(hit>=0) entries.add(new Entry(i,line.substring(Math.max(0,hit-8))));
                }
            }
        }
        contents.getItems().setAll(entries.stream().filter(e->e.label()!=null && e.label().toLowerCase(Locale.ROOT).contains(q)).toList());
        contents.setPlaceholder(new Label(section.equals("书签")?"暂无书签":section.equals("搜索") && q.isEmpty()?"输入关键词搜索正文":"没有匹配结果"));
        syncOutline(true);
    }

    private void syncOutline(boolean reveal) {
        if(!section.equals("目录")) return;
        int row=activeChapter;
        if(row>=0 && !query.getText().isBlank())
            row=contents.getItems().indexOf(doc.outline().get(row));
        if(row<0) { contents.getSelectionModel().clearSelection(); return; }
        contents.getSelectionModel().select(row);
        if(!reveal || getLeft()==null || !query.getText().isBlank()) return;
        var flow=outlineSkin.flow();
        var cell=flow.getVisibleCell(row);
        if(cell!=null && cell.getLayoutY()>=0 && cell.getLayoutY()+cell.getHeight()<=flow.getHeight()) return;
        contents.scrollTo(Math.max(0,row-(int)(contents.getHeight()/80)));
    }

    private void toggleSidebar() {
        if(focus) toggleFocus();
        setLeft(getLeft()==null?sidebar:null);
        if(getLeft()!=null) syncOutline(true);
    }

    private void fullscreen() {
        window.setFullScreen(!window.isFullScreen());
    }

    private void toggleFocus() {
        focus=!focus;
        if(focus) {
            restoreSidebar=getLeft()!=null;
            setLeft(null);
        } else if(restoreSidebar) {
            setLeft(sidebar);
            syncOutline(true);
        }
        setTop(focus?null:header);
        setBottom(focus?null:footer);
        body.requestFocus();
    }

    private void key(KeyEvent e) {
        if(e.getCode()==KeyCode.ESCAPE) {
            if (focus) toggleFocus();
            else if (getLeft()!=null) setLeft(null);
            else if (!window.isFullScreen()) back.run();
            return;
        }
        if (e.isControlDown() && e.getCode()==KeyCode.F) {
            if(focus) toggleFocus();
            if(getLeft()==null) setLeft(sidebar);
            selectSection(doc.pdf()?directory:search);
            query.requestFocus();
            query.selectAll();
        } else if (e.getTarget() instanceof TextInputControl) return;
        else switch(e.getCode()) {
            case F11 -> fullscreen();
            case LEFT,PAGE_UP -> turn(-1);
            case SPACE,RIGHT,PAGE_DOWN -> turn(1);
            case UP,DOWN -> {
                int sign=e.getCode()==KeyCode.UP?-1:1;
                if (paged) turn(sign); else skin.flow().scrollPixels(sign*64);
            }
            case HOME -> jump(0,0);
            case END -> jump(doc.size()-1,0);
            default -> { return; }
        }
        e.consume();
    }

    private void goTo() {
        int max=doc.pdf()?doc.size():100;
        TextInputDialog dialog=new TextInputDialog();
        dialog.initOwner(window);
        dialog.setTitle("跳转");
        dialog.setHeaderText(doc.pdf()?"页码 · 1–"+max:"阅读进度 · 0–100%");
        Theme.apply(dialog.getDialogPane(),getScene().getStylesheets().contains(Theme.DARK.cssUrl())?Theme.DARK:Theme.LIGHT);
        dialog.showAndWait().ifPresent(value->{
            try {
                int n=Integer.parseInt(value.strip());
                jump(doc.pdf()?n-1:(int)Math.round((doc.size()-1)*Math.clamp(n,0,100)/100.0),0);
            } catch (NumberFormatException ignored) {}
        });
    }

    private void scale(int diff) {
        if(doc.pdf()) { width(diff*80); return; }
        font=Math.clamp(font+diff,14,36);
        prefs.setProperty("font",""+font);
        reflow();
    }

    private void updatePageItems() {
        if (doc.pdf() && paged) {
            body.getItems().setAll(current);
        } else {
            body.getItems().setAll(java.util.stream.IntStream.range(0,doc.size()).boxed().toList());
        }
    }

    private void setPaged(boolean enabled) {
        adjusting=true;
        paged=enabled;
        if(doc.pdf()) updatePageItems();
        if (!doc.pdf()) prefs.setProperty("reader.paged",Boolean.toString(paged));
        mode.setText(paged?(doc.pdf()?"整页":"翻页"):"滚动");
        reflow();
    }

    private double fitWidth(int index) {
        return Math.min(Math.max(1,body.getWidth()-48),
                Math.max(1,body.getHeight()-26)/doc.ratios().get(index));
    }

    private void width(int delta) {
        if(doc.pdf() && paged) {
            column=(int)Math.round(900*fitWidth(current)/Math.max(1,body.getWidth()-48));
        }
        column=Math.clamp(column+delta,doc.pdf()?40:440,1600);
        prefs.setProperty(doc.pdf()?"pdfWidth":"width",""+column);
        if (doc.pdf() && paged) setPaged(false);
        else reflow();
    }

    private void lineSpace(int diff) {
        spacing=Math.clamp(spacing+diff,2,20);
        prefs.setProperty("spacing",""+spacing);
        reflow();
    }

    void start() {
        Platform.runLater(()->{
            if(closed)return;
            started=true;
            body.requestFocus();
            reflow();
            syncOutline(true);
        });
    }

    private void reflow() {
        if (!started || closed) return;
        adjusting=true;
        body.refresh();
        jump(current,fraction);
    }

    private void turn(int direction) {
        if(doc.pdf() && paged) jump(current+direction,0);
        else {
            skin.flow().scrollPixels(direction*Math.max(40,body.getHeight()-(doc.pdf()?24:font+spacing+6)));
            Platform.runLater(this::track);
        }
    }

    private void jump(int target,double offset) {
        if(closed)return;
        current=Math.clamp(target,0,doc.size()-1);
        fraction=offset;
        adjusting=true;
        // A fitted PDF page is a single item. Its page number must not depend on
        // the estimated scroll position of the continuous reader.
        if(doc.pdf() && paged) {
            fraction=0;
            if(body.getItems().get(0)!=current) body.getItems().set(0,current);
            adjusting=false;
            display();
            checkpoint.playFromStart();
            return;
        }
        body.applyCss();
        body.layout();
        var flow=skin.flow();
        flow.scrollToTop(current);
        flow.layout();
        var cell=flow.getVisibleCell(current);
        if (cell!=null && offset>0 && !(doc.pdf() && paged))
            flow.scrollPixels(offset*cell.getHeight());
        display();
        Platform.runLater(()->{
            adjusting=false;
            track();
        });
    }

    private void track() {
        if (closed || !started || adjusting || progress.isPressed() || (doc.pdf() && paged)) return;
        var first=skin.flow().getFirstVisibleCell();
        if (first==null || first.isEmpty())return;
        current=first.getIndex();
        fraction=Math.clamp(-first.getLayoutY()/Math.max(1,first.getHeight()),0,0.999);
        if (doc.pdf() && fraction>0.95 && current<doc.size()-1) {current++;fraction=0;}
        display();
        checkpoint.playFromStart();
    }

    private void display() {
        if(!progress.isPressed())progress.setValue(current);
        location.setText(doc.pdf()?(current+1)+" / "+doc.size():
                String.format(Locale.ROOT,"%.1f%%",100.0*current/Math.max(1,doc.size()-1)));
        mark.setText(bookmarks.contains(current)?"★ 已标记":"☆ 书签");
        int index=doc.chapterAt(current);
        if(index!=activeChapter) {
            activeChapter=index;
            chapter.setText(index<0?"":doc.outline().get(index).label());
            syncOutline(true);
        }
    }

    private void save() {
        prefs.setProperty("at."+id,""+current);
        prefs.setProperty("offset."+id,""+(int)(fraction*1000));
        prefs.setProperty("marks."+id,String.join(",",bookmarks.stream().map(String::valueOf).toList()));
        prefs.setProperty("progress."+id,location.getText());
        persist.run();
    }

    void close() {
        track();
        closed=true;
        resize.stop();
        checkpoint.stop();
        save();
        if(doc.temporary()) decode.execute(()->{
            try { Files.deleteIfExists(doc.file()); } catch(IOException ignored) { /* deleteOnExit */ }
        });
        decode.shutdown();
        images.clear();
        if (window.isFullScreen()) window.setFullScreen(false);
    }

    private Image decode(int index) throws IOException {
        if(doc.pdf()) return Bookshelf.pdfPage(doc.file(),index,2000);
        try(var zip=new ZipFile(doc.file().toFile())) {
            var entry=zip.getEntry(doc.blocks().get(index).image());
            if(entry==null || entry.getSize()>16*1024*1024) return null;
            try(var in=zip.getInputStream(entry)) {
                Image image=new Image(in,1500,1800,true,true);
                return image.isError()?null:image;
            }
        }
    }

    private final class PageCell extends ListCell<Integer> {
        private Future<?> task;

        PageCell() {
            setAlignment(Pos.TOP_CENTER);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            setPadding(Insets.EMPTY);
        }

        @Override protected void updateItem(Integer index,boolean empty) {
            super.updateItem(index,empty);
            if(task!=null) task.cancel(false);
            setGraphic(null);
            if(empty || index==null || closed)return;
            double width=Math.max(160,Math.min(column,body.getWidth()-68));
            if (doc.pdf()) width=paged?fitWidth(index):Math.max(160,body.getWidth()-48)*column/900.0;
            final double imageWidth=width;
            Block block=doc.pdf()?null:doc.blocks().get(index);
            if (doc.pdf() || block.image()!=null) {
                StackPane box=new StackPane();
                box.setAlignment(Pos.CENTER);
                box.setPrefWidth(width);
                box.setMinWidth(width);
                box.setMaxWidth(width);
                double height=doc.pdf()?(paged?Math.max(120,body.getHeight()-2):width*doc.ratios().get(index)+16)
                        :Math.min(width*.72,Math.max(150,body.getHeight()*.82));
                box.setMinHeight(height);
                box.setPrefHeight(height);
                Label hint=new Label(doc.pdf()?"第 "+(index+1)+" 页":block.text());
                box.getChildren().add(hint);
                setGraphic(box);
                Image cached=images.get(index);
                if (cached!=null) show(box,cached,width,height);
                else task=decode.submit(()->{
                    if (closed) return;
                    try {
                        Image image=decode(index);
                        Platform.runLater(()->{
                            if(closed || getGraphic()!=box)return;
                            if(image==null) {hint.setText("插图不可用");return;}
                            images.put(index,image);
                            show(box,image,imageWidth,height);
                        });
                    } catch(Exception error) {
                        Platform.runLater(()->hint.setText("加载失败 · "+error.getMessage()));
                    }
                });
            } else {
                // Measure and render with the same wrapping width, including code padding.
                int inset=block.code()?14:0;
                var text=new javafx.scene.text.Text(block.text());
                text.setWrappingWidth(width-2*inset);
                text.setLineSpacing(spacing);
                boolean heading=block.heading()>0;
                int size=heading?font+(block.heading()==1?9:5):block.code()?font-2:font;
                text.setStyle("-fx-font-size:"+size+"px;-fx-fill:-reading-ink;"
                        +(heading?"-fx-font-weight:bold;":"")
                        +(block.code()?"-fx-font-family:Consolas;":""));
                StackPane paragraph=new StackPane(text);
                paragraph.setMinWidth(width);
                paragraph.setPrefWidth(width);
                paragraph.setMaxWidth(width);
                paragraph.setAlignment(Pos.TOP_LEFT);
                paragraph.setPadding(new Insets(heading?24:spacing,inset,spacing,inset));
                paragraph.setMinHeight(Region.USE_PREF_SIZE);
                if(block.code()) paragraph.setStyle("-fx-background-color:rgba(128,128,128,.12);");
                setGraphic(paragraph);
            }
        }

        private void show(StackPane box,Image image,double width,double height) {
            ImageView view=new ImageView(image);
            view.setPreserveRatio(true);
            view.setFitWidth(width);
            view.setFitHeight(height-(doc.pdf() && paged?24:12));
            if (doc.pdf()) view.setSmooth(true);
            box.getChildren().setAll(view);
        }
    }
}
