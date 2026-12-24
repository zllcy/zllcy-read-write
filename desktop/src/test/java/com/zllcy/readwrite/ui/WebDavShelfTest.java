package com.zllcy.readwrite.ui;

import com.sun.net.httpserver.HttpServer;
import com.zllcy.readwrite.library.Library;
import org.apache.pdfbox.pdmodel.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class WebDavShelfTest {
    @Test @EnabledOnOs(OS.WINDOWS)
    void legacyPasswordMigratesOnSave() throws Exception {
        var prefs=new Properties();
        prefs.setProperty("url","https://example.org/dav/");
        byte[] data=com.sun.jna.platform.win32.Crypt32Util.cryptProtectData("old-secret".getBytes(UTF_8),
                "https://example.org/dav/\n".getBytes(UTF_8),0,"ZLLCY WebDAV",null);
        prefs.setProperty("webdav.dpapi",Base64.getEncoder().encodeToString(data));
        String secret=ShelfSettings.password(prefs);
        assertEquals("old-secret",secret);
        ShelfSettings.setPassword(prefs,secret);
        assertFalse(prefs.containsKey("webdav.dpapi"));
        assertEquals(secret,prefs.getProperty("webdav.password"));
    }

    @Test
    void reloadSettings(@TempDir Path dir) throws Exception {
        var prefs=new Properties();
        prefs.setProperty("local","D:/书\nD:/技术");
        prefs.setProperty("url","https://example.org/dav/");
        prefs.setProperty("path","/A\n/B");
        prefs.setProperty("user","reader");
        ShelfSettings.setPassword(prefs,"demo-secret");
        Path file=dir.resolve("bookshelf.properties");
        ShelfSettings.write(file,prefs);
        assertTrue(Files.readString(file).contains("demo-secret"));
        var copy=new Properties();
        try(var in=Files.newInputStream(file)){copy.load(in);}
        assertEquals(prefs,copy);
        assertEquals("demo-secret",ShelfSettings.password(copy));
        ShelfSettings.setPassword(copy,"");
        assertEquals("",ShelfSettings.password(copy));
    }

    @Test void largeRemotePdf(@TempDir Path dir) throws Exception {
        var sent=new java.util.concurrent.atomic.AtomicLong();
        var revision=new java.util.concurrent.atomic.AtomicInteger(1);
        Path source=dir.resolve("large.pdf");
        try(var pdf=new PDDocument()) {
            var page=new PDPage();
            pdf.addPage(page);
            var stream=new org.apache.pdfbox.pdmodel.common.PDStream(pdf);
            try(var out=stream.createOutputStream()) {
                byte[] chunk=new byte[65536];
                for(int i=0;i<65*16;i++) out.write(chunk);
            }
            page.getCOSObject().setItem("TestPayload",stream);
            pdf.save(source.toFile());
        }
        assertTrue(Files.size(source)>64L*1024*1024);
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{
            try(exchange) {
                if(exchange.getRequestMethod().equals("PROPFIND")) {
                    byte[] xml=("<multistatus xmlns='DAV:'><response><href>/large.pdf</href><propstat><prop>"+
                            "<getetag>"+revision.get()+"</getetag><getcontentlength>"+Files.size(source)+
                            "</getcontentlength></prop></propstat></response></multistatus>").getBytes(UTF_8);
                    exchange.sendResponseHeaders(207,xml.length);
                    exchange.getResponseBody().write(xml);
                } else if(exchange.getRequestHeaders().containsKey("Range")) {
                    String[] range=exchange.getRequestHeaders().getFirst("Range").substring(6).split("-");
                    long first=Long.parseLong(range[0]),last=Math.min(Files.size(source)-1,Long.parseLong(range[1]));
                    int count=Math.toIntExact(last-first+1);
                    exchange.getResponseHeaders().set("Content-Range","bytes "+first+"-"+last+"/"+Files.size(source));
                    exchange.sendResponseHeaders(206,count);
                    try(var in=Files.newInputStream(source)) {
                        in.skipNBytes(first);
                        exchange.getResponseBody().write(in.readNBytes(count));
                    }
                    sent.addAndGet(count);
                } else {
                    sent.addAndGet(Files.size(source));
                    exchange.sendResponseHeaders(200,Files.size(source));
                    Files.copy(source,exchange.getResponseBody());
                }
            }
        });
        server.start();
        try {
            var client=new Library("http://127.0.0.1:"+server.getAddress().getPort(),"","","");
            var book=client.scan(false).getFirst();
            assertNotNull(CoverCache.read(dir,book,client));
            assertTrue(sent.get()>0 && sent.get()<Files.size(source)/4);
            long first=sent.get();
            var fresh=new Library("http://127.0.0.1:"+server.getAddress().getPort(),"","","");
            assertNotNull(CoverCache.read(dir,fresh.scan(false).getFirst(),fresh));
            assertEquals(first,sent.get());
            revision.incrementAndGet();
            assertNotNull(CoverCache.read(dir,fresh.scan(false).getFirst(),fresh));
            assertEquals(first*2,sent.get());
            Path index=dir.resolve("books.idx");
            var local=new Library.Book("小说.txt",dir.resolve("小说.txt").toUri());
            Library.saveIndex(index,"source",123,List.of(local),
                    new Library.Scan(List.of(book),Map.of(book.uri(),client),List.of()));
            String address="http://127.0.0.1:"+server.getAddress().getPort();
            assertNull(Library.loadIndex(index,"changed",address,"","",""));
            var snapshot=Library.loadIndex(index,"source",address,"","","");
            assertEquals(123,snapshot.time());
            assertEquals(List.of(local),snapshot.local());
            assertEquals(List.of(book),snapshot.remote().books());
            var restored=snapshot.remote().clients().get(book.uri());
            assertEquals(client.coverVersion(book),restored.coverVersion(book));
            Path file=restored.download(book);
            try {
                assertEquals(-1L,Files.mismatch(source,file));
                assertEquals(1,ReadingPane.Document.load(file,book,true).size());
            } finally { Files.deleteIfExists(file); }
        } finally { server.stop(0); }
    }

    @Test void remoteImages() throws Exception {
        Map<String,byte[]> files=new HashMap<>();
        byte[] png;
        try(var in=getClass().getResourceAsStream("/icons/zllcy-read-write-32.png")) {
            png=in.readAllBytes();
        }
        files.put("notes.png",png);
        files.put("notes.txt",new byte[0]);
        var buffer=new ByteArrayOutputStream();
        try(var zip=new ZipOutputStream(buffer)) {
            zip.putNextEntry(new ZipEntry("META-INF/container.xml"));
            zip.write("<rootfile full-path='book.opf'/>".getBytes(UTF_8));
            zip.putNextEntry(new ZipEntry("book.opf"));
            zip.write("<package><item properties='cover-image' href='cover.png'/></package>".getBytes(UTF_8));
            zip.putNextEntry(new ZipEntry("cover.png"));
            zip.write(png);
        }
        files.put("book.epub",buffer.toByteArray());
        buffer.reset();
        try(var pdf=new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(buffer);
        }
        files.put("manual.pdf",buffer.toByteArray());
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{
            try(exchange) {
                if(!"Basic dTpw".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(401,-1);
                    return;
                }
                boolean list=exchange.getRequestMethod().equals("PROPFIND");
                StringBuilder xml=new StringBuilder("<multistatus xmlns='DAV:'>");
                files.keySet().forEach(k->xml.append("<response><href>").append(k).append("</href></response>"));
                byte[] data=list?xml.append("</multistatus>").toString().getBytes(UTF_8):
                        files.get(exchange.getRequestURI().getPath().substring(1));
                exchange.sendResponseHeaders(list?207:200,data.length);
                exchange.getResponseBody().write(data);
            }
        });
        server.start();
        try {
            var client=new Library("http://127.0.0.1:"+server.getAddress().getPort(),"","u","p");
            var books=client.scan(false);
            assertEquals(3,books.size());
            for(var book:books) assertNotNull(BookCovers.remote(book,client),book.name());
        } finally {server.stop(0);}
    }
}
