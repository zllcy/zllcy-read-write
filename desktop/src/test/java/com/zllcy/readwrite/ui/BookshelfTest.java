package com.zllcy.readwrite.ui;

import com.zllcy.readwrite.library.Library.Book;
import java.net.URI;
import java.util.List;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class BookshelfTest {
    @Test void scanUnitRoundTrip() {
        for (int total:new int[]{0,45,60,90,1440,2880,525600}) {
            var unit=Bookshelf.ScanUnit.display(total);
            assertEquals(total,unit.toMinutes(Integer.toString(total/unit.factor)));
        }
        assertEquals(Bookshelf.ScanUnit.MINUTES,Bookshelf.ScanUnit.display(90));
        assertEquals(Bookshelf.ScanUnit.HOURS,Bookshelf.ScanUnit.display(120));
        assertEquals(Bookshelf.ScanUnit.DAYS,Bookshelf.ScanUnit.display(1440));
        assertEquals(-1,Bookshelf.ScanUnit.DAYS.toMinutes("366"));
        assertEquals(-1,Bookshelf.ScanUnit.HOURS.toMinutes("8761"));
    }

    @Test void scanIntervalBounds() {
        assertEquals(0,Bookshelf.minutes("0"));
        assertEquals(525600,Bookshelf.minutes("525600"));
        for (String invalid:List.of("-1","525601","abc",""))
            assertEquals(-1,Bookshelf.minutes(invalid));
    }

    @Test void allBooksPrefersLocalWithoutChangingSources() {
        var local = new Book("技术.EPUB", URI.create("file:///D:/a/技术.EPUB"), "书内标题", "作者", "");
        var other = new Book("技术.EPUB", URI.create("file:///D:/b/技术.EPUB"));
        var duplicate = new Book("技术.epub", URI.create("https://example.org/技术.epub"));
        var pdf = new Book("技术.pdf", URI.create("https://example.org/技术.pdf"));
        var remote = List.of(duplicate, pdf);
        assertEquals(List.of(local, other, pdf), Bookshelf.allBooks(List.of(local,other),remote));
        assertEquals(remote, Bookshelf.allBooks(List.of(),remote));
    }

    @Test void currentChapterFollowsReadingPositionInBothDirections() {
        var entries=java.util.List.of(new ReadingPane.Entry(2,"前言"),
                new ReadingPane.Entry(10,"第一章"),new ReadingPane.Entry(13,"第一节",1));
        var doc=new ReadingPane.Document(null,null,false,java.util.List.of(),entries,java.util.List.of());
        assertEquals(-1,doc.chapterAt(0));
        assertEquals(1,doc.chapterAt(10));
        assertEquals(2,doc.chapterAt(15));
        assertEquals(1,doc.chapterAt(12));
        assertEquals(0,doc.chapterAt(2));
    }

    @Test void rendersPdfPage(@TempDir Path dir) throws Exception {
        Path path=dir.resolve("book.pdf");
        try (var doc=new PDDocument()) {
            doc.addPage(new PDPage(new PDRectangle(100,200)));
            doc.addPage(new PDPage(new PDRectangle(200,100)));
            doc.save(path.toFile());
        }
        var page=Bookshelf.pdfPage(path,1);
        assertEquals(500,page.getWidth());
        assertEquals(250,page.getHeight());
    }
}
