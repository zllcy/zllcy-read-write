package com.zllcy.readwrite.markdown;

import com.zllcy.readwrite.util.TextUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 与界面无关的 Markdown 格式化编辑：插入常用文本格式、包裹 / 取消标记、行级前缀切换等。
 * 所有操作都以“替换原文某个区间 + 新选区”的形式返回，便于桌面端保留撤销历史与光标位置。
 */
public final class MarkdownEdits {
    private static final Pattern HEADING = Pattern.compile("^(#{1,6})(?:[ \\t]+|$)");
    private static final Pattern TASK = Pattern.compile("^[-*+][ \\t]+\\[[ xX]\\](?:[ \\t]+|$)");
    private static final Pattern BULLET = Pattern.compile("^[-*+][ \\t]+");
    private static final Pattern ORDERED = Pattern.compile("^\\d+\\.[ \\t]+");
    private static final Pattern QUOTE = Pattern.compile("^>[ \\t]?");

    private static final String BOLD_PLACEHOLDER = "粗体文本";
    private static final String ITALIC_PLACEHOLDER = "斜体文本";
    private static final String STRIKE_PLACEHOLDER = "删除线文本";
    private static final String CODE_PLACEHOLDER = "代码";
    private static final String LINK_LABEL_PLACEHOLDER = "链接文字";
    private static final String LINK_URL_PLACEHOLDER = "https://";
    private static final String IMAGE_ALT_PLACEHOLDER = "图片描述";
    private static final String IMAGE_PATH_PLACEHOLDER = "图片路径";

    private static final String CODE_BLOCK_PLACEHOLDER = "代码";
    private static final String CODE_BLOCK = "```\n" + CODE_BLOCK_PLACEHOLDER + "\n```";
    private static final String TABLE = "| 列 1 | 列 2 | 列 3 |\n| --- | --- | --- |\n| 内容 | 内容 | 内容 |";

    private MarkdownEdits() {
    }

    /**
     * 一次格式化操作的结果：把原文 [replaceStart, replaceEnd) 替换为 replacement，
     * 完成后新选区为 [selectionStart, selectionEnd)（相对于替换后的完整文本）。
     */
    public record Result(int replaceStart, int replaceEnd, String replacement,
                         int selectionStart, int selectionEnd) {
        /** 便于测试或非增量场景直接得到更新后的完整文本。 */
        public String applyTo(String text) {
            return text.substring(0, replaceStart) + replacement + text.substring(replaceEnd);
        }
    }

    // =====================================================================
    // 行内格式
    // =====================================================================

    public static Result bold(String text, int selStart, int selEnd) {
        return wrapInline(text, selStart, selEnd, "**", "**", BOLD_PLACEHOLDER);
    }

    public static Result italic(String text, int selStart, int selEnd) {
        return wrapInline(text, selStart, selEnd, "*", "*", ITALIC_PLACEHOLDER);
    }

    public static Result strikethrough(String text, int selStart, int selEnd) {
        return wrapInline(text, selStart, selEnd, "~~", "~~", STRIKE_PLACEHOLDER);
    }

    public static Result inlineCode(String text, int selStart, int selEnd) {
        return wrapInline(text, selStart, selEnd, "`", "`", CODE_PLACEHOLDER);
    }

    public static Result link(String text, int selStart, int selEnd) {
        return insertLinkLike(text, selStart, selEnd, "", LINK_LABEL_PLACEHOLDER, LINK_URL_PLACEHOLDER);
    }

    public static Result image(String text, int selStart, int selEnd) {
        return insertLinkLike(text, selStart, selEnd, "!", IMAGE_ALT_PLACEHOLDER, IMAGE_PATH_PLACEHOLDER);
    }

    // =====================================================================
    // 行级格式（标题 / 引用 / 列表）
    // =====================================================================

    /** 设置或取消 1-6 级标题；选区覆盖的多行会统一应用，空行自动跳过。 */
    public static Result heading(String text, int selStart, int selEnd, int level) {
        validate(text, selStart, selEnd);
        if (level < 1 || level > 6) {
            throw new IllegalArgumentException("标题级别必须在 1-6 之间：" + level);
        }
        LineRange range = lineRange(text, selStart, selEnd);
        Set<Integer> candidates = candidateStarts(text, range);
        boolean allSame = true;
        for (LineInfo info : range.lines()) {
            if (!candidates.contains(info.start())) {
                continue;
            }
            ParsedLine parsed = parseLine(text, info);
            HeadingPrefix existing = matchHeading(parsed.rest());
            if (existing == null || existing.level() != level) {
                allSame = false;
                break;
            }
        }
        boolean remove = allSame;
        String prefix = "######".substring(0, level) + " ";
        List<LinePlan> plans = new ArrayList<>();
        for (LineInfo info : range.lines()) {
            ParsedLine parsed = parseLine(text, info);
            if (!candidates.contains(info.start())) {
                plans.add(identity(parsed));
                continue;
            }
            HeadingPrefix existing = matchHeading(parsed.rest());
            int oldLen = existing == null ? 0 : existing.prefixLength();
            String newPrefix = remove ? "" : prefix;
            plans.add(new LinePlan(parsed.indent(), oldLen, newPrefix, parsed.rest().substring(oldLen)));
        }
        return applyPlans(text, selStart, selEnd, range, plans);
    }

    /** 添加或取消引用前缀 {@code > }。 */
    public static Result blockquote(String text, int selStart, int selEnd) {
        validate(text, selStart, selEnd);
        LineRange range = lineRange(text, selStart, selEnd);
        Set<Integer> candidates = candidateStarts(text, range);
        boolean allQuoted = true;
        for (LineInfo info : range.lines()) {
            if (!candidates.contains(info.start())) {
                continue;
            }
            ParsedLine parsed = parseLine(text, info);
            if (matchPrefix(parsed.rest(), QUOTE) == 0) {
                allQuoted = false;
                break;
            }
        }
        boolean remove = allQuoted;
        List<LinePlan> plans = new ArrayList<>();
        for (LineInfo info : range.lines()) {
            ParsedLine parsed = parseLine(text, info);
            if (!candidates.contains(info.start())) {
                plans.add(identity(parsed));
                continue;
            }
            int oldLen = matchPrefix(parsed.rest(), QUOTE);
            String newPrefix = remove ? "" : "> ";
            plans.add(new LinePlan(parsed.indent(), oldLen, newPrefix, parsed.rest().substring(oldLen)));
        }
        return applyPlans(text, selStart, selEnd, range, plans);
    }

    /** 添加或取消无序列表前缀 {@code - }；任务项同样视为列表项。 */
    public static Result unorderedList(String text, int selStart, int selEnd) {
        validate(text, selStart, selEnd);
        LineRange range = lineRange(text, selStart, selEnd);
        Set<Integer> candidates = candidateStarts(text, range);
        boolean allListed = true;
        for (LineInfo info : range.lines()) {
            if (!candidates.contains(info.start())) {
                continue;
            }
            String rest = parseLine(text, info).rest();
            if (!isUnordered(rest)) {
                allListed = false;
                break;
            }
        }
        boolean remove = allListed;
        List<LinePlan> plans = new ArrayList<>();
        for (LineInfo info : range.lines()) {
            ParsedLine parsed = parseLine(text, info);
            if (!candidates.contains(info.start())) {
                plans.add(identity(parsed));
                continue;
            }
            String rest = parsed.rest();
            int taskLen = matchPrefix(rest, TASK);
            int bulletLen = taskLen > 0 ? 0 : matchPrefix(rest, BULLET);
            int oldLen;
            String newPrefix;
            if (remove) {
                oldLen = taskLen > 0 ? taskLen : bulletLen;
                newPrefix = "";
            } else if (taskLen > 0) {
                // 已经是任务项，保留原来的勾选状态与间距
                oldLen = taskLen;
                newPrefix = rest.substring(0, taskLen);
            } else if (bulletLen > 0) {
                oldLen = bulletLen;
                newPrefix = "- ";
            } else {
                oldLen = 0;
                newPrefix = "- ";
            }
            plans.add(new LinePlan(parsed.indent(), oldLen, newPrefix, rest.substring(oldLen)));
        }
        return applyPlans(text, selStart, selEnd, range, plans);
    }

    /** 添加或取消有序列表前缀；多行选区按 1、2、3… 顺序编号，已有无序 / 任务前缀会自动替换。 */
    public static Result orderedList(String text, int selStart, int selEnd) {
        validate(text, selStart, selEnd);
        LineRange range = lineRange(text, selStart, selEnd);
        Set<Integer> candidates = candidateStarts(text, range);
        boolean allOrdered = true;
        for (LineInfo info : range.lines()) {
            if (!candidates.contains(info.start())) {
                continue;
            }
            String rest = parseLine(text, info).rest();
            if (matchPrefix(rest, ORDERED) == 0) {
                allOrdered = false;
                break;
            }
        }
        boolean remove = allOrdered;
        int number = 0;
        List<LinePlan> plans = new ArrayList<>();
        for (LineInfo info : range.lines()) {
            ParsedLine parsed = parseLine(text, info);
            if (!candidates.contains(info.start())) {
                plans.add(identity(parsed));
                continue;
            }
            String rest = parsed.rest();
            int orderedLen = matchPrefix(rest, ORDERED);
            int oldLen;
            String newPrefix;
            if (remove) {
                oldLen = orderedLen;
                newPrefix = "";
            } else {
                number++;
                newPrefix = number + ". ";
                if (orderedLen > 0) {
                    oldLen = orderedLen;
                } else {
                    oldLen = firstListMarkerLength(rest);
                }
            }
            plans.add(new LinePlan(parsed.indent(), oldLen, newPrefix, rest.substring(oldLen)));
        }
        return applyPlans(text, selStart, selEnd, range, plans);
    }

    /** 添加或取消任务列表前缀 {@code - [ ] }；普通无序 / 有序列表项会转换为任务项。 */
    public static Result taskList(String text, int selStart, int selEnd) {
        validate(text, selStart, selEnd);
        LineRange range = lineRange(text, selStart, selEnd);
        Set<Integer> candidates = candidateStarts(text, range);
        boolean allTasks = true;
        for (LineInfo info : range.lines()) {
            if (!candidates.contains(info.start())) {
                continue;
            }
            String rest = parseLine(text, info).rest();
            if (matchPrefix(rest, TASK) == 0) {
                allTasks = false;
                break;
            }
        }
        boolean remove = allTasks;
        List<LinePlan> plans = new ArrayList<>();
        for (LineInfo info : range.lines()) {
            ParsedLine parsed = parseLine(text, info);
            if (!candidates.contains(info.start())) {
                plans.add(identity(parsed));
                continue;
            }
            String rest = parsed.rest();
            int taskLen = matchPrefix(rest, TASK);
            int oldLen;
            String newPrefix;
            if (remove) {
                oldLen = taskLen;
                newPrefix = "";
            } else if (taskLen > 0) {
                oldLen = taskLen;
                newPrefix = rest.substring(0, taskLen);
            } else {
                oldLen = firstListMarkerLength(rest);
                newPrefix = "- [ ] ";
            }
            plans.add(new LinePlan(parsed.indent(), oldLen, newPrefix, rest.substring(oldLen)));
        }
        return applyPlans(text, selStart, selEnd, range, plans);
    }

    // =====================================================================
    // 块级插入
    // =====================================================================

    /** 插入围栏代码块：有选区时包裹选区，无选区时在当前空行插入或于当前行下方新建并选中占位文本。 */
    public static Result codeBlock(String text, int selStart, int selEnd) {
        validate(text, selStart, selEnd);
        if (selStart == selEnd) {
            int placeholderStart = CODE_BLOCK.indexOf(CODE_BLOCK_PLACEHOLDER);
            return insertBlockAtCaret(text, selStart, CODE_BLOCK,
                    placeholderStart, placeholderStart + CODE_BLOCK_PLACEHOLDER.length());
        }
        String selected = text.substring(selStart, selEnd);
        boolean startsMidLine = selStart > 0 && text.charAt(selStart - 1) != '\n';
        boolean selectedEndsWithNewline = selected.endsWith("\n");
        String content = selectedEndsWithNewline
                ? selected.substring(0, selected.length() - 1)
                : selected;
        boolean endsMidLine = !selectedEndsWithNewline
                && selEnd < text.length() && text.charAt(selEnd) != '\n';
        String prefix = (startsMidLine ? "\n" : "") + "```\n";
        String suffix = "\n```" + ((selectedEndsWithNewline || endsMidLine) ? "\n" : "");
        String replacement = prefix + content + suffix;
        int innerStart = selStart + prefix.length();
        return new Result(selStart, selEnd, replacement, innerStart, innerStart + content.length());
    }

    /** 插入 Markdown 表格模板，并选中第一个表头单元格。 */
    public static Result table(String text, int selStart, int selEnd) {
        validate(text, selStart, selEnd);
        int cellStart = TABLE.indexOf("列 1");
        return insertBlockAtCaret(text, selStart, TABLE, cellStart, cellStart + "列 1".length());
    }

    /** 在当前空行插入或在当前行下方插入分隔线 {@code ---}。 */
    public static Result horizontalRule(String text, int selStart, int selEnd) {
        validate(text, selStart, selEnd);
        return insertBlockAtCaret(text, selStart, "---", 3, 3);
    }

    // =====================================================================
    // 内部实现：行内
    // =====================================================================

    private static Result wrapInline(String text, int selStart, int selEnd,
                                     String prefix, String suffix, String placeholder) {
        validate(text, selStart, selEnd);
        int plen = prefix.length();
        int slen = suffix.length();
        boolean singleStar = "*".equals(prefix) && "*".equals(suffix);

        if (selStart < selEnd) {
            // 标记紧邻选区外侧：再次执行同一格式时取消包裹
            boolean markersOutside = selStart >= plen && selEnd + slen <= text.length()
                    && text.regionMatches(selStart - plen, prefix, 0, plen)
                    && text.regionMatches(selEnd, suffix, 0, slen);
            if (markersOutside) {
                boolean partOfBold = singleStar && ((selStart >= 2 && text.charAt(selStart - 2) == '*')
                        || (selEnd + 1 < text.length() && text.charAt(selEnd + 1) == '*'));
                if (!partOfBold) {
                    String selected = text.substring(selStart, selEnd);
                    return new Result(selStart - plen, selEnd + slen, selected,
                            selStart - plen, selEnd - plen);
                }
            }
            // 选区本身包含标记
            String selected = text.substring(selStart, selEnd);
            if (selected.length() >= plen + slen
                    && selected.startsWith(prefix) && selected.endsWith(suffix)) {
                boolean partOfBold = singleStar && selected.length() >= 4
                        && selected.startsWith("**") && selected.endsWith("**");
                if (!partOfBold) {
                    String inner = selected.substring(plen, selected.length() - slen);
                    return new Result(selStart, selEnd, inner, selStart, selStart + inner.length());
                }
            }
            return new Result(selStart, selEnd, prefix + selected + suffix,
                    selStart + plen, selEnd + plen);
        }

        // 空选区：位于空的标记对中间时移除标记
        boolean emptyPair = selStart >= plen && selStart + slen <= text.length()
                && text.regionMatches(selStart - plen, prefix, 0, plen)
                && text.regionMatches(selStart, suffix, 0, slen);
        if (emptyPair) {
            boolean partOfBold = singleStar && ((selStart >= 2 && text.charAt(selStart - 2) == '*')
                    || (selStart + 1 < text.length() && text.charAt(selStart + 1) == '*'));
            if (!partOfBold) {
                return new Result(selStart - plen, selStart + slen, "", selStart - plen, selStart - plen);
            }
        }
        String replacement = prefix + placeholder + suffix;
        int selectionStart = selStart + plen;
        return new Result(selStart, selStart, replacement,
                selectionStart, selectionStart + placeholder.length());
    }

    private static Result insertLinkLike(String text, int selStart, int selEnd, String prefix,
                                         String emptyLabel, String url) {
        validate(text, selStart, selEnd);
        boolean hasSelection = selStart < selEnd;
        String label = hasSelection ? text.substring(selStart, selEnd) : emptyLabel;
        String replacement = prefix + "[" + label + "](" + url + ")";
        int labelStart = selStart + prefix.length() + 1;
        int urlStart = labelStart + label.length() + 2;
        if (hasSelection) {
            // 有选区时选区作为链接文字，随后选中地址占位符方便直接粘贴 / 输入链接
            return new Result(selStart, selEnd, replacement, urlStart, urlStart + url.length());
        }
        // 无选区时选中链接文字占位符，直接输入即可替换
        return new Result(selStart, selStart, replacement, labelStart, labelStart + label.length());
    }

    // =====================================================================
    // 内部实现：行级
    // =====================================================================

    private record LineInfo(int start, int end) {
    }

    private record LineRange(int start, int end, List<LineInfo> lines) {
    }

    private record ParsedLine(String indent, String rest) {
    }

    private record HeadingPrefix(int level, int prefixLength) {
    }

    private record LinePlan(String indent, int oldPrefixLength, String newPrefix, String newContent) {
    }

    private static LinePlan identity(ParsedLine parsed) {
        return new LinePlan(parsed.indent(), 0, "", parsed.rest());
    }

    private static LineRange lineRange(String text, int selStart, int selEnd) {
        int firstStart = lineStartOf(text, selStart);
        int blockEnd = selEnd;
        if (selEnd > selStart && text.charAt(selEnd - 1) == '\n') {
            blockEnd = selEnd - 1;
        }
        int lastEnd = lineEndOf(text, blockEnd);
        List<LineInfo> lines = new ArrayList<>();
        if (firstStart == lastEnd) {
            lines.add(new LineInfo(firstStart, lastEnd));
        } else {
            int cursor = firstStart;
            while (cursor <= lastEnd) {
                int lineEnd = Math.min(lineEndOf(text, cursor), lastEnd);
                lines.add(new LineInfo(cursor, lineEnd));
                if (lineEnd >= lastEnd) {
                    break;
                }
                cursor = lineEnd + 1;
            }
        }
        return new LineRange(firstStart, lastEnd, lines);
    }

    /**
     * 选区覆盖的非空行；若全是空行，则只处理第一行（通常是光标所在行），避免给空白间隔批量加列表符号。
     */
    private static Set<Integer> candidateStarts(String text, LineRange range) {
        Set<Integer> nonBlank = new HashSet<>();
        for (LineInfo info : range.lines()) {
            if (!TextUtils.isBlank(text.substring(info.start(), info.end()))) {
                nonBlank.add(info.start());
            }
        }
        if (nonBlank.isEmpty()) {
            nonBlank.add(range.lines().get(0).start());
        }
        return nonBlank;
    }

    private static ParsedLine parseLine(String text, LineInfo info) {
        String line = text.substring(info.start(), info.end());
        int indentEnd = 0;
        while (indentEnd < line.length()) {
            char c = line.charAt(indentEnd);
            if (c != ' ' && c != '\t') {
                break;
            }
            indentEnd++;
        }
        return new ParsedLine(line.substring(0, indentEnd), line.substring(indentEnd));
    }

    private static HeadingPrefix matchHeading(String rest) {
        Matcher matcher = HEADING.matcher(rest);
        if (!matcher.find()) {
            return null;
        }
        return new HeadingPrefix(matcher.group(1).length(), matcher.end());
    }

    private static int matchPrefix(String rest, Pattern pattern) {
        Matcher matcher = pattern.matcher(rest);
        return matcher.find() ? matcher.end() : 0;
    }

    private static boolean isUnordered(String rest) {
        return matchPrefix(rest, TASK) > 0 || matchPrefix(rest, BULLET) > 0;
    }

    /** 返回无序、任务或有序列表前缀的长度，用于把一种列表直接转换为另一种。 */
    private static int firstListMarkerLength(String rest) {
        int taskLen = matchPrefix(rest, TASK);
        if (taskLen > 0) {
            return taskLen;
        }
        int orderedLen = matchPrefix(rest, ORDERED);
        if (orderedLen > 0) {
            return orderedLen;
        }
        return matchPrefix(rest, BULLET);
    }

    private static Result applyPlans(String text, int selStart, int selEnd,
                                     LineRange range, List<LinePlan> plans) {
        StringBuilder block = new StringBuilder();
        int[] newLineStarts = new int[plans.size()];
        for (int i = 0; i < plans.size(); i++) {
            if (i > 0) {
                block.append('\n');
            }
            newLineStarts[i] = block.length();
            LinePlan plan = plans.get(i);
            block.append(plan.indent()).append(plan.newPrefix()).append(plan.newContent());
        }
        String replacement = block.toString();
        int replaceStart = range.start();
        int replaceEnd = range.end();
        int delta = replacement.length() - (replaceEnd - replaceStart);
        int newSelStart = mapLineOffset(selStart, range, delta, plans, newLineStarts);
        int newSelEnd = mapLineOffset(selEnd, range, delta, plans, newLineStarts);
        return new Result(replaceStart, replaceEnd, replacement, newSelStart, newSelEnd);
    }

    private static int mapLineOffset(int offset, LineRange range, int delta,
                                     List<LinePlan> plans, int[] newLineStarts) {
        if (offset < range.start()) {
            return offset;
        }
        if (offset > range.end()) {
            return offset + delta;
        }
        for (int i = range.lines().size() - 1; i >= 0; i--) {
            LineInfo info = range.lines().get(i);
            if (offset >= info.start()) {
                LinePlan plan = plans.get(i);
                int rel = Math.min(offset - info.start(), info.end() - info.start());
                int indentLength = plan.indent().length();
                int newRel;
                if (rel < indentLength) {
                    newRel = rel;
                } else {
                    int contentRel = rel - indentLength - plan.oldPrefixLength();
                    if (contentRel < 0) {
                        contentRel = 0;
                    }
                    newRel = indentLength + plan.newPrefix().length() + contentRel;
                }
                return range.start() + newLineStarts[i] + newRel;
            }
        }
        return range.start();
    }

    /** 当前行只有空白时替换该行内容，否则在当前行下方插入新块。 */
    private static Result insertBlockAtCaret(String text, int caret, String block,
                                             int blockSelStart, int blockSelEnd) {
        int lineStart = lineStartOf(text, caret);
        int lineEnd = lineEndOf(text, caret);
        String line = text.substring(lineStart, lineEnd);
        int replaceStart;
        int replaceEnd;
        String replacement;
        int blockOffset;
        if (TextUtils.isBlank(line)) {
            replaceStart = lineStart;
            replaceEnd = lineEnd;
            replacement = line + block;
            blockOffset = line.length();
        } else {
            replaceStart = lineEnd;
            replaceEnd = lineEnd;
            replacement = "\n" + block;
            blockOffset = 1;
        }
        int selectionStart = replaceStart + blockOffset + blockSelStart;
        int selectionEnd = replaceStart + blockOffset + blockSelEnd;
        return new Result(replaceStart, replaceEnd, replacement, selectionStart, selectionEnd);
    }

    // =====================================================================
    // 内部实现：通用
    // =====================================================================

    private static int lineStartOf(String text, int offset) {
        if (offset <= 0) {
            return 0;
        }
        int idx = text.lastIndexOf('\n', offset - 1);
        return idx + 1;
    }

    private static int lineEndOf(String text, int offset) {
        int idx = text.indexOf('\n', offset);
        return idx < 0 ? text.length() : idx;
    }

    private static void validate(String text, int selStart, int selEnd) {
        if (text == null) {
            throw new IllegalArgumentException("text 不能为空");
        }
        if (selStart < 0 || selEnd < selStart || selEnd > text.length()) {
            throw new IllegalArgumentException("非法选区：" + selStart + ".." + selEnd);
        }
    }
}
