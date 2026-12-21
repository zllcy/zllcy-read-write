package com.zllcy.readwrite.io;

import com.zllcy.readwrite.model.EncodingType;
import com.zllcy.readwrite.model.LineEnding;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/**
 * 文本文件读写：自动识别编码与换行符，保存时按目标编码/换行符写回。
 */
public final class TextFileIO {
    private TextFileIO() {
    }

    /**
     * 读取结果。content 已去除 BOM 并统一为 LF 换行。
     */
    public record ReadResult(String content, EncodingType encoding, LineEnding lineEnding,
                             boolean binarySuspected) {
    }

    /**
     * 自动检测编码并读取文件。
     */
    public static ReadResult read(Path path) throws IOException {
        Objects.requireNonNull(path, "path");
        byte[] bytes = Files.readAllBytes(path);
        EncodingType.Detection detection = EncodingType.detect(bytes);
        String decoded = decode(bytes, detection.bomLength(), detection.encoding().charset(), false);
        return buildResult(decoded, detection.encoding(), detection.binarySuspected());
    }

    /**
     * 以指定编码强制重新解码文件（用于“以其他编码重新打开”）。
     * 若文件开头恰好存在与所选编码匹配的 BOM，会保留对应的 BOM 编码类型。
     */
    public static ReadResult read(Path path, EncodingType forcedEncoding) throws IOException {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(forcedEncoding, "forcedEncoding");
        byte[] bytes = Files.readAllBytes(path);

        EncodingType effective = forcedEncoding;
        int offset = 0;
        switch (forcedEncoding) {
            case UTF_8_BOM -> {
                if (EncodingType.startsWith(bytes, EncodingType.UTF_8_BOM.bomBytes())) {
                    offset = 3;
                }
            }
            case UTF_8 -> {
                if (EncodingType.startsWith(bytes, EncodingType.UTF_8_BOM.bomBytes())) {
                    offset = 3;
                    effective = EncodingType.UTF_8_BOM;
                }
            }
            case UTF_16_LE -> {
                if (EncodingType.startsWith(bytes, EncodingType.UTF_16_LE.bomBytes())) {
                    offset = 2;
                }
            }
            case UTF_16_BE -> {
                if (EncodingType.startsWith(bytes, EncodingType.UTF_16_BE.bomBytes())) {
                    offset = 2;
                }
            }
            case GB18030, GBK -> offset = 0;
        }

        String decoded = decode(bytes, offset, effective.charset(), false);
        return buildResult(decoded, effective, false);
    }

    /**
     * 将内存中的 LF 文本按指定换行符与编码写入文件（先写临时文件再替换，避免写一半损坏原文件）。
     */
    public static void write(Path path, String lfContent, EncodingType encoding, LineEnding lineEnding)
            throws IOException {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(encoding, "encoding");
        Objects.requireNonNull(lineEnding, "lineEnding");

        byte[] bytes = encode(lfContent, encoding, lineEnding);
        Path target = path.toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent == null) {
            throw new IOException("无效的文件路径：" + path);
        }
        if (!Files.isDirectory(parent)) {
            throw new IOException("目标目录不存在：" + parent);
        }

        Path temp = Files.createTempFile(parent, ".zllcy-read-write-", ".tmp");
        try {
            Files.write(temp, bytes);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * 生成最终写入磁盘的字节（不含任何隐式转换）。包级可见以便单元测试。
     */
    static byte[] encode(String lfContent, EncodingType encoding, LineEnding lineEnding) throws IOException {
        String normalized = LineEnding.normalizeToLf(lfContent == null ? "" : lfContent);
        String withLineEndings = lineEnding.apply(normalized);

        byte[] textBytes;
        try {
            CharsetEncoder encoder = encoding.charset().newEncoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            ByteBuffer buffer = encoder.encode(CharBuffer.wrap(withLineEndings));
            textBytes = new byte[buffer.remaining()];
            buffer.get(textBytes);
        } catch (CharacterCodingException e) {
            throw new IOException("编码 " + encoding.displayName()
                    + " 无法表示文本中的部分字符，请改用 UTF-8 或 UTF-16 编码后保存。", e);
        }

        byte[] bom = encoding.bomBytes();
        if (bom.length == 0) {
            return textBytes;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(bom.length + textBytes.length);
        out.write(bom, 0, bom.length);
        out.write(textBytes, 0, textBytes.length);
        return out.toByteArray();
    }

    private static ReadResult buildResult(String decoded, EncodingType encoding, boolean binarySuspected) {
        // 跳过可能残留的 BOM 字符
        String text = decoded;
        if (!text.isEmpty() && text.charAt(0) == '﻿') {
            text = text.substring(1);
        }
        LineEnding lineEnding = LineEnding.detect(text);
        String normalized = LineEnding.normalizeToLf(text);
        return new ReadResult(normalized, encoding, lineEnding, binarySuspected);
    }

    private static String decode(byte[] bytes, int offset, Charset charset, boolean strict) throws IOException {
        CharsetDecoder decoder = charset.newDecoder()
                .onMalformedInput(strict ? CodingErrorAction.REPORT : CodingErrorAction.REPLACE)
                .onUnmappableCharacter(strict ? CodingErrorAction.REPORT : CodingErrorAction.REPLACE);
        try {
            return decoder.decode(ByteBuffer.wrap(bytes, offset, bytes.length - offset)).toString();
        } catch (CharacterCodingException e) {
            throw new IOException("无法使用 " + charset.displayName() + " 解码文件内容。", e);
        }
    }
}
