package com.zllcy.readwrite.search;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 与界面无关的查找/替换核心逻辑，供查找替换栏与单元测试复用。
 * 约定：空匹配（零长度匹配）不参与计数与导航，避免在正则如 {@code a*} 上死循环。
 */
public final class SearchEngine {
    private SearchEngine() {
    }

    public record Match(int start, int end) {
        public int length() {
            return end - start;
        }
    }

    /**
     * 编译查询。非正则模式下查询文本按字面量匹配（Pattern.quote）。
     *
     * @throws PatternSyntaxException 正则表达式非法时抛出
     */
    public static Pattern compile(String query, boolean caseSensitive, boolean regex) {
        Objects.requireNonNull(query, "query");
        int flags = caseSensitive ? 0 : (Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        return regex ? Pattern.compile(query, flags) : Pattern.compile(Pattern.quote(query), flags);
    }

    /**
     * 统计非空匹配数量。
     */
    public static int count(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        int total = 0;
        while (matcher.find()) {
            if (matcher.end() > matcher.start()) {
                total++;
            }
        }
        return total;
    }

    /**
     * 从 from（含）开始向后查找第一个非空匹配；找不到返回 null（不自动回绕）。
     */
    public static Match next(Pattern pattern, String text, int from) {
        int n = text.length();
        int cursor = Math.max(0, Math.min(from, n));
        Matcher matcher = pattern.matcher(text);
        while (cursor <= n) {
            if (!matcher.find(cursor)) {
                return null;
            }
            if (matcher.end() > matcher.start()) {
                return new Match(matcher.start(), matcher.end());
            }
            if (matcher.start() >= n) {
                return null;
            }
            cursor = matcher.start() + 1;
        }
        return null;
    }

    /**
     * 查找结束位置不超过 from 的最后一个非空匹配；找不到返回 null（不自动回绕）。
     */
    public static Match previous(Pattern pattern, String text, int from) {
        Matcher matcher = pattern.matcher(text);
        Match best = null;
        while (matcher.find()) {
            if (matcher.end() <= matcher.start()) {
                continue;
            }
            if (matcher.end() <= from) {
                best = new Match(matcher.start(), matcher.end());
            } else {
                break;
            }
        }
        return best;
    }

    /**
     * 统计结束位置不晚于 offset 的非空匹配数量，用于计算“第 k / n 个”。
     */
    public static int countBefore(Pattern pattern, String text, int offset) {
        Matcher matcher = pattern.matcher(text);
        int total = 0;
        while (matcher.find()) {
            if (matcher.end() <= matcher.start()) {
                continue;
            }
            if (matcher.end() <= offset) {
                total++;
            } else {
                break;
            }
        }
        return total;
    }

    /**
     * 计算单个匹配的替换结果。正则模式下支持 $1、$2 与 \$ 等分组引用；字面量模式下按原样替换。
     *
     * @throws IllegalArgumentException 替换文本中的分组引用非法时抛出
     */
    public static String expandReplacement(Pattern pattern, String text, Match match, String replacement,
                                           boolean regexMode) {
        if (!regexMode) {
            return replacement;
        }
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            if (matcher.end() == matcher.start()) {
                continue;
            }
            if (matcher.start() == match.start() && matcher.end() == match.end()) {
                StringBuilder sb = new StringBuilder();
                try {
                    matcher.appendReplacement(sb, replacement);
                } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
                    throw invalidReplacement(e);
                }
                return sb.substring(match.start());
            }
            if (matcher.start() > match.start()) {
                break;
            }
        }
        throw new IllegalArgumentException("未找到要替换的匹配项");
    }

    /**
     * 替换全部非空匹配，返回替换后的完整文本。
     *
     * @throws IllegalArgumentException 正则模式下替换文本中的分组引用非法时抛出
     */
    public static String replaceAll(Pattern pattern, String text, String replacement, boolean regexMode) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder sb = new StringBuilder(text.length());
        int lastEnd = 0;
        try {
            while (matcher.find()) {
                if (matcher.end() == matcher.start()) {
                    continue;
                }
                if (regexMode) {
                    matcher.appendReplacement(sb, replacement);
                } else {
                    sb.append(text, lastEnd, matcher.start()).append(replacement);
                    lastEnd = matcher.end();
                }
            }
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
            throw invalidReplacement(e);
        }
        if (regexMode) {
            matcher.appendTail(sb);
        } else {
            sb.append(text, lastEnd, text.length());
        }
        return sb.toString();
    }

    private static IllegalArgumentException invalidReplacement(Exception cause) {
        return new IllegalArgumentException(
                "替换文本中的分组引用无效：正则模式下可使用 $1、$2 引用捕获组，字面量 $ 请写作 \\$。", cause);
    }
}
