package com.zllcy.readwrite.io;

import com.zllcy.readwrite.model.EncodingType;
import com.zllcy.readwrite.model.LineEnding;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextFileIOTest {
    @TempDir
    Path tempDir;

    @Test
    void writesAndReadsUtf8WithoutBom() throws IOException {
        Path file = tempDir.resolve("utf8.txt");
        TextFileIO.write(file, "你好\nhello\n", EncodingType.UTF_8, LineEnding.LF);

        byte[] bytes = Files.readAllBytes(file);
        assertArrayEquals(new byte[]{(byte) 0xE4, (byte) 0xBD, (byte) 0xA0},
                new byte[]{bytes[0], bytes[1], bytes[2]});
        assertFalse(EncodingType.startsWith(bytes, EncodingType.UTF_8_BOM.bomBytes()));

        TextFileIO.ReadResult result = TextFileIO.read(file);
        assertEquals("你好\nhello\n", result.content());
        assertEquals(EncodingType.UTF_8, result.encoding());
        assertEquals(LineEnding.LF, result.lineEnding());
        assertFalse(result.binarySuspected());
    }

    @Test
    void detectsAndStripsUtf8Bom() throws IOException {
        Path file = tempDir.resolve("bom.txt");
        TextFileIO.write(file, "中文内容\n第二行", EncodingType.UTF_8_BOM, LineEnding.CRLF);

        byte[] bytes = Files.readAllBytes(file);
        assertArrayEquals(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}, new byte[]{bytes[0], bytes[1], bytes[2]});
        assertTrue(containsSequence(bytes, new byte[]{'\r', '\n'}));

        TextFileIO.ReadResult result = TextFileIO.read(file);
        assertEquals(EncodingType.UTF_8_BOM, result.encoding());
        assertEquals("中文内容\n第二行", result.content());
        assertEquals(LineEnding.CRLF, result.lineEnding());
    }

    @Test
    void fallsBackToGb18030ForNonUtf8Bytes() throws IOException {
        Path file = tempDir.resolve("gbk.txt");
        Charset gb18030 = Charset.forName("GB18030");
        Files.write(file, "中文日志\n第一行".getBytes(gb18030));

        TextFileIO.ReadResult result = TextFileIO.read(file);
        assertEquals(EncodingType.GB18030, result.encoding());
        assertEquals("中文日志\n第一行", result.content());
        assertEquals(LineEnding.LF, result.lineEnding());
    }

    @Test
    void detectsUtf16LittleAndBigEndianWithBom() throws IOException {
        Path le = tempDir.resolve("le.txt");
        byte[] leText = "abc\n你好".getBytes(StandardCharsets.UTF_16LE);
        byte[] leBytes = new byte[2 + leText.length];
        leBytes[0] = (byte) 0xFF;
        leBytes[1] = (byte) 0xFE;
        System.arraycopy(leText, 0, leBytes, 2, leText.length);
        Files.write(le, leBytes);

        TextFileIO.ReadResult leResult = TextFileIO.read(le);
        assertEquals(EncodingType.UTF_16_LE, leResult.encoding());
        assertEquals("abc\n你好", leResult.content());
        assertEquals(LineEnding.LF, leResult.lineEnding());

        TextFileIO.write(le, "abc\n你好", EncodingType.UTF_16_LE, LineEnding.LF);
        assertEquals(EncodingType.UTF_16_LE, TextFileIO.read(le).encoding());
        assertEquals("abc\n你好", TextFileIO.read(le).content());

        Path be = tempDir.resolve("be.txt");
        TextFileIO.write(be, "你好\r\nbe", EncodingType.UTF_16_BE, LineEnding.CRLF);
        TextFileIO.ReadResult beResult = TextFileIO.read(be);
        assertEquals(EncodingType.UTF_16_BE, beResult.encoding());
        assertEquals("你好\nbe", beResult.content());
        assertEquals(LineEnding.CRLF, beResult.lineEnding());
    }

    @Test
    void convertsLineEndingsAndDetectsFirstOne() throws IOException {
        Path crlf = tempDir.resolve("crlf.txt");
        TextFileIO.write(crlf, "a\nb\nc", EncodingType.UTF_8, LineEnding.CRLF);
        assertArrayEquals("a\r\nb\r\nc".getBytes(StandardCharsets.UTF_8), Files.readAllBytes(crlf));
        TextFileIO.ReadResult result = TextFileIO.read(crlf);
        assertEquals("a\nb\nc", result.content());
        assertEquals(LineEnding.CRLF, result.lineEnding());

        Path cr = tempDir.resolve("cr.txt");
        TextFileIO.write(cr, "a\nb", EncodingType.UTF_8, LineEnding.CR);
        assertArrayEquals("a\rb".getBytes(StandardCharsets.UTF_8), Files.readAllBytes(cr));
        TextFileIO.ReadResult crResult = TextFileIO.read(cr);
        assertEquals("a\nb", crResult.content());
        assertEquals(LineEnding.CR, crResult.lineEnding());

        // 混合换行符：以第一次出现的为准，内部统一为 LF
        Path mixed = tempDir.resolve("mixed.txt");
        Files.writeString(mixed, "a\r\nb\nc\rd");
        TextFileIO.ReadResult mixedResult = TextFileIO.read(mixed);
        assertEquals("a\nb\nc\nd", mixedResult.content());
        assertEquals(LineEnding.CRLF, mixedResult.lineEnding());
    }

    @Test
    void forcedReopenGetsStringEncodingTypeAndStripsMatchingBom() throws IOException {
        Path bom = tempDir.resolve("bom.txt");
        TextFileIO.write(bom, "hello", EncodingType.UTF_8_BOM, LineEnding.LF);

        TextFileIO.ReadResult viaUtf8 = TextFileIO.read(bom, EncodingType.UTF_8);
        assertEquals(EncodingType.UTF_8_BOM, viaUtf8.encoding());
        assertEquals("hello", viaUtf8.content());

        TextFileIO.ReadResult forcedBom = TextFileIO.read(bom, EncodingType.UTF_8_BOM);
        assertEquals("hello", forcedBom.content());
        assertEquals(EncodingType.UTF_8_BOM, forcedBom.encoding());
    }

    @Test
    void forcedReopenDecodesWithGbk() throws IOException {
        Path file = tempDir.resolve("gbk.txt");
        Files.write(file, "中文测试".getBytes(Charset.forName("GB18030")));
        TextFileIO.ReadResult result = TextFileIO.read(file, EncodingType.GBK);
        assertEquals("中文测试", result.content());
        assertEquals(EncodingType.GBK, result.encoding());
    }

    @Test
    void throwsWhenEncodingCannotRepresentText() {
        Path file = tempDir.resolve("emoji.txt");
        IOException error = assertThrows(IOException.class,
                () -> TextFileIO.write(file, "表情 😀 无法用 GBK 表示", EncodingType.GBK, LineEnding.LF));
        assertTrue(error.getMessage().contains("GBK"), error.getMessage());
        // 写入失败不应留下目标文件或临时文件
        assertFalse(Files.exists(file));
    }

    @Test
    void writeReplacesExistingFileAtomicallyWithoutLeavingTempFiles() throws IOException {
        Path file = tempDir.resolve("data.json");
        Files.writeString(file, "old content that is longer");
        TextFileIO.write(file, "{\"a\":1}", EncodingType.UTF_8, LineEnding.LF);
        assertEquals("{\"a\":1}", Files.readString(file));

        try (var stream = Files.list(tempDir)) {
            List<Path> entries = stream.toList();
            assertEquals(List.of(file), entries);
        }
    }

    @Test
    void writeFailsWhenParentDirectoryMissing() {
        Path file = tempDir.resolve("missing-dir").resolve("a.txt");
        assertThrows(IOException.class, () -> TextFileIO.write(file, "x", EncodingType.UTF_8, LineEnding.LF));
    }

    @Test
    void flagsBinarySuspectedForNulBytesButKeepsOpening() throws IOException {
        Path file = tempDir.resolve("binary.dat");
        Files.write(file, new byte[]{'A', 0, 'B', 'C'});
        TextFileIO.ReadResult result = TextFileIO.read(file);
        assertTrue(result.binarySuspected());
        assertEquals(EncodingType.UTF_8, result.encoding());
    }

    @Test
    void emptyFileReadsAsEmptyWithPlatformDefaultLineEnding() throws IOException {
        Path file = tempDir.resolve("empty.txt");
        Files.write(file, new byte[0]);
        TextFileIO.ReadResult result = TextFileIO.read(file);
        assertEquals("", result.content());
        assertEquals(EncodingType.UTF_8, result.encoding());
        assertEquals(LineEnding.defaultForPlatform(), result.lineEnding());
        assertFalse(result.binarySuspected());
    }

    @Test
    void encodeNormalizesMixedInputBeforeApplyingLineEnding() throws IOException {
        byte[] bytes = TextFileIO.encode("a\r\nb\rc\n", EncodingType.UTF_8, LineEnding.LF);
        assertEquals("a\nb\nc\n", new String(bytes, StandardCharsets.UTF_8));
    }

    private static boolean containsSequence(byte[] data, byte[] sequence) {
        outer:
        for (int i = 0; i + sequence.length <= data.length; i++) {
            for (int j = 0; j < sequence.length; j++) {
                if (data[i + j] != sequence[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
