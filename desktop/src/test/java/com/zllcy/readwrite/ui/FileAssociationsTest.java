package com.zllcy.readwrite.ui;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileAssociationsTest {
    @Test
    void exposesSupportedExtensions() {
        assertEquals(List.of("txt", "json", "log", "md", "markdown"), FileAssociations.extensions());
        assertEquals(".txt、.json、.log、.md、.markdown", FileAssociations.extensionsLabel());
    }

    @Test
    void normalizesAndFiltersExtensions() {
        List<String> normalized = FileAssociations.normalizeExtensions(
                Arrays.asList(".TXT", "md", "unknown", " .Json ", "MD", "markdown", null));
        assertEquals(List.of("txt", "json", "md", "markdown"), normalized);
    }

    @Test
    void rejectsEmptySelection() {
        assertTrue(FileAssociations.normalizeExtensions(List.of("unknown")).isEmpty());
        assertTrue(FileAssociations.normalizeExtensions(null).isEmpty());
    }
}
