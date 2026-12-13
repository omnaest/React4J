package org.omnaest.react4j.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.Icon.StandardIcon;

/**
 * The icon vocabulary is total (every constant has a usable Font Awesome key) and injective (no two constants share a key, so no two purposes
 * collapse into one glyph). That each key is a real glyph of the shipped Font Awesome sheet is shown in a browser by
 * {@code ShowcaseCoverageChecks#testEveryStandardIconRendersARealGlyphFromTheFontAwesomeFace} in react4j-ui-test.
 */
public class StandardIconTest
{
    private static final Pattern FONT_AWESOME_KEY = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    @Test
    public void testEveryConstantMapsToAWellFormedKey()
    {
        for (StandardIcon icon : StandardIcon.values())
        {
            assertTrue(icon.get() != null && FONT_AWESOME_KEY.matcher(icon.get())
                                                             .matches(),
                       () -> icon + " must map to a lower-case Font Awesome key, was: " + icon.get());
        }
    }

    @Test
    public void testNoTwoConstantsShareAKey()
    {
        Map<String, StandardIcon> owners = new HashMap<>();
        for (StandardIcon icon : StandardIcon.values())
        {
            StandardIcon previous = owners.put(icon.get(), icon);
            assertEquals(null, previous, () -> icon + " and " + previous + " share the key " + icon.get());
        }
    }

    @Test
    public void testTheVocabularyHoldsTheFiveOriginalsAndThirtyPurposeNames()
    {
        assertEquals(35, StandardIcon.values().length);
        assertEquals("envelope-open-text", StandardIcon.ENVELOPE.get());
        assertEquals("dollar-sign", StandardIcon.DOLLAR_SIGN.get());
        assertEquals("microscope", StandardIcon.MICROSCOPE.get());
        assertEquals("heartbeat", StandardIcon.HEARTBEAT.get());
        assertEquals("dna", StandardIcon.DNA.get());
    }

    @Test
    public void testTheKeysTheCardNamesMapAsAgreed()
    {
        assertEquals("ellipsis-v", StandardIcon.MORE.get());
        assertEquals("trash-alt", StandardIcon.DELETE.get());
        assertEquals("pen", StandardIcon.EDIT.get());
        assertEquals("sync-alt", StandardIcon.REFRESH.get());
        assertEquals("calendar-alt", StandardIcon.CALENDAR.get());
    }

    @Test
    public void testOfResolvesANameAndNothingElse()
    {
        assertEquals(StandardIcon.MORE, StandardIcon.of("MORE")
                                                    .orElseThrow());
        assertFalse(StandardIcon.of("more")
                                .isPresent());
        assertFalse(StandardIcon.of("ellipsis-v")
                                .isPresent());
    }
}
