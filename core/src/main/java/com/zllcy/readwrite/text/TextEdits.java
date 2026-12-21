package com.zllcy.readwrite.text;

import java.util.ArrayList;
import java.util.List;

/**
 * 与界面无关的文本行编辑操作（Tab 缩进 / Shift+Tab 反缩进），便于单元测试。
 */
public final class TextEdits {
    private TextEdits() {
    }

    /**
     * 操作后的完整文本与选区。
     */
    public record Result(String text, int selectionStart, int selectionEnd) {
    }

    /**
     * 按 Tab：空选区时在光标处插入缩进单元；非空选区时缩进选区覆盖的每一行（不包含选区末尾换行后的下一行）。
     */
    public static Result indent(String text, int selStart, int selEnd, String indentUnit) {
        validate(text, selStart, selEnd);
        if (selStart == selEnd) {
            String newText = text.substring(0, selStart) + indentUnit + text.substring(selStart);
            int caret = selStart + indentUnit.length();
            return new Result(newText, caret, caret);
        }

        int indentLength = indentUnit.length();
        int firstLineStart = lineStartOf(text, selStart);
        int blockEnd = effectiveBlockEnd(text, selStart, selEnd);
        int lastIncludedLine = lastIncludedLineStart(text, firstLineStart, blockEnd);

        StringBuilder sb = new StringBuilder(text.length() + indentLength * 4);
        int cursor = 0;
        int newSelStart = selStart;
        int newSelEnd = selEnd;
        int line = firstLineStart;
        while (true) {
            sb.append(text, cursor, line).append(indentUnit);
            cursor = line;
            if (line <= selStart) {
                newSelStart += indentLength;
            }
            if (line < selEnd) {
                newSelEnd += indentLength;
            }
            if (line >= lastIncludedLine) {
                break;
            }
            line = nextLineStart(text, line);
        }
        sb.append(text, cursor, text.length());
        return new Result(sb.toString(), newSelStart, newSelEnd);
    }

    /**
     * 按 Shift+Tab：移除每行行首最多一个缩进单元（优先移除一个制表符或最多 indentUnit.length() 个前导空格）。
     */
    public static Result outdent(String text, int selStart, int selEnd, String indentUnit) {
        validate(text, selStart, selEnd);

        boolean caretOnly = selStart == selEnd;
        int firstLineStart = lineStartOf(text, selStart);
        int blockEnd = caretOnly ? selStart : effectiveBlockEnd(text, selStart, selEnd);
        int lastIncludedLine = caretOnly ? firstLineStart
                : lastIncludedLineStart(text, firstLineStart, blockEnd);

        List<Removal> removals = new ArrayList<>();
        StringBuilder sb = new StringBuilder(text.length());
        int cursor = 0;
        int line = firstLineStart;
        while (true) {
            int lineEnd = text.indexOf('\n', line);
            if (lineEnd < 0) {
                lineEnd = text.length();
            }
            int removeLen = leadingIndentLength(text, line, lineEnd, indentUnit);
            removals.add(new Removal(line, removeLen));
            sb.append(text, cursor, line);
            cursor = line + removeLen;
            if (line >= lastIncludedLine) {
                break;
            }
            line = nextLineStart(text, line);
        }
        sb.append(text, cursor, text.length());
        String newText = sb.toString();

        int newSelStart = mapOffset(removals, selStart);
        int newSelEnd = caretOnly ? newSelStart : mapOffset(removals, selEnd);
        return new Result(newText, newSelStart, newSelEnd);
    }

    /**
     * 返回选区覆盖的最后一行行首偏移（选区末尾若是换行符，不包含换行符之后的下一行）。
     */
    private static int lastIncludedLineStart(String text, int firstLineStart, int blockEnd) {
        int last = firstLineStart;
        int line = firstLineStart;
        while (true) {
            int nextStart = nextLineStart(text, line);
            if (nextStart < 0 || nextStart > blockEnd) {
                return last;
            }
            last = nextStart;
            line = nextStart;
        }
    }

    private static int nextLineStart(String text, int lineStart) {
        int newline = text.indexOf('\n', lineStart);
        return newline < 0 ? -1 : newline + 1;
    }

    private static int leadingIndentLength(String text, int lineStart, int lineEnd, String indentUnit) {
        if (lineStart >= lineEnd) {
            return 0;
        }
        if (text.charAt(lineStart) == '\t') {
            return 1;
        }
        int max = Math.min(indentUnit.length(), lineEnd - lineStart);
        int spaces = 0;
        while (spaces < max && text.charAt(lineStart + spaces) == ' ') {
            spaces++;
        }
        return spaces;
    }

    private static int mapOffset(List<Removal> removals, int offset) {
        int delta = 0;
        for (Removal removal : removals) {
            if (removal.lineStart > offset) {
                break;
            }
            if (offset >= removal.lineStart + removal.removeLen) {
                delta += removal.removeLen;
            } else if (offset > removal.lineStart) {
                delta += offset - removal.lineStart;
            }
        }
        return offset - delta;
    }

    private static int effectiveBlockEnd(String text, int selStart, int selEnd) {
        int blockEnd = selEnd;
        if (selEnd > selStart && text.charAt(selEnd - 1) == '\n') {
            blockEnd = selEnd - 1;
        }
        return blockEnd;
    }

    private static int lineStartOf(String text, int offset) {
        if (offset <= 0) {
            return 0;
        }
        int idx = text.lastIndexOf('\n', offset - 1);
        return idx + 1;
    }

    private static void validate(String text, int selStart, int selEnd) {
        if (text == null) {
            throw new IllegalArgumentException("text 不能为空");
        }
        if (selStart < 0 || selEnd < selStart || selEnd > text.length()) {
            throw new IllegalArgumentException("非法选区：" + selStart + ".." + selEnd);
        }
    }

    private record Removal(int lineStart, int removeLen) {
    }
}
