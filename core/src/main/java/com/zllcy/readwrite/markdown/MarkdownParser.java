package com.zllcy.readwrite.markdown;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 轻量 Markdown 解析器：把源文本解析为块级 / 行内 AST，供桌面端阅读预览与后续 Android 端复用。
 * 支持标题、段落、围栏代码块、引用、有序 / 无序 / 任务列表（可嵌套）、分隔线、
 * GFM 表格以及常见的行内标记；不执行原始 HTML，也不依赖第三方库。
 */
public final class MarkdownParser {
    private static final Pattern FENCE_OPEN = Pattern.compile("^ {0,3}(`{3,}|~{3,})[ \\t]*([^`]*)$");
    private static final Pattern ATX_HEADING = Pattern.compile("^ {0,3}(#{1,6})(?:[ \\t]+(.*?))?[ \\t]*#*[ \\t]*$");
    private static final Pattern THEMATIC_BREAK = Pattern.compile(
            "^ {0,3}(?:(?:-[ \\t]*){3,}|(?:\\*[ \\t]*){3,}|(?:_[ \\t]*){3,})$");
    private static final Pattern SETEXT_UNDERLINE = Pattern.compile("^ {0,3}(=+|-+)[ \\t]*$");
    private static final Pattern QUOTE_PREFIX = Pattern.compile("^ {0,3}> ?");
    private static final Pattern LIST_LINE = Pattern.compile(
            "^( *)([-+*]|(\\d{1,9})([.)]))([ \\t]+)(.*)$");
    private static final Pattern TABLE_SEPARATOR = Pattern.compile(
            "^ {0,3}\\|?[ \\t]*:?-{1,}:?[ \\t]*(\\|[ \\t]*:?-{1,}:?[ \\t]*)*\\|?$");
    private static final Pattern TASK_PREFIX = Pattern.compile("^\\[([ xX])\\](?:[ \\t]+|$)");

    private static final int MAX_INLINE_DEPTH = 16;

    private MarkdownParser() {
    }

    public static List<MarkdownBlock> parse(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        if (!normalized.isEmpty() && normalized.charAt(0) == '\uFEFF') {
            normalized = normalized.substring(1);
        }
        return parseLines(Arrays.asList(normalized.split("\n", -1)));
    }

    /** 供测试与预览复用：解析单个行内片段。 */
    public static List<MarkdownInline> parseInline(String text) {
        return MarkdownInlineParser.parse(text == null ? "" : text, 0);
    }

    private static List<MarkdownBlock> parseLines(List<String> lines) {
        List<MarkdownBlock> blocks = new ArrayList<>();
        int i = 0;
        int n = lines.size();
        while (i < n) {
            String line = lines.get(i);
            if (isBlank(line)) {
                i++;
                continue;
            }

            Fence fence = matchFenceOpen(line);
            if (fence != null) {
                List<String> codeLines = new ArrayList<>();
                i++;
                while (i < n && !isClosingFence(lines.get(i), fence)) {
                    codeLines.add(lines.get(i));
                    i++;
                }
                if (i < n) {
                    i++;
                }
                String language = firstWord(fence.info);
                blocks.add(new MarkdownBlock.CodeBlock(language, String.join("\n", codeLines)));
                continue;
            }

            Matcher heading = ATX_HEADING.matcher(line);
            if (heading.matches()) {
                int level = heading.group(1).length();
                String content = heading.group(2) == null ? "" : stripClosingHashes(heading.group(2));
                blocks.add(new MarkdownBlock.Heading(level, parseInline(content)));
                i++;
                continue;
            }

            if (isThematicBreak(line)) {
                blocks.add(new MarkdownBlock.ThematicBreak());
                i++;
                continue;
            }

            if (QUOTE_PREFIX.matcher(line).find()) {
                List<String> quoteLines = new ArrayList<>();
                while (i < n) {
                    String current = lines.get(i);
                    Matcher prefix = QUOTE_PREFIX.matcher(current);
                    if (prefix.find()) {
                        quoteLines.add(current.substring(prefix.end()));
                        i++;
                    } else if (!isBlank(current)) {
                        quoteLines.add(current);
                        i++;
                    } else {
                        break;
                    }
                }
                blocks.add(new MarkdownBlock.BlockQuote(parseLines(quoteLines)));
                continue;
            }

            if (i + 1 < n && isTableStart(line, lines.get(i + 1))) {
                i = parseTable(lines, i, blocks);
                continue;
            }

            ListMatch listMatch = matchListLine(line);
            if (listMatch != null) {
                i = parseList(lines, i, listMatch, blocks);
                continue;
            }

            if (i + 1 < n && isSetextUnderline(lines.get(i + 1))) {
                int level = lines.get(i + 1).trim().startsWith("=") ? 1 : 2;
                blocks.add(new MarkdownBlock.Heading(level, parseInline(trim(line))));
                i += 2;
                continue;
            }

            List<String> paragraph = new ArrayList<>();
            while (i < n && !isBlank(lines.get(i))) {
                if (!paragraph.isEmpty() && startsNewBlock(lines, i)) {
                    break;
                }
                paragraph.add(lines.get(i));
                i++;
            }
            blocks.add(new MarkdownBlock.Paragraph(parseInline(String.join("\n", paragraph))));
        }
        return blocks;
    }

    // ---------- 列表 ----------

    private static int parseList(List<String> lines, int start, ListMatch first, List<MarkdownBlock> blocks) {
        List<MarkdownBlock.ListItem> items = new ArrayList<>();
        int i = start;
        int n = lines.size();
        boolean ordered = first.ordered;
        int startNumber = first.startNumber;
        int baseIndent = first.indent;

        while (i < n) {
            ListMatch match = matchListLine(lines.get(i));
            if (match == null || match.ordered != ordered || match.indent != baseIndent) {
                break;
            }
            int contentIndent = match.contentIndent;
            List<String> itemLines = new ArrayList<>();
            String firstContent = match.content;
            boolean task = false;
            boolean checked = false;
            Matcher taskMatcher = TASK_PREFIX.matcher(firstContent);
            if (taskMatcher.find()) {
                task = true;
                checked = !taskMatcher.group(1).equals(" ");
                firstContent = firstContent.substring(taskMatcher.end());
            }
            itemLines.add(firstContent);
            i++;

            while (i < n) {
                String current = lines.get(i);
                if (isBlank(current)) {
                    int lookahead = i + 1;
                    while (lookahead < n && isBlank(lines.get(lookahead))) {
                        lookahead++;
                    }
                    if (lookahead >= n) {
                        break;
                    }
                    String next = lines.get(lookahead);
                    ListMatch nextMatch = matchListLine(next);
                    boolean sameList = nextMatch != null && nextMatch.ordered == ordered
                            && nextMatch.indent == baseIndent;
                    if (sameList || leadingSpaces(next) >= contentIndent) {
                        itemLines.add("");
                        i++;
                        continue;
                    }
                    break;
                }
                ListMatch nextMatch = matchListLine(current);
                if (nextMatch != null && nextMatch.ordered == ordered && nextMatch.indent == baseIndent) {
                    break;
                }
                if (leadingSpaces(current) >= contentIndent) {
                    itemLines.add(stripIndent(current, contentIndent));
                    i++;
                    continue;
                }
                if (leadingSpaces(current) > baseIndent) {
                    int strip = Math.min(leadingSpaces(current), contentIndent);
                    itemLines.add(stripIndent(current, strip));
                    i++;
                    continue;
                }
                if (startsNewBlock(lines, i)) {
                    break;
                }
                // 懒惰续行：直接作为当前列表项的段落内容。
                itemLines.add(current);
                i++;
            }

            items.add(new MarkdownBlock.ListItem(task, checked, parseLines(itemLines)));
        }

        blocks.add(new MarkdownBlock.ListBlock(ordered, startNumber, items));
        return i;
    }

    private static ListMatch matchListLine(String line) {
        Matcher matcher = LIST_LINE.matcher(line);
        if (!matcher.matches()) {
            return null;
        }
        String bullet = matcher.group(2);
        String digits = matcher.group(3);
        boolean ordered = digits != null;
        int startNumber = ordered ? parseStartNumber(digits) : 1;
        int indent = matcher.group(1).length();
        int contentIndent = indent + bullet.length() + matcher.group(5).length();
        return new ListMatch(indent, ordered, startNumber, contentIndent, matcher.group(6));
    }

    private static int parseStartNumber(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    // ---------- 表格 ----------

    private static boolean isTableStart(String header, String separator) {
        if (header.indexOf('|') < 0 || !isTableSeparator(separator)) {
            return false;
        }
        List<String> headerCells = splitTableRow(header);
        List<String> sepCells = splitTableRow(separator);
        return headerCells.size() >= 1 && headerCells.size() == sepCells.size();
    }

    private static boolean isTableSeparator(String line) {
        return line.indexOf('-') >= 0 && TABLE_SEPARATOR.matcher(line).matches();
    }

    private static int parseTable(List<String> lines, int start, List<MarkdownBlock> blocks) {
        List<List<MarkdownInline>> header = new ArrayList<>();
        for (String cell : splitTableRow(lines.get(start))) {
            header.add(parseInline(trim(cell)));
        }
        int columns = header.size();
        List<List<List<MarkdownInline>>> rows = new ArrayList<>();
        int i = start + 2;
        int n = lines.size();
        while (i < n) {
            String line = lines.get(i);
            if (isBlank(line) || line.indexOf('|') < 0) {
                break;
            }
            List<String> cells = splitTableRow(line);
            List<List<MarkdownInline>> row = new ArrayList<>(columns);
            for (int col = 0; col < columns; col++) {
                row.add(parseInline(trim(col < cells.size() ? cells.get(col) : "")));
            }
            rows.add(row);
            i++;
        }
        blocks.add(new MarkdownBlock.Table(header, rows));
        return i;
    }

    /**
     * 按未转义的竖线拆分表格行，忽略首尾管道符产生的空单元格。
     */
    private static List<String> splitTableRow(String line) {
        String trimmed = trim(line);
        if (trimmed.startsWith("|")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.endsWith("|") && !isEscaped(trimmed, trimmed.length() - 1)) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c == '\\' && i + 1 < trimmed.length() && trimmed.charAt(i + 1) == '|') {
                current.append('|');
                i++;
            } else if (c == '|') {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString());
        return cells;
    }

    // ---------- 块级判断工具 ----------

    private static boolean startsNewBlock(List<String> lines, int index) {
        String line = lines.get(index);
        if (isBlank(line)) {
            return true;
        }
        if (matchFenceOpen(line) != null || ATX_HEADING.matcher(line).matches() || isThematicBreak(line)
                || QUOTE_PREFIX.matcher(line).find() || matchListLine(line) != null) {
            return true;
        }
        return index + 1 < lines.size() && isTableStart(line, lines.get(index + 1));
    }

    private static Fence matchFenceOpen(String line) {
        Matcher matcher = FENCE_OPEN.matcher(line);
        if (!matcher.matches()) {
            return null;
        }
        String marker = matcher.group(1);
        if (marker.charAt(0) == '`' && matcher.group(2).contains("`")) {
            return null;
        }
        return new Fence(marker.charAt(0), marker.length(), trim(matcher.group(2)));
    }

    private static boolean isClosingFence(String line, Fence fence) {
        int i = 0;
        int n = line.length();
        while (i < n && i < 3 && line.charAt(i) == ' ') {
            i++;
        }
        int count = 0;
        while (i < n && line.charAt(i) == fence.marker) {
            count++;
            i++;
        }
        if (count < fence.length) {
            return false;
        }
        while (i < n) {
            char c = line.charAt(i++);
            if (c != ' ' && c != '\t') {
                return false;
            }
        }
        return true;
    }

    private static boolean isThematicBreak(String line) {
        return THEMATIC_BREAK.matcher(line).matches();
    }

    private static boolean isSetextUnderline(String line) {
        return SETEXT_UNDERLINE.matcher(line).matches();
    }

    private static String stripClosingHashes(String content) {
        String result = trim(content);
        int end = result.length();
        while (end > 0 && result.charAt(end - 1) == '#') {
            end--;
        }
        if (end == 0) {
            return "";
        }
        if (end < result.length() && (result.charAt(end - 1) == ' ' || result.charAt(end - 1) == '\t')) {
            return trim(result.substring(0, end));
        }
        return result;
    }

    private static String firstWord(String value) {
        String trimmed = trim(value);
        int space = -1;
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                space = i;
                break;
            }
        }
        return (space >= 0 ? trimmed.substring(0, space) : trimmed).toLowerCase(Locale.ROOT);
    }

    private static int leadingSpaces(String line) {
        int i = 0;
        while (i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) {
            i++;
        }
        return i;
    }

    private static String stripIndent(String line, int count) {
        int i = 0;
        while (i < count && i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) {
            i++;
        }
        return line.substring(i);
    }

    private static boolean isBlank(String line) {
        for (int i = 0; i < line.length(); i++) {
            if (!Character.isWhitespace(line.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static String trim(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && Character.isWhitespace(value.charAt(start))) {
            start++;
        }
        while (end > start && Character.isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(start, end);
    }

    private static boolean isEscaped(String text, int index) {
        int backslashes = 0;
        for (int i = index - 1; i >= 0 && text.charAt(i) == '\\'; i--) {
            backslashes++;
        }
        return (backslashes & 1) == 1;
    }

    private record Fence(char marker, int length, String info) {
    }

    private record ListMatch(int indent, boolean ordered, int startNumber, int contentIndent, String content) {
    }
}
