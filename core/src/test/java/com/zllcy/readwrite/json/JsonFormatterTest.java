package com.zllcy.readwrite.json;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonFormatterTest {

    @Test
    void formatsObjectWithTwoSpaceIndent() {
        String input = "{\"a\":1,\"b\":[true,null,\"x\"]}";
        String expected = """
                {
                  "a": 1,
                  "b": [
                    true,
                    null,
                    "x"
                  ]
                }""";
        assertEquals(expected, JsonFormatter.format(input, 2));
    }

    @Test
    void formatsWithFourSpaceIndent() {
        String input = "{\"name\":\"zllcy\",\"tags\":[\"txt\",\"json\"]}";
        String expected = """
                {
                    "name": "zllcy",
                    "tags": [
                        "txt",
                        "json"
                    ]
                }""";
        assertEquals(expected, JsonFormatter.format(input, 4));
    }

    @Test
    void keepsEmptyContainersCompact() {
        assertEquals("{}", JsonFormatter.format("{   }", 2));
        assertEquals("[]", JsonFormatter.format("[\n]", 2));
        assertEquals("{\n  \"a\": {},\n  \"b\": []\n}", JsonFormatter.format("{\"a\":{},\"b\":[]}", 2));
    }

    @Test
    void formatIsIdempotent() {
        String messy = " { \"b\" : [ 1 , 2 , { \"c\" : true } ] , \"a\" : \"x y\" } ";
        String once = JsonFormatter.format(messy, 2);
        String twice = JsonFormatter.format(once, 2);
        assertEquals(once, twice);
        assertEquals(once, JsonFormatter.format(once, 2).replace("\r\n", "\n"));
    }

    @Test
    void preservesKeyOrderDuplicatesAndLiteralForms() {
        String formatted = JsonFormatter.format("{\"b\":1,\"a\":1.0e+10,\"b\":-0,\"c\":0.50,\"s\":\"\\u4e2d\\/\\n\"}", 2);
        int b1 = formatted.indexOf("\"b\": 1");
        int a = formatted.indexOf("\"a\": 1.0e+10");
        int b2 = formatted.indexOf("\"b\": -0");
        int c = formatted.indexOf("\"c\": 0.50");
        assertTrue(b1 > 0 && a > b1 && b2 > a && c > b2, formatted);
        assertTrue(formatted.contains("\"s\": \"\\u4e2d\\/\\n\""), formatted);
    }

    @Test
    void acceptsLeadingBomCharacter() {
        String formatted = JsonFormatter.format("﻿{\"a\":1}", 2);
        assertEquals("{\n  \"a\": 1\n}", formatted);
    }

    @Test
    void minifyRemovesStructuralWhitespaceButKeepsStringContent() {
        String input = " {\n  \"a\" : [ 1 , 2 ] ,\n  \"s\" : \" x y \"\n} ";
        assertEquals("{\"a\":[1,2],\"s\":\" x y \"}", JsonFormatter.minify(input));
    }

    @Test
    void validateQuietlyReturnsEmptyForValidJson() {
        assertEquals(Optional.empty(), JsonFormatter.validateQuietly("{\"a\":[1,2,3],\"b\":null}"));
        // 所有顶层 JSON 值都合法
        assertEquals(Optional.empty(), JsonFormatter.validateQuietly("  \"just a string\"  "));
        assertEquals(Optional.empty(), JsonFormatter.validateQuietly("123"));
        assertEquals(Optional.empty(), JsonFormatter.validateQuietly("true"));
    }

    @Test
    void reportsEmptyContent() {
        JsonError error = validateError("   \n  ");
        assertEquals(1, error.line());
        assertEquals(1, error.column());
        assertTrue(error.message().contains("为空"), error.message());
    }

    @Test
    void reportsMissingValue() {
        JsonError error = validateError("{\"a\": }");
        assertEquals(1, error.line());
        assertEquals(7, error.column());
        assertTrue(error.message().contains("应为 JSON 值"), error.message());
    }

    @Test
    void reportsTrailingCommaInObjectOnCorrectLine() {
        JsonError error = validateError("{\n  \"a\": 1,\n}");
        assertEquals(3, error.line());
        assertEquals(1, error.column());
        assertTrue(error.message().contains("多余的逗号"), error.message());
    }

    @Test
    void reportsTrailingCommaInArray() {
        JsonError error = validateError("[1, 2,]");
        assertEquals(1, error.line());
        assertEquals(7, error.column());
        assertTrue(error.message().contains("多余的逗号"), error.message());
    }

    @Test
    void reportsMissingColon() {
        JsonError error = validateError("{\"a\" 1}");
        assertEquals(1, error.line());
        assertEquals(6, error.column());
        assertTrue(error.message().contains("缺少冒号"), error.message());
    }

    @Test
    void reportsMissingCommaBetweenElements() {
        JsonError error = validateError("[1 2]");
        assertEquals(1, error.line());
        assertEquals(4, error.column());
        assertTrue(error.message().contains("缺少逗号"), error.message());
    }

    @Test
    void reportsNonStringObjectKey() {
        JsonError error = validateError("{a: 1}");
        assertEquals(2, error.column());
        assertTrue(error.message().contains("双引号"), error.message());
    }

    @Test
    void reportsLeadingZeroInNumber() {
        JsonError error = validateError("{\"a\": 01}");
        assertEquals(1, error.line());
        assertEquals(8, error.column());
        assertTrue(error.message().contains("前导零"), error.message());
    }

    @Test
    void reportsIncompleteNumberForms() {
        assertTrue(validateError("1.").message().contains("小数点"));
        assertEquals(3, validateError("1.").column());
        assertTrue(validateError("1e+").message().contains("指数"));
        assertEquals(4, validateError("1e+").column());
    }

    @Test
    void reportsUnterminatedStringAtOpeningQuote() {
        JsonError error = validateError("{\"a\": \"hello}");
        assertEquals(1, error.line());
        assertEquals(7, error.column());
        assertTrue(error.message().contains("未闭合"), error.message());
    }

    @Test
    void reportsRawControlCharacterInString() {
        JsonError error = validateError("\"ab\ncd\"");
        assertEquals(1, error.line());
        assertEquals(4, error.column());
        assertTrue(error.message().contains("控制字符"), error.message());
    }

    @Test
    void reportsInvalidEscapeAndUnicodeEscape() {
        JsonError escape = validateError("\"a\\qb\"");
        assertEquals(1, escape.line());
        assertEquals(4, escape.column());
        assertTrue(escape.message().contains("无效的转义"), escape.message());

        JsonError unicode = validateError("\"a\\u12G4\"");
        assertEquals(1, unicode.line());
        assertEquals(7, unicode.column());
        assertTrue(unicode.message().contains("Unicode"), unicode.message());
    }

    @Test
    void reportsInvalidLiterals() {
        JsonError error = validateError("{\"a\": tru}");
        assertEquals(1, error.line());
        assertEquals(7, error.column());
        assertTrue(error.message().contains("true"), error.message());
    }

    @Test
    void reportsTrailingContent() {
        JsonError error = validateError("{} x");
        assertEquals(1, error.line());
        assertEquals(4, error.column());
        assertTrue(error.message().contains("多余内容"), error.message());
    }

    @Test
    void reportsMismatchedBrackets() {
        assertTrue(validateError("{\"a\": [1, 2}").message().contains("]"));
        assertTrue(validateError("[1, 2}").message().contains("}"));
        assertTrue(validateError("{\"a\": 1").message().contains("未闭合"));
        assertTrue(validateError("[1, 2").message().contains("未闭合"));
    }

    @Test
    void rejectsTooDeepNestingButAllowsReasonablyDeepInput() {
        String ok = "[".repeat(300) + "0" + "]".repeat(300);
        assertEquals(Optional.empty(), JsonFormatter.validateQuietly(ok));

        String tooDeep = "[".repeat(JsonFormatter.MAX_DEPTH + 1) + "0" + "]".repeat(JsonFormatter.MAX_DEPTH + 1);
        JsonError error = validateError(tooDeep);
        assertTrue(error.message().contains("嵌套"), error.message());
    }

    @Test
    void formatAndMinifyThrowParseExceptionWithError() {
        JsonParseException formatError = assertThrows(JsonParseException.class,
                () -> JsonFormatter.format("{\"a\": }", 2));
        assertEquals(1, formatError.error().line());
        assertEquals(7, formatError.error().column());

        JsonParseException minifyError = assertThrows(JsonParseException.class,
                () -> JsonFormatter.minify("[1,]"));
        assertTrue(minifyError.error().message().contains("逗号"));
    }

    @Test
    void formatRejectsInvalidIndentSize() {
        assertThrows(IllegalArgumentException.class, () -> JsonFormatter.format("{}", 0));
        assertThrows(IllegalArgumentException.class, () -> JsonFormatter.format("{}", 17));
    }

    @Test
    void describeUsesChineseLineAndColumn() {
        JsonError error = new JsonError(3, 5, 10, "示例错误");
        assertEquals("第 3 行，第 5 列：示例错误", error.describe());
    }

    private static JsonError validateError(String text) {
        Optional<JsonError> result = JsonFormatter.validateQuietly(text);
        assertTrue(result.isPresent(), "应检测到 JSON 错误：" + text);
        return result.get();
    }
}
