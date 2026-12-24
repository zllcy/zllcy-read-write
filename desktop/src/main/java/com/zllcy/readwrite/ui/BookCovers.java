package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.library.Library.Book;
import com.zllcy.readwrite.library.Library;
import com.zllcy.readwrite.library.BookText;
import java.io.*;
import java.net.URI;
import java.nio.channels.*;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.apache.commons.compress.archivers.zip.ZipFile;
import com.zllcy.readwrite.config.AppPaths;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javafx.application.Platform;
import javafx.scene.image.*;
import javafx.scene.layout.StackPane;

final class BookCovers {
    private static final ExecutorService LOADER = Executors.newFixedThreadPool(2,
            Thread.ofPlatform().daemon().name("book-cover-",0).factory());
    private record Key(URI uri, long modified) {}
    private static final Map<Key, Image> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(64,0.75f,true) {
                @Override protected boolean removeEldestEntry(Map.Entry<Key,Image> eldest) {
                    return size()>60;
                }
            });

    private static final ExecutorService REMOTE = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<URI,Optional<Image>> thumbnails = Collections.synchronizedMap(
            new LinkedHashMap<>(64,0.75f,true) {
                @Override protected boolean removeEldestEntry(Map.Entry<URI,Optional<Image>> eldest) {
                    return size()>90;
                }
            });
    private final Map<URI,CompletableFuture<Image>> pending = new HashMap<>();
    private volatile int generation;

    void invalidatePage() {
        generation++;
        pending.clear();
    }

    void attach(Book book, StackPane art, Library client) {
        if (client!=null) {
            int page=generation;
            Optional<Image> cached=thumbnails.get(book.uri());
            if (cached!=null) {
                cached.ifPresent(image->show(art,image));
                return;
            }
            var task=pending.computeIfAbsent(book.uri(),uri->CompletableFuture.supplyAsync(()->{
                if (page!=generation) return null;
                try {
                    Image image=CoverCache.read(AppPaths.home().resolve("covers/webdav"),book,client,()->page==generation);
                    if (page==generation) thumbnails.put(uri,Optional.ofNullable(image));
                    return image;
                } catch (Exception ex) {
                    throw new CompletionException(ex);
                }
            },REMOTE));
            task.whenCompleteAsync((image,error)->{
                pending.remove(book.uri(),task);
                if(page!=generation)return;
                if(image!=null) show(art,image);
                else if(error!=null && art.getChildren().get(0) instanceof javafx.scene.control.Button button)
                    button.setTooltip(new javafx.scene.control.Tooltip("封面加载失败 · "+error.getCause().getMessage()));
            },Platform::runLater);
            return;
        }
        if (!"file".equals(book.uri().getScheme()) || book.type().equals("txt")) return;
        LOADER.execute(()->{
            try {
                var key = new Key(book.uri(), Files.getLastModifiedTime(Path.of(book.uri())).toMillis());
                Image cached = CACHE.get(key);
                Image image = cached != null ? cached : load(book);
                if (image == null || image.isError()) return;
                CACHE.put(key,image);
                Platform.runLater(()->show(art,image));
            } catch (IOException | RuntimeException ignored) {
                // Keep the clickable title card when no image can be decoded.
            }
        });
    }

    private static void show(StackPane art,Image image) {
        var view = new ImageView(image);
        view.setFitWidth(138);
        view.setFitHeight(188);
        view.setMouseTransparent(true);
        art.getChildren().add(view);
    }

    static Image remote(Book book,Library client) throws Exception {
        try {
            byte[] bytes=client.coverImage(book);
            if(bytes!=null) {
                var cover=new Image(new ByteArrayInputStream(bytes),276,376,true,true);
                if(!cover.isError()) return cover;
            }
        } catch(IOException ex) {
            if(book.type().equals("txt") || ex instanceof InterruptedIOException) throw ex;
        }
        if(book.type().equals("txt")) return null;
        try (var input=new DavBookInput(client,book)) {
            return switch(book.type()) {
                case "pdf" -> {
                    // Lenient recovery probes offsets across the entire remote PDF.
                    try(var pdf=new PDFParser(input).parse(false)) {
                        yield Bookshelf.pdfPage(pdf,0,376);
                    }
                }
                case "epub" -> {
                    try(var zip=ZipFile.builder().setSeekableByteChannel(input).setIgnoreLocalFileHeader(true).get()) {
                        String path=BookText.epubCover(name->zipEntry(zip,name,4*1024*1024));
                        if(path==null) yield null;
                        byte[] data=zipEntry(zip,path,16*1024*1024);
                        yield new Image(new ByteArrayInputStream(data),276,376,true,true);
                    }
                }
                case "azw3","mobi" -> kindle(input);
                default -> null;
            };
        }
    }

    private static byte[] zipEntry(ZipFile zip,String name,int limit) throws IOException {
        var entry=zip.getEntry(name);
        if(entry==null || entry.getSize()>limit) throw new IOException("EPUB 封面资源缺失或过大");
        try(var in=zip.getInputStream(entry)) {
            byte[] data=in.readNBytes(limit+1);
            if(data.length>limit) throw new IOException("EPUB 封面资源过大");
            return data;
        }
    }

    static Image load(Book book) throws IOException {
        Path file=Path.of(book.uri());
        return switch (book.type()) {
            case "pdf" -> Bookshelf.pdfPage(file,0,376);
            case "mobi","azw3" -> {
                try(var input=Files.newByteChannel(file)) { yield kindle(input); }
            }
            case "epub" -> {
                if (book.cover().isEmpty()) yield null;
                var connection=URI.create(book.cover()).toURL().openConnection();
                connection.setUseCaches(false);
                try (var in=connection.getInputStream()) {
                    yield new Image(in,276,376,true,true);
                }
            }
            default -> null;
        };
    }

    private static long offset(SeekableByteChannel source,DataInputStream file,int record) throws IOException {
        source.position(78L+8L*record);
        return Integer.toUnsignedLong(file.readInt());
    }

    private static Image kindle(SeekableByteChannel source) throws IOException {
        try (var file=new DataInputStream(Channels.newInputStream(source))) {
            source.position(76);
            int count=file.readUnsignedShort();
            if (count<2) return null;
            long header=offset(source,file,0), end=offset(source,file,1);
            source.position(header+20);
            long exth=header+16+Integer.toUnsignedLong(file.readInt());
            source.position(header+108);
            long first=Integer.toUnsignedLong(file.readInt());
            if (exth+12>end || first>=count) return null;
            source.position(exth);
            if (file.readInt()!=0x45585448) return null;
            file.skipBytes(4);
            int entries=file.readInt();
            long index=-1;
            for (int i=0;i<entries && source.position()+8<=end;i++) {
                long pos=source.position();
                int type=file.readInt(), length=file.readInt();
                if (length<8 || pos+length>end) return null;
                // EXTH 201 is the cover and 202 is its thumbnail, relative to the first image.
                if ((type==201 || type==202) && length==12) {
                    long candidate=first+Integer.toUnsignedLong(file.readInt());
                    if (candidate<count) {
                        index=candidate;
                        if (type==201) break;
                    }
                }
                source.position(pos+length);
            }
            if (index<0) return null;
            long start=offset(source,file,(int)index);
            long size=(index+1<count ? offset(source,file,(int)index+1) : source.size())-start;
            if (size<=0 || size>16*1024*1024) return null;
            byte[] bytes=new byte[(int)size];
            source.position(start);
            file.readFully(bytes);
            return new Image(new ByteArrayInputStream(bytes),276,376,true,true);
        }
    }
}
