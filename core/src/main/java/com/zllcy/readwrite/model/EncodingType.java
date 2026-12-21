package com.zllcy.readwrite.model;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 编辑器支持的文本编码，以及基于 BOM / UTF-8 合法性的自动检测。
 */
public enum EncodingType {
    UTF_8("UTF-8", StandardCharsets.UTF_8, new byte[0]),
    UTF_8_BOM("UTF-8 BOM", StandardCharsets.UTF_8, new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}),
    GB18030("GB18030", Charset.forName("GB18030"), new byte[0]),
    GBK("GBK", Charset.forName("GBK"), new byte[0]),
    UTF_16_LE("UTF-16 LE", StandardCharsets.UTF_16LE, new byte[]{(byte) 0xFF, (byte) 0xFE}),
    UTF_16_BE("UTF-16 BE", StandardCharsets.UTF_16BE, new byte[]{(byte) 0xFE, (byte) 0xFF});

    private final String displayName;
    private final Charset charset;
    private final byte[] bom;

    EncodingType(String displayName, Charset charset, byte[] bom) {
        this.displayName = displayName;
        this.charset = charset;
        this.bom = bom;
    }

    public String displayName() {
        return displayName;
    }

    public Charset charset() {
        return charset;
    }

    public boolean hasBom() {
        return bom.length > 0;
    }

    /** 返回 BOM 字节的副本。 */
    public byte[] bomBytes() {
        return bom.clone();
    }

    /** 状态栏“重新打开为”可选的编码。 */
    public static List<EncodingType> reopenOptions() {
        return List.of(UTF_8, GB18030, GBK, UTF_16_LE, UTF_16_BE);
    }

    /**
     * 自动检测结果。
     *
     * @param encoding         检测出的编码
     * @param bomLength        文件开头 BOM 占用的字节数
     * @param binarySuspected  是否疑似二进制文件（非 UTF-16 且包含 NUL 字节）
     */
    public record Detection(EncodingType encoding, int bomLength, boolean binarySuspected) {
    }

    public static Detection detect(byte[] bytes) {
        if (startsWith(bytes, UTF_8_BOM.bom)) {
            return new Detection(UTF_8_BOM, 3, false);
        }
        if (startsWith(bytes, UTF_16_LE.bom)) {
            return new Detection(UTF_16_LE, 2, false);
        }
        if (startsWith(bytes, UTF_16_BE.bom)) {
            return new Detection(UTF_16_BE, 2, false);
        }
        boolean binary = containsNul(bytes);
        if (isValidUtf8(bytes)) {
            return new Detection(UTF_8, 0, binary);
        }
        return new Detection(GB18030, 0, binary);
    }

    public static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes == null || prefix == null || bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidUtf8(byte[] bytes) {
        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    private static boolean containsNul(byte[] bytes) {
        for (byte b : bytes) {
            if (b == 0) {
                return true;
            }
        }
        return false;
    }
}
