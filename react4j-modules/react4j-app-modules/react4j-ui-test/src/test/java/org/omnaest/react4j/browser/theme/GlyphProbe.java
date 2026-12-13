package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import com.microsoft.playwright.Locator;

/**
 * Measures, in the browser, that an {@code <i class="fas fa-...">} draws a real glyph of the Font Awesome face: a private-use code point in
 * {@code ::before}, family "Font Awesome 5 Free", a non-zero rendered width and a loaded face. The same measurement as
 * {@code ShowcaseCoverageChecks#testEveryStandardIconRendersARealGlyphFromTheFontAwesomeFace}.
 */
final class GlyphProbe
{
    private GlyphProbe()
    {
    }

    /**
     * @return the {@code ::before} content of the glyph, so a caller can show that two icons are two glyphs
     */
    static String assertRealGlyph(Locator icon, String what)
    {
        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) icon.evaluate("e => { const before = getComputedStyle(e, '::before'); const content = before.content; const family = before.fontFamily;"
                                                                           + " const context = document.createElement('canvas').getContext('2d'); context.font = before.fontWeight + ' ' + before.fontSize + ' ' + family;"
                                                                           + " const code = content.length === 3 ? content.charCodeAt(1) : 0;"
                                                                           + " return { content: content, code: code, family: family, glyphWidth: context.measureText(content.length === 3 ? content.charAt(1) : '').width,"
                                                                           + " fontLoaded: document.fonts.check(before.fontWeight + ' ' + before.fontSize + ' ' + family, content.length === 3 ? content.charAt(1) : '') }; }");
        System.out.println(what + " measured glyph: " + measured);
        int code = ((Number) measured.get("code")).intValue();
        assertTrue(code >= 0xE000 && code <= 0xF8FF, what + ": ::before content must be one private-use Font Awesome glyph but is " + measured.get("content"));
        assertTrue(String.valueOf(measured.get("family"))
                         .replace("\"", "")
                         .contains("Font Awesome 5 Free"),
                   what + ": ::before font-family must be Font Awesome 5 Free but is " + measured.get("family"));
        assertTrue(((Number) measured.get("glyphWidth")).doubleValue() > 0, what + ": the glyph must have a non-zero rendered width: " + measured);
        assertEquals(Boolean.TRUE, measured.get("fontLoaded"), what + ": the face of its glyph must be loaded: " + measured);
        return String.valueOf(measured.get("content"));
    }
}
