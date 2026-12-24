package com.zllcy.readwrite.library;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.zip.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class LibraryTest {
    @TempDir Path dir;

    @Test void localFiles() throws Exception {
        Path nested=Files.createDirectory(dir.resolve("目录"));
        Files.writeString(nested.resolve("一.TXT"),"正文");
        Files.writeString(nested.resolve("skip.exe"),"");
        for (String suffix : new String[]{"md","csv","log","json","docx"})
            Files.writeString(nested.resolve("skip."+suffix),"");
        var list=Library.local(dir);
        assertEquals(1,list.size());
        assertEquals("一",list.get(0).title());
        assertEquals("正文",BookText.read(Path.of(list.get(0).uri()),"txt"));
    }

    private Path archive(String name, String... parts) throws Exception {
        Path path=dir.resolve(name);
        try(var zip=new ZipOutputStream(Files.newOutputStream(path))) {
            for(int i=0;i<parts.length;i+=2) {
                zip.putNextEntry(new ZipEntry(parts[i]));
                zip.write(parts[i+1].getBytes(UTF_8));
                zip.closeEntry();
            }
        }
        return path;
    }

    @Test void epubSpine() throws Exception {
        Path file=archive("a.epub","META-INF/container.xml","<rootfile full-path='O/book.opf'/>",
                "O/book.opf","<package><title>书名</title><creator>作者</creator><item id='a' href='a.xhtml' media-type='application/xhtml+xml'/>"
                +"<item id='b' href='b.xhtml' media-type='application/xhtml+xml'/>"
                +"<spine><itemref idref='b'/><itemref idref='a'/></spine></package>",
                "O/a.xhtml","<html><body><p>二</p></body></html>",
                "O/b.xhtml","<!DOCTYPE html><html><body><p>一</p></body></html>");
        assertEquals("作者",Library.local(dir).get(0).author());
        assertEquals("一二",BookText.read(file,"epub").replaceAll("\\s",""));
    }

    @Test void keepsEpubHeadingsCodeAndLocalImages() throws Exception {
        Path file=archive("tech.epub","META-INF/container.xml","<rootfile full-path='O/book.opf'/>",
                "O/book.opf","<package><item id='a' href='text/a.xhtml' media-type='application/xhtml+xml'/>"
                +"<spine><itemref idref='a'/></spine></package>",
                "O/text/a.xhtml","<html><body><h2>算法</h2><pre>if (a &lt; b) {\n  run();\n}</pre>"
                +"<img src='../fig/a%20b.png'><script>skip()</script><img src='https://example.org/a.png'></body></html>");
        var blocks=BookText.blocks(file,"epub");
        assertEquals(3,blocks.size());
        assertEquals(2,blocks.get(0).heading());
        assertTrue(blocks.get(1).code());
        assertTrue(blocks.get(1).text().contains("\n  run();"));
        assertEquals("O/fig/a b.png",blocks.get(2).image());
    }

    @Test void kindleContentsLinksAreNotChapterHeadings() throws Exception {
        byte[] data=("<html><body><p>目录</p><p><a filepos='300'>第一章 开始</a></p>"
                +"<p><a href='#next'>第二章 继续</a></p><h2><a name='start'>第一章 开始</a></h2>"
                +"<p>正文</p><h2>第二章 继续</h2></body></html>").getBytes(UTF_8);
        var buffer=java.nio.ByteBuffer.allocate(360+data.length);
        buffer.position(60).put("BOOKMOBI".getBytes(UTF_8));
        buffer.position(76).putShort((short)2).putInt(96).putInt(0).putInt(360);
        buffer.position(96).putShort((short)1).putShort((short)0).putInt(data.length).putShort((short)1);
        buffer.position(112).putInt(0x4d4f4249).putInt(232).putInt(2).putInt(65001).putInt(1).putInt(6);
        buffer.position(360).put(data);
        Path file=Files.write(dir.resolve("contents.mobi"),buffer.array());
        var blocks=BookText.blocks(file,"mobi");
        assertEquals(6,blocks.size());
        assertEquals("第一章 开始",blocks.get(1).text());
        assertEquals(java.util.List.of(0,0,0,2,0,2),blocks.stream().map(BookText.Block::heading).toList());
    }

    @Test void mobiRecords() throws Exception {
        for (int compression : new int[]{1,2}) {
            byte[] data=compression==1 ? "<p>abcabc</p>".getBytes(UTF_8)
                    : new byte[]{'<','p','>','a','b','c',(byte)128,24,'<','/','p','>'};
            var buffer=java.nio.ByteBuffer.allocate(360+data.length);
            buffer.position(60).put("BOOKMOBI".getBytes(UTF_8));
            buffer.position(76).putShort((short)2).putInt(96).putInt(0).putInt(360);
            buffer.position(96).putShort((short)compression).putShort((short)0).putInt(13).putShort((short)1);
            buffer.position(112).putInt(0x4d4f4249).putInt(232).putInt(2).putInt(65001).putInt(1).putInt(6);
            buffer.position(360).put(data);
            Path file=Files.write(dir.resolve("book.mobi"),buffer.array());
            assertEquals("abcabc",BookText.read(file,"mobi").strip());
            buffer.putInt(132,8);
            Path azw=Files.write(dir.resolve("book.azw3"),buffer.array());
            assertEquals("abcabc",BookText.read(azw,"azw3").strip());
            buffer.putShort(108,(short)1);
            Files.write(file,buffer.array());
            assertThrows(java.io.IOException.class,()->BookText.read(file,"mobi"));
        }
        Files.writeString(dir.resolve("ignore.docx"),"");
        assertEquals(2,Library.local(dir).size());
    }

    @Test void multipleLocalDirectories() throws Exception {
        Path first=Files.createDirectory(dir.resolve("目录 A"));
        Path second=Files.createDirectory(dir.resolve("目录 B"));
        Files.writeString(first.resolve("同名.txt"),"甲");
        Files.writeString(second.resolve("同名.txt"),"乙");
        assertEquals(1,Library.scanLocal(first.toString()).books().size());
        var result=Library.scanLocal(first+"\r\n"+dir.resolve("失效")+"\n"+second+"\n"+first+"\n"+dir);
        assertEquals(2,result.books().size());
        assertEquals(1,result.errors().size());
        assertEquals(2,Library.scanLocal(dir+"\n"+first).books().size());
    }

    @Test void davScanAndDownload() throws Exception {
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/dav/", exchange -> {
            try(exchange) {
                boolean list=exchange.getRequestMethod().equals("PROPFIND");
                if(!"Basic dTpw".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(401,-1);
                    return;
                }
                String path=exchange.getRequestURI().getPath();
                if (path.equals("/dav/missing/")) {
                    exchange.sendResponseHeaders(404,-1);
                    return;
                }
                String data=path.equals("/dav/书/") ?
                    "<response><href>sub/</href><collection/></response>" :
                    "<response><href>a%20b.txt</href></response><response><href>/outside.txt</href></response>"
                    +"<response><href>https://example.org/wrong.txt</href></response>";
                byte[] bytes=(list?"<multistatus xmlns='DAV:'>"+data+"</multistatus>":"正文").getBytes(UTF_8);
                exchange.sendResponseHeaders(list?207:200,bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        try {
            String base="http://127.0.0.1:"+server.getAddress().getPort()+"/dav/";
            var client=new Library(base,"书","u","p");
            var books=client.scan(false);
            assertEquals(1,books.size());
            assertEquals("a b",books.get(0).title());
            assertEquals("正文",Files.readString(client.download(books.get(0))));
            var scan=Library.scanRemote(base,"书\n书/sub\nmissing\n技术","u","p",false);
            assertEquals(1,scan.errors().size());
            assertEquals(2,scan.books().size());
            for (var book : scan.books())
                assertEquals("正文",Files.readString(scan.clients().get(book.uri()).download(book)));
            assertThrows(java.io.IOException.class,()->new Library(base,"书","u","wrong").scan(true));
        } finally { server.stop(0); }
    }
}
