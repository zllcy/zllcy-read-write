package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.library.Library;
import com.zllcy.readwrite.library.Library.Book;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.Semaphore;
import java.util.function.BooleanSupplier;

final class CoverCache {
    private static final long MAX_AGE=Duration.ofHours(24).toMillis();
    private static final ReentrantLock[] LOCKS=new ReentrantLock[256];
    static { Arrays.setAll(LOCKS,i->new ReentrantLock()); }
    private static final Semaphore DOWNLOADS=new Semaphore(3,true);

    private static String hash(String text) {
        try {
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch(NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    static Image read(Path dir,Book book,Library client) throws Exception {
        return read(dir,book,client,()->true);
    }

    static Image read(Path dir,Book book,Library client,BooleanSupplier visible) throws Exception {
        Path file=dir.resolve(hash(client.coverIdentity(book))+".thumb");
        String version=hash(client.coverVersion(book));
        var lock=LOCKS[Math.floorMod(file.hashCode(),LOCKS.length)];
        lock.lockInterruptibly();
        try {
                if(Files.isRegularFile(file)) {
                    try (var in=new DataInputStream(Files.newInputStream(file))) {
                        if(version.equals(in.readUTF())) {
                            boolean present=in.readBoolean();
                            boolean fresh=System.currentTimeMillis()-Files.getLastModifiedTime(file).toMillis()<MAX_AGE;
                            if(!present && fresh) return null;
                            if(present && (fresh || !client.weakVersion(book))) {
                                var image=new Image(in,276,376,true,true);
                                if(!image.isError()) return image;
                            }
                        }
                    } catch(IOException | RuntimeException ignored) { /* Rebuild unreadable thumbnails. */ }
                }
                Image image;
                DOWNLOADS.acquire();
                try {
                    if (!visible.getAsBoolean()) return null;
                    image=BookCovers.remote(book,client);
                } finally { DOWNLOADS.release(); }
                if(image!=null && image.isError()) throw new IOException("无法解码封面",image.getException());
                try { write(file,version,image); }
                catch(IOException ignored) { /* Keep displaying the image when disk caching fails. */ }
                return image;
        } finally { lock.unlock(); }
    }

    private static void write(Path file,String version,Image image) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp=Files.createTempFile(file.getParent(),"cover-",".tmp");
        try {
            try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                out.writeUTF(version);
                out.writeBoolean(image!=null);
                if(image!=null) {
                    int w=(int)image.getWidth(), h=(int)image.getHeight();
                    int[] pixels=new int[w*h];
                    image.getPixelReader().getPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),pixels,0,w);
                    var bitmap=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
                    bitmap.setRGB(0,0,w,h,pixels,0,w);
                    if(!ImageIO.write(bitmap,"png",out)) throw new IOException("PNG encoder unavailable");
                }
            }
            try { Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch(AtomicMoveNotSupportedException e) { Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
    }
}
