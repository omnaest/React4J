package org.omnaest.react4j.service.internal.component;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The one place the static markup of an icon is written, and the icon-only rule.
 *
 * @see IconMarkup
 */
public class IconMarkupTest
{
    @Test
    public void testAnIconWithoutALabelIsHiddenFromAssistiveTechnology()
    {
        assertEquals("<i class=\"fas fa-dna\" aria-hidden=\"true\">&nbsp;</i>", IconMarkup.standalone("dna", null));
        assertEquals("<i class=\"fas fa-dna\" aria-hidden=\"true\">&nbsp;</i>", IconMarkup.standalone("dna", "   "));
    }

    @Test
    public void testALabelledIconIsAnImageNamedByItsLabelAndNotHidden()
    {
        String markup = IconMarkup.standalone("dna", "Genome");

        assertEquals("<i class=\"fas fa-dna\" role=\"img\" aria-label=\"Genome\">&nbsp;</i>", markup);
    }

    @Test
    public void testTheLabelIsEscaped()
    {
        String markup = IconMarkup.standalone("dna", "\"><script>x</script>");

        assertTrue(markup.contains("aria-label=\"&quot;&gt;&lt;script&gt;x&lt;/script&gt;\""), markup);
    }

    @Test
    public void testNoKeyRendersNothing()
    {
        assertEquals("", IconMarkup.standalone(null, "label"));
        assertEquals("", IconMarkup.standalone("", null));
    }

    @Test
    public void testIconOnlyWithoutAnyNameFailsNamingTheRemedy()
    {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                       () -> IconMarkup.requireNameWhenIconOnly("Button", true, null, null, "withAriaLabel(...)"));

        assertTrue(exception.getMessage()
                            .contains("withAriaLabel"),
                   exception.getMessage());
        assertThrows(IllegalStateException.class, () -> IconMarkup.requireNameWhenIconOnly("Button", true, "  ", "", "withAriaLabel(...)"));
    }

    @Test
    public void testIconOnlyIsAcceptedWithATextOrALabelOrWithoutAnIcon()
    {
        assertDoesNotThrow(() -> IconMarkup.requireNameWhenIconOnly("Button", true, "Add", null, "x"));
        assertDoesNotThrow(() -> IconMarkup.requireNameWhenIconOnly("Button", true, null, "Add row", "x"));
        assertDoesNotThrow(() -> IconMarkup.requireNameWhenIconOnly("Button", false, null, null, "x"));
    }
}
