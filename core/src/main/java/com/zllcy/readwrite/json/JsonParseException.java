package com.zllcy.readwrite.json;

import java.util.Objects;

/**
 * JSON 解析/校验失败时抛出，携带精确到行、列的错误信息。
 */
public final class JsonParseException extends RuntimeException {
    private final JsonError error;

    public JsonParseException(JsonError error) {
        super(Objects.requireNonNull(error).describe());
        this.error = error;
    }

    public JsonError error() {
        return error;
    }
}
