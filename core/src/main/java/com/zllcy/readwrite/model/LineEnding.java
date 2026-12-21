package com.zllcy.readwrite.model;

/**
 * 换行符类型。编辑器内部统一使用 LF（\n），保存时再转换为目标换行符。
 */
public enum LineEnding {
    CRLF("CRLF", "\r\n"),
    LF("LF", "\n"),
    CR("CR", "\r");

    private final String displayName;
    private final String separator;

    LineEnding(String displayName, String separator) {
        this.displayName = displayName;
        this.separator = separator;
    }

    public String displayName() {
        return displayName;
    }

    public String separator() {
        return separator;
    }

    /**
     * 根据文本中第一次出现的换行符判断换行类型；没有换行符时使用当前平台默认值。
     */
    public static LineEnding detect(CharSequence text) {
        if (text != null) {
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '\r') {
                    return (i + 1 < text.length() && text.charAt(i + 1) == '\n') ? CRLF : CR;
                }
                if (c == '\n') {
                    return LF;
                }
            }
        }
        return defaultForPlatform();
    }

    public static LineEnding defaultForPlatform() {
        String sep = System.lineSeparator();
        if ("\r\n".equals(sep)) {
            return CRLF;
        }
        if ("\r".equals(sep)) {
            return CR;
        }
        return LF;
    }

    /**
     * 将文本统一为 LF 换行。
     */
    public static String normalizeToLf(String text) {
        if (text == null || text.indexOf('\r') < 0) {
            return text == null ? "" : text;
        }
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }

    /**
     * 将内部 LF 文本转换为当前换行符。
     */
    public String apply(String lfText) {
        if (lfText == null || lfText.isEmpty()) {
            return lfText == null ? "" : lfText;
        }
        if (this == LF) {
            return lfText;
        }
        return lfText.replace("\n", separator);
    }
}
