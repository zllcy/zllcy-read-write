package com.zllcy.readwrite.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MarkdownViewModeTest {

    @Test
    void nextCyclesThroughAllModes() {
        MarkdownViewMode mode = MarkdownViewMode.EDIT_ONLY;
        mode = mode.next();
        assertEquals(MarkdownViewMode.SPLIT, mode);
        mode = mode.next();
        assertEquals(MarkdownViewMode.PREVIEW_ONLY, mode);
        mode = mode.next();
        assertEquals(MarkdownViewMode.EDIT_ONLY, mode);
    }

    @Test
    void displayNamesAreChinese() {
        assertEquals("仅编辑", MarkdownViewMode.EDIT_ONLY.displayName());
        assertEquals("编辑与预览", MarkdownViewMode.SPLIT.displayName());
        assertEquals("仅预览", MarkdownViewMode.PREVIEW_ONLY.displayName());
    }
}
