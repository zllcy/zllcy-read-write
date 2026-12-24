package com.zllcy.readwrite.library;

import com.zllcy.readwrite.io.TextFileIO;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import org.w3c.dom.*;

public final class BookText {
    private static final int LIMIT = 32 * 1024 * 1024;
    private int remaining = LIMIT;

    public static String read(Path file, String type) throws Exception {
        if (type.equals("mobi") || type.equals("azw3")) return MobiReader.read(file);
        if (!type.equals("epub")) {
            if (Files.size(file) > LIMIT) throw new IOException("文本超过 32 MB，请使用编辑器打开");
            var result = TextFileIO.read(file);
            if (result.binarySuspected()) throw new IOException("无法识别文本编码");
            return result.content();
        }
        return blocks(file,type).stream().map(Block::text).collect(java.util.stream.Collectors.joining("\n"));
    }

    public record Block(String text, int heading, boolean code, String image) {}

    private static final java.util.regex.Pattern TITLE = java.util.regex.Pattern.compile(
            "^(第[零〇一二三四五六七八九十百千万两0-9]+[卷章节篇部回]|序言|前言|附录|尾声|Chapter\\s+\\d+|\\d+(\\.\\d+){0,3}\\s+\\S).*",
            java.util.regex.Pattern.CASE_INSENSITIVE);

    public static List<Block> blocks(Path file, String type) throws Exception {
        List<Block> result = new ArrayList<>();
        if (type.equals("epub")) {
            try (var zip = new ZipFile(file.toFile())) { new BookText().epub(zip,result); }
        } else if (type.equals("mobi") || type.equals("azw3")) {
            BitSet links=new BitSet();
            String text=MobiReader.read(file,links);
            int offset=0;
            for (String raw : (Iterable<String>)text.lines()::iterator) {
                String line=raw.strip();
                int start=offset+raw.indexOf(line);
                boolean title=line.length()<80 && TITLE.matcher(line).matches();
                add(result,line,title && !links.get(start)?2:0,false);
                offset+=raw.length()+1;
            }
        } else {
            read(file,type).lines().map(String::strip).filter(line -> !line.isEmpty()).forEach(line ->
                add(result,line,line.length()<80 && TITLE.matcher(line).matches()?2:0,false));
        }
        if (result.isEmpty()) throw new IOException("未找到可阅读的正文");
        return result;
    }

    private static void add(List<Block> out, String value, int heading, boolean code) {
        String text=code?value.stripTrailing():value.strip();
        if (text.isBlank()) return;
        for (int start=0; start<text.length();) {
            int end=Math.min(start+900,text.length());
            if (end<text.length() && Character.isLowSurrogate(text.charAt(end))) end--;
            out.add(new Block(text.substring(start,end),heading,code,null));
            start=end;
        }
    }

    private Document part(ZipFile zip, String path) throws Exception {
        var entry = zip.getEntry(path);
        if (entry == null) throw new IOException("缺少文档内容 " + path);
        try (var in = zip.getInputStream(entry)) {
            byte[] data = in.readNBytes(remaining + 1);
            remaining -= data.length;
            if (remaining < 0) throw new IOException("文档解压后超过 32 MB");
            return Library.xml(data);
        }
    }

    private record PackageInfo(URI base, Document metadata) {}

    private PackageInfo packageInfo(ZipFile zip) throws Exception {
        Node file = part(zip,"META-INF/container.xml").getElementsByTagNameNS("*","rootfile").item(0);
        if (!(file instanceof Element root)) throw new IOException("EPUB 缺少目录");
        String path = root.getAttribute("full-path");
        URI base = new URI(null, null, "/" + path, null);
        return new PackageInfo(base, part(zip, path));
    }

    public static Library.Book describe(Path path, Library.Book book) {
        try (var zip = new ZipFile(path.toFile())) {
            var info = new BookText().packageInfo(zip);
            var doc = info.metadata;
            Node title = doc.getElementsByTagNameNS("*","title").item(0);
            Node author = doc.getElementsByTagNameNS("*","creator").item(0);
            String entry=coverPath(info.base,doc);
            var image=entry==null?null:zip.getEntry(entry);
            String cover="";
            if (image!=null && image.getSize()>0 && image.getSize()<=4*1024*1024)
                cover="jar:"+path.toUri().toASCIIString()+"!"+new URI(null,null,"/"+entry,null).toASCIIString();
            return new Library.Book(book.name(),book.uri(),title == null ? book.title() : title.getTextContent().trim(),
                    author == null ? "" : author.getTextContent().trim(),cover);
        } catch (Exception ignored) {
            return book;
        }
    }

    @FunctionalInterface
    public interface ArchiveReader {
        byte[] read(String entry) throws IOException;
    }

    public static String epubCover(ArchiveReader archive) throws Exception {
        var container=Library.xml(archive.read("META-INF/container.xml"));
        Node file=container.getElementsByTagNameNS("*","rootfile").item(0);
        if (!(file instanceof Element root)) return null;
        String path=root.getAttribute("full-path");
        return coverPath(new URI(null,null,"/"+path,null),Library.xml(archive.read(path)));
    }

    private static String coverPath(URI base,Document doc) {
        String coverId = "";
        var meta = doc.getElementsByTagNameNS("*","meta");
        for (int i=0; i<meta.getLength(); i++) {
            var item = (Element)meta.item(i);
            if ("cover".equals(item.getAttribute("name"))) coverId=item.getAttribute("content");
        }
        var items = doc.getElementsByTagNameNS("*","item");
        for (int i=0; i<items.getLength(); i++) {
            var item = (Element)items.item(i);
            if (item.getAttribute("properties").contains("cover-image") ||
                    (!coverId.isEmpty() && coverId.equals(item.getAttribute("id")))) {
                return base.resolve(item.getAttribute("href").replace(" ","%20")).getPath().substring(1);
            }
        }
        return null;
    }

    private void epub(ZipFile zip, List<Block> result) throws Exception {
        var info = packageInfo(zip);
        URI base = info.base;
        Document opf = info.metadata;
        Map<String,String> items = new HashMap<>();
        NodeList manifest = opf.getElementsByTagNameNS("*","item");
        for (int i=0; i<manifest.getLength(); i++) {
            Element item = (Element) manifest.item(i);
            if (item.getAttribute("media-type").contains("html"))
                items.put(item.getAttribute("id"), item.getAttribute("href"));
        }
        NodeList spine = opf.getElementsByTagNameNS("*","itemref");
        for (int i=0; i<spine.getLength(); i++) {
            String href = items.get(((Element)spine.item(i)).getAttribute("idref"));
            if (href == null) continue;
            URI chapter = base.resolve(href.replace(" ", "%20"));
            if (chapter.isAbsolute() || chapter.getAuthority() != null) continue;
            var entry=zip.getEntry(chapter.getPath().substring(1));
            if (entry==null) continue;
            try (var input=zip.getInputStream(entry)) {
                byte[] data=input.readNBytes(remaining+1);
                remaining-=data.length;
                if (remaining<0) throw new IOException("EPUB 正文超过 32 MB");
                var body=org.jsoup.Jsoup.parse(new String(data,StandardCharsets.UTF_8)).body();
                body.select("script,style,noscript").remove();
                StringBuilder pending=new StringBuilder();
                visit(body,chapter,result,pending);
                flush(result,pending);
            }
        }
    }

    private static void flush(List<Block> out, StringBuilder pending) {
        add(out,pending.toString(),0,false);
        pending.setLength(0);
    }

    private static void visit(org.jsoup.nodes.Node node, URI chapter,List<Block> out,StringBuilder pending) {
        if (node instanceof org.jsoup.nodes.TextNode t) {
            pending.append(t.text());
            return;
        }
        if (!(node instanceof org.jsoup.nodes.Element e)) return;
        String tag=e.normalName();
        if (e.isBlock() || tag.equals("br")) flush(out,pending);
        if (tag.matches("h[1-6]")) {
            add(out,e.text(),tag.charAt(1)-'0',false);
        } else if (tag.equals("pre")) {
            add(out,e.wholeText(),0,true);
        } else if (tag.equals("img") || tag.equals("image")) {
            String src=tag.equals("img") ? e.attr("src") : e.attr("xlink:href");
            if (src.isBlank()) src=e.attr("href");
            if (src.isBlank()) return;
            try {
                URI u=chapter.resolve(src.replace(" ","%20"));
                if (u.isAbsolute() || u.getAuthority()!=null || !u.getPath().startsWith("/")) return;
                flush(out,pending);
                out.add(new Block(e.attr("alt"),0,false,u.getPath().substring(1)));
            } catch (IllegalArgumentException ignored) { /* broken image reference */ }
        } else {
            if (tag.equals("li")) pending.append("•  ");
            for (var child:e.childNodes()) visit(child,chapter,out,pending);
            if (tag.equals("td") || tag.equals("th")) pending.append("    ");
            if (e.isBlock()) flush(out,pending);
        }
    }
}
