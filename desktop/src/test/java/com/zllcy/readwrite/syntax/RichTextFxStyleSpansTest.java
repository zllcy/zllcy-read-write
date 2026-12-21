package com.zllcy.readwrite.syntax;

import com.zllcy.readwrite.model.Language;
import org.fxmisc.richtext.model.StyleSpan;
import org.fxmisc.richtext.model.StyleSpans;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RichTextFxStyleSpansTest {

    @Test
    void convertsCoreSpansWithExactLengthAndStyleClasses() {
        String text = "{\"key\": \"value\", \"n\": 1}";
        List<HighlightSpan> coreSpans = SyntaxHighlighter.compute(text, Language.JSON);
        StyleSpans<Collection<String>> spans = RichTextFxStyleSpans.from(coreSpans);

        assertEquals(text.length(), spans.length());
        int position = 0;
        boolean sawKey = false;
        boolean sawPunct = false;
        for (StyleSpan<Collection<String>> span : spans) {
            if (span.getStyle().contains("json-key") && text.startsWith("\"key\"", position)) {
                sawKey = true;
            }
            if (span.getStyle().contains("json-punct")) {
                sawPunct = true;
            }
            position += span.getLength();
        }
        assertEquals(text.length(), position);
        assertTrue(sawKey);
        assertTrue(sawPunct);
    }

    @Test
    void handlesEmptyText() {
        StyleSpans<Collection<String>> spans = RichTextFxStyleSpans.from(
                SyntaxHighlighter.compute("", Language.JSON));
        assertEquals(0, spans.length());
        assertEquals(0, RichTextFxStyleSpans.from(List.of()).length());
    }
}
