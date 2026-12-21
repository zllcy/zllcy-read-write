package com.zllcy.readwrite.model;

import java.nio.file.Path;
import java.util.Objects;

/**
 * 一个打开中的文档的元数据与“已保存基线”。
 * 文本内容本身由编辑器控件持有，并始终以 LF 换行保存于内存中。
 */
public final class Document {
    private final String untitledName;
    private Path path;
    private Language language;
    private EncodingType encoding;
    private LineEnding lineEnding;

    private String savedText;
    private EncodingType savedEncoding;
    private LineEnding savedLineEnding;
    private long lastModifiedMillis;

    private Document(String untitledName, Path path, Language language, EncodingType encoding,
                     LineEnding lineEnding, String savedText, long lastModifiedMillis) {
        this.untitledName = untitledName;
        this.path = path;
        this.language = Objects.requireNonNull(language);
        this.encoding = Objects.requireNonNull(encoding);
        this.lineEnding = Objects.requireNonNull(lineEnding);
        this.savedText = savedText == null ? "" : savedText;
        this.savedEncoding = encoding;
        this.savedLineEnding = lineEnding;
        this.lastModifiedMillis = lastModifiedMillis;
    }

    public static Document untitled(String untitledName) {
        return new Document(untitledName, null, Language.PLAIN, EncodingType.UTF_8,
                LineEnding.defaultForPlatform(), "", 0L);
    }

    public static Document opened(Path path, Language language, EncodingType encoding,
                                  LineEnding lineEnding, String normalizedText, long lastModifiedMillis) {
        Objects.requireNonNull(path);
        return new Document(null, path, language, encoding, lineEnding, normalizedText, lastModifiedMillis);
    }

    /**
     * 当前编辑内容/编码/换行符是否与最后一次保存（或打开）时不同。
     */
    public boolean isDirty(String currentText) {
        if (!savedText.equals(currentText)) {
            return true;
        }
        if (path == null) {
            return false;
        }
        return encoding != savedEncoding || lineEnding != savedLineEnding;
    }

    /**
     * 保存成功后更新基线。
     */
    public void markSaved(Path newPath, String text, Language newLanguage, EncodingType newEncoding,
                          LineEnding newLineEnding, long newLastModifiedMillis) {
        this.path = Objects.requireNonNull(newPath).toAbsolutePath().normalize();
        this.language = Objects.requireNonNull(newLanguage);
        this.savedText = text == null ? "" : text;
        this.savedEncoding = Objects.requireNonNull(newEncoding);
        this.savedLineEnding = Objects.requireNonNull(newLineEnding);
        this.encoding = newEncoding;
        this.lineEnding = newLineEnding;
        this.lastModifiedMillis = newLastModifiedMillis;
    }

    public String displayTitle() {
        if (path != null && path.getFileName() != null) {
            return path.getFileName().toString();
        }
        return untitledName;
    }

    public String displayPath() {
        if (path != null) {
            return path.toString();
        }
        return untitledName + "（尚未保存）";
    }

    public boolean isUntitled() {
        return path == null;
    }

    public String untitledName() {
        return untitledName;
    }

    public Path path() {
        return path;
    }

    public Language language() {
        return language;
    }

    public void setLanguage(Language language) {
        this.language = Objects.requireNonNull(language);
    }

    public EncodingType encoding() {
        return encoding;
    }

    public void setEncoding(EncodingType encoding) {
        this.encoding = Objects.requireNonNull(encoding);
    }

    public LineEnding lineEnding() {
        return lineEnding;
    }

    public void setLineEnding(LineEnding lineEnding) {
        this.lineEnding = Objects.requireNonNull(lineEnding);
    }

    public String savedText() {
        return savedText;
    }

    public EncodingType savedEncoding() {
        return savedEncoding;
    }

    public LineEnding savedLineEnding() {
        return savedLineEnding;
    }

    public long lastModifiedMillis() {
        return lastModifiedMillis;
    }
}
