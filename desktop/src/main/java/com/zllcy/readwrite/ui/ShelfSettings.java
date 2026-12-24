package com.zllcy.readwrite.ui;

import com.sun.jna.platform.win32.Crypt32Util;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

final class ShelfSettings {
    private static final String KEY = "webdav.dpapi";

    private static byte[] context(Properties p) {
        return (p.getProperty("url","")+"\n"+p.getProperty("user","")).getBytes(StandardCharsets.UTF_8);
    }

    static String password(Properties p) throws IOException {
        if (!p.containsKey(KEY)) return p.getProperty("webdav.password","");
        try {
            byte[] bytes=Crypt32Util.cryptUnprotectData(Base64.getDecoder().decode(p.getProperty(KEY)),context(p),0,null);
            try { return new String(bytes, StandardCharsets.UTF_8); }
            finally { Arrays.fill(bytes,(byte)0); }
        } catch (RuntimeException | LinkageError ex) {
            throw new IOException("无法恢复 WebDAV 密码，请重新输入并保存",ex);
        }
    }

    static void setPassword(Properties p,String password) {
        p.remove(KEY);
        if (password.isEmpty() || p.getProperty("url","").isBlank()) p.remove("webdav.password");
        else p.setProperty("webdav.password",password);
    }

    static void write(Path file,Properties p) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp=Files.createTempFile(file.getParent(),"bookshelf-",".tmp");
        try {
            try (var out=Files.newOutputStream(tmp)) { p.store(out,"Bookshelf"); }
            try { Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
    }
}
