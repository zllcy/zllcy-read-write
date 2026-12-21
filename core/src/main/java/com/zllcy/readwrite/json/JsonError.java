package com.zllcy.readwrite.json;

/**
 * JSON 语法错误位置（行、列从 1 开始）与说明。
 */
public record JsonError(int line, int column, int offset, String message) {
    public String describe() {
        return "第 " + line + " 行，第 " + column + " 列：" + message;
    }

    @Override
    public String toString() {
        return describe();
    }
}
