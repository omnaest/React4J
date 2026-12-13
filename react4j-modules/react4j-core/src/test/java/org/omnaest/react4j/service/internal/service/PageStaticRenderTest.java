package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * Plan-372 B1, acceptance criterion 4: through the REAL {@link NodeHierarchyStaticRenderer} pipeline, a {@code Page} renders the markup the client component
 * {@code Page.tsx} also renders (plan-372 section 8b, markup contract revision 2: hook classes plus Bootstrap utilities): the header only when there is a title, a subtitle or an action, each of its parts only when set,
 * the children in order inside their containers, and the texts escaped.
 * <p>
 * Each assertion compares the complete markup (with the template's indentation removed), so an element, a class or an order that is added, dropped or
 * changed fails by showing the whole output.
 *
 * @see org.omnaest.react4j.component.page.internal.renderer.PageRenderer
 */
public class PageStaticRenderTest
{
    private ReactUIServiceImpl newUiService()
    {
        return new ReactUIServiceImpl() {
            {
                this.eventHandlerRegistry = Mockito.mock(EventHandlerRegistry.class);
                this.nodeHierarchyStaticRenderer = new NodeHierarchyStaticRenderer();
                this.uiComponentFactoryService = new UIComponentFactoryServiceImpl() {
                    {
                        this.textResolver = (text, location) -> new I18nTextValue(MapUtils.builder()
                                                                                          .put(LocalizedTextResolverService.DEFAULT_LOCALE_KEY,
                                                                                               text.getDefaultText())
                                                                                          .build());
                    }
                };
            }
        };
    }

    private String render(UIComponentFactoryFunction page)
    {
        ReactUIServiceImpl uiService = this.newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(page));
        // the template indents its markup with tabs and line breaks, which carry no meaning
        return uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML)
                        .replaceAll(">\\s+<", "><");
    }

    private static final String OPEN_DEFAULT = "<div class=\"react4j-page react4j-page-width-default w-100 mx-auto px-3 px-md-4 py-4\">";

    @Test
    public void testAMinimalPageIsTheContentColumnOnlyWithTheDefaultWidth()
    {
        String output = this.render(factory -> factory.newPage()
                                                      .addContent(factory.newText()
                                                                         .addText("body")));

        assertEquals(OPEN_DEFAULT + "<div class=\"react4j-page-content vstack gap-4\"><span>body</span></div></div>", output);
    }

    @Test
    public void testAPageWithNothingAddedIsTheEmptyContentColumn()
    {
        String output = this.render(factory -> factory.newPage());

        assertEquals(OPEN_DEFAULT + "<div class=\"react4j-page-content vstack gap-4\"></div></div>", output);
    }

    @Test
    public void testAFullPageRendersHeaderWithTitleSubtitleAndActionsThenTheContentInOrder()
    {
        String output = this.render(factory -> factory.newPage()
                                                      .withWidth(Page.Width.NARROW)
                                                      .withTitle("Set up your vault")
                                                      .withSubtitle("Choose a master password.")
                                                      .addAction(factory.newText()
                                                                        .addText("action-one"))
                                                      .addAction(factory.newText()
                                                                        .addText("action-two"))
                                                      .addContent(factory.newText()
                                                                         .addText("content-one"))
                                                      .addContent(factory.newText()
                                                                         .addText("content-two")));

        assertEquals("<div class=\"react4j-page react4j-page-width-narrow w-100 mx-auto px-3 px-md-4 py-4\">" //
                     + "<header class=\"react4j-page-header d-flex flex-wrap align-items-end justify-content-between gap-3 mb-4\">" //
                     + "<div class=\"react4j-page-heading\">" //
                     + "<h1 class=\"react4j-page-title fs-3 m-0 p-0\">Set up your vault</h1>" //
                     + "<p class=\"react4j-page-subtitle text-body-secondary mt-1 mb-0\">Choose a master password.</p>" //
                     + "</div>" //
                     + "<div class=\"react4j-page-actions d-flex flex-wrap gap-2\"><span>action-one</span><span>action-two</span></div>" //
                     + "</header>" //
                     + "<div class=\"react4j-page-content vstack gap-4\"><span>content-one</span><span>content-two</span></div>" //
                     + "</div>", output);
    }

    @Test
    public void testATitleAloneRendersTheHeadingWithoutSubtitleAndWithoutActions()
    {
        String output = this.render(factory -> factory.newPage()
                                                      .withTitle("Only title"));

        assertEquals(OPEN_DEFAULT + "<header class=\"react4j-page-header d-flex flex-wrap align-items-end justify-content-between gap-3 mb-4\"><div class=\"react4j-page-heading\">"
                     + "<h1 class=\"react4j-page-title fs-3 m-0 p-0\">Only title</h1></div></header><div class=\"react4j-page-content vstack gap-4\"></div></div>", output);
    }

    @Test
    public void testASubtitleAloneRendersTheSubtitleWithoutTitleAndWithoutActions()
    {
        String output = this.render(factory -> factory.newPage()
                                                      .withSubtitle("Only subtitle"));

        assertEquals(OPEN_DEFAULT + "<header class=\"react4j-page-header d-flex flex-wrap align-items-end justify-content-between gap-3 mb-4\"><div class=\"react4j-page-heading\">"
                     + "<p class=\"react4j-page-subtitle text-body-secondary mt-1 mb-0\">Only subtitle</p></div></header><div class=\"react4j-page-content vstack gap-4\"></div></div>", output);
    }

    @Test
    public void testAnActionAloneStillOpensTheHeaderWithAnEmptyHeadingBesideTheActions()
    {
        String output = this.render(factory -> factory.newPage()
                                                      .addAction(factory.newText()
                                                                        .addText("act")));

        assertEquals(OPEN_DEFAULT + "<header class=\"react4j-page-header d-flex flex-wrap align-items-end justify-content-between gap-3 mb-4\"><div class=\"react4j-page-heading\"></div>"
                     + "<div class=\"react4j-page-actions d-flex flex-wrap gap-2\"><span>act</span></div></header><div class=\"react4j-page-content vstack gap-4\"></div></div>", output);
    }

    @Test
    public void testNoHeaderAndNoActionsElementWithoutTitleSubtitleAndActions()
    {
        String output = this.render(factory -> factory.newPage()
                                                      .addContent(factory.newText()
                                                                         .addText("body")));

        assertFalse(output.contains("react4j-page-header"), output);
        assertFalse(output.contains("react4j-page-heading"), output);
        assertFalse(output.contains("react4j-page-actions"), output);
        assertFalse(output.contains("<h1"), output);
    }

    @Test
    public void testEveryWidthRendersItsOwnClassOnTheRootElement()
    {
        for (Page.Width width : Page.Width.values())
        {
            String output = this.render(factory -> factory.newPage()
                                                          .withWidth(width));

            assertTrue(output.startsWith("<div class=\"react4j-page react4j-page-width-" + width.name()
                                                                                                .toLowerCase()
                                         + " w-100 mx-auto px-3 px-md-4 py-4\">"),
                       width + ": " + output);
        }
    }

    @Test
    public void testTitleAndSubtitleAreHtmlEscaped()
    {
        String output = this.render(factory -> factory.newPage()
                                                      .withTitle("<script>alert(1)</script> & \"q\"")
                                                      .withSubtitle("<b>sub</b>"));

        assertFalse(output.contains("<script>"), output);
        assertFalse(output.contains("<b>"), output);
        assertTrue(output.contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp;"), output);
        assertTrue(output.contains("&lt;b&gt;sub&lt;/b&gt;"), output);
    }
}
