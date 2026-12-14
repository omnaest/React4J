package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.i18n.I18nTextValue;

/**
 * plan-372 A2: the framework label vocabulary. Algorithmic, no Spring, no mocks.
 */
public class FrameworkLabelTest
{
    private static class RecordingResolver implements LocalizedTextResolverService
    {
        final List<I18nText> texts     = new ArrayList<>();
        final List<Location> locations = new ArrayList<>();

        @Override
        public I18nTextValue apply(I18nText text, Location location)
        {
            this.texts.add(text);
            this.locations.add(location);
            return new I18nTextValue(Map.of(DEFAULT_LOCALE_KEY, text.getDefaultText()));
        }
    }

    /** The exact English the framework showed before the strings became labels: the source text of every translation, so it must not drift. */
    @Test
    public void testEveryMemberCarriesTodaysExactEnglish()
    {
        assertEquals("Skip to main content", FrameworkLabel.SKIP_LINK.sourceText());
        assertEquals("Toggle navigation", FrameworkLabel.TOGGLE_NAVIGATION.sourceText());
        assertEquals("Working", FrameworkLabel.BUSY.sourceText());
        assertEquals("Diagram zoom controls", FrameworkLabel.DIAGRAM_ZOOM_CONTROLS.sourceText());
        assertEquals("Zoom ratio", FrameworkLabel.DIAGRAM_ZOOM_RATIO.sourceText());
        assertEquals("Zoom in", FrameworkLabel.DIAGRAM_ZOOM_IN.sourceText());
        assertEquals("Zoom out", FrameworkLabel.DIAGRAM_ZOOM_OUT.sourceText());
        assertEquals("Reset zoom", FrameworkLabel.DIAGRAM_RESET_ZOOM.sourceText());
        assertEquals("Reset", FrameworkLabel.DIAGRAM_RESET.sourceText());
        assertEquals("Scrollable diagram", FrameworkLabel.DIAGRAM_SCROLLABLE.sourceText());
        assertEquals("Whole diagram", FrameworkLabel.DIAGRAM_WHOLE.sourceText());
        assertEquals("Fit (100%)", FrameworkLabel.DIAGRAM_FIT.sourceText());
        assertEquals("Custom", FrameworkLabel.DIAGRAM_CUSTOM.sourceText());
        assertEquals("Show password", FrameworkLabel.SHOW_PASSWORD.sourceText());
        assertEquals("Hide password", FrameworkLabel.HIDE_PASSWORD.sourceText());
        assertEquals("showPassword", FrameworkLabel.SHOW_PASSWORD.key());
        assertEquals("hidePassword", FrameworkLabel.HIDE_PASSWORD.key());
        assertEquals("Actions", FrameworkLabel.ROW_ACTIONS.sourceText());
        assertEquals("rowActions", FrameworkLabel.ROW_ACTIONS.key());
        assertEquals("Dialog", FrameworkLabel.DIALOG.sourceText());
        assertEquals("dialog", FrameworkLabel.DIALOG.key());
        assertEquals(17, FrameworkLabel.values().length, "a new member needs its own pinned text above");
    }

    @Test
    public void testKeysAreUniqueAndLocationsAreFixedPerMember()
    {
        Set<String> keys = new HashSet<>();
        Set<List<String>> locations = new HashSet<>();
        for (FrameworkLabel label : FrameworkLabel.values())
        {
            assertTrue(keys.add(label.key()), () -> "duplicate key " + label.key());
            assertEquals(List.of("react4j", "label", label.name()), label.location()
                                                                         .get());
            assertTrue(locations.add(label.location()
                                          .get()));
        }
    }

    @Test
    public void testAMemberResolvesItsSourceTextAgainstItsOwnLocationAndTheTextKeyDoesNotDependOnAnyScreen()
    {
        RecordingResolver resolver = new RecordingResolver();

        I18nTextValue value = FrameworkLabel.SKIP_LINK.resolve(resolver);

        assertEquals("Skip to main content", value.getLocaleToText().get(LocalizedTextResolverService.DEFAULT_LOCALE_KEY));
        I18nText text = resolver.texts.get(0);
        assertEquals("Skip to main content", text.getDefaultText());
        assertEquals("en", text.getDefaultLocale()
                               .asLocale()
                               .getLanguage());
        assertTrue(text.getTextKey(resolver.locations.get(0))
                       .startsWith("react4j.label.SKIP_LINK."),
                   () -> text.getTextKey(resolver.locations.get(0)));
    }

    @Test
    public void testResolveAllKeepsTheGivenOrderUnderTheCamelCaseKeys()
    {
        Map<String, I18nTextValue> labels = FrameworkLabel.resolveAll(new RecordingResolver(), FrameworkLabel.BUSY, FrameworkLabel.SKIP_LINK);

        assertEquals(List.of("busy", "skipLink"), new ArrayList<>(labels.keySet()));
    }

    @Test
    public void testWithoutAResolverNothingIsResolved()
    {
        assertNull(FrameworkLabel.BUSY.resolve(null));
        assertNull(FrameworkLabel.resolveAll(null, FrameworkLabel.BUSY));
    }
}
