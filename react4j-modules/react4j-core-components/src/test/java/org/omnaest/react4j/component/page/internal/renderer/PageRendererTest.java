package org.omnaest.react4j.component.page.internal.renderer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.page.Page;

/**
 * Plan-372 B1, acceptance criterion 3: the mapping from {@link Page.Width} to the class the page element carries is total (every member, found by
 * enumerating {@code values()}), and it is ONE method. The client holds the same mapping in {@code Page.tsx}, so a member added here without its class token
 * is caught by this test rather than by a page that renders unstyled.
 *
 * @see PageRenderer#toWidthClass(Page.Width)
 */
public class PageRendererTest
{
    @Test
    public void testEveryWidthMapsToTheLowerCaseNameClassToken()
    {
        for (Page.Width width : Page.Width.values())
        {
            assertEquals("react4j-page-width-" + width.name()
                                                      .toLowerCase(),
                         PageRenderer.toWidthClass(width), width.name());
        }
    }

    @Test
    public void testNoTwoWidthsShareAClassToken()
    {
        Set<String> tokens = new HashSet<>();
        Arrays.stream(Page.Width.values())
              .forEach(width -> tokens.add(PageRenderer.toWidthClass(width)));

        assertEquals(Page.Width.values().length, tokens.size());
    }

    @Test
    public void testTheWidthsAreExactlyTheFourOfTheContractInOrder()
    {
        assertEquals(Arrays.asList("NARROW", "DEFAULT", "WIDE", "FULL"), Arrays.stream(Page.Width.values())
                                                                               .map(Enum::name)
                                                                               .collect(java.util.stream.Collectors.toList()));
        assertTrue(Arrays.stream(Page.Width.values())
                         .allMatch(width -> PageRenderer.toWidthClass(width)
                                                        .startsWith("react4j-page-width-")));
    }
}
