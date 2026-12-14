package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.domain.Text.Emphasis;
import org.omnaest.react4j.domain.Text.Style;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * plan-283 S1 static-render fidelity test for {@code Text}: through the REAL {@link NodeHierarchyStaticRenderer} pipeline, a {@code Text} without a style
 * renders exactly as it always did (its escaped texts joined by a blank, no element of its own), and a styled one wraps the same texts in one element.
 *
 * @see org.omnaest.react4j.service.internal.component.TextImpl#asRenderer()
 */
public class TextStaticRenderTest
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

    /**
     * plan-372 R5-T, accepted deviation (user decision Q15 B, 2026-12-13): an unstyled, unemphasised text renders its escaped texts joined by a blank
     * inside one plain {@code <span>}, so it is its own flex item inside a Stack. It was pinned BEFORE as the bare {@code Hello A &amp; B &lt;x&gt;}.
     */
    @Test
    public void testUnstyledTextRendersItsEscapedTextsJoinedByABlankInsideAPlainSpan() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newText()
                                                                                              .addText("Hello")
                                                                                              .addText("A & B <x>")));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertEquals("<span>Hello A &amp; B &lt;x&gt;</span>", html);
    }

    /**
     * {@code withStyle(null)} is the unset state, not a style of its own: the render is the pinned unstyled one.
     */
    @Test
    public void testLeadAndSmallWrapTheTextsInTheirOwnClasses() throws Exception
    {
        for (Style style : new Style[] { Style.LEAD, Style.SMALL })
        {
            ReactUIServiceImpl uiService = this.newUiService();

            uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newText()
                                                                                                  .addText("Hello")
                                                                                                  .withStyle(style)));

            assertEquals("<span class=\"" + style.toCssClass() + "\">Hello</span>", uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
        }
        assertEquals("lead react4j-text-lead", Style.LEAD.toCssClass());
        assertEquals("small", Style.SMALL.toCssClass());
    }

    @Test
    public void testStyleOfNullRendersAsTheUnstyledText() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newText()
                                                                                              .addText("Hello")
                                                                                              .addText("A & B <x>")
                                                                                              .withStyle(Style.MUTED)
                                                                                              .withStyle(null)));

        assertEquals("<span>Hello A &amp; B &lt;x&gt;</span>", uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    /**
     * plan-284: every emphasis wraps ALL the texts in its semantic element, nested in enum order with the first member outermost whatever the order of the
     * calls, and the texts are escaped exactly as without emphasis.
     */
    @Test
    public void testEmphasisNestsItsElementsInEnumOrderAroundTheEscapedTexts() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newText()
                                                                                              .addText("Hello")
                                                                                              .addText("A & B <x>")
                                                                                              .withEmphasis(Emphasis.STRIKETHROUGH, Emphasis.BOLD)
                                                                                              .withEmphasis(Emphasis.ITALIC)));

        assertEquals("<strong><em><del>Hello A &amp; B &lt;x&gt;</del></em></strong>", uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    @Test
    public void testASingleEmphasisWrapsOnlyItsOwnElement() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newText()
                                                                                              .addText("Hello")
                                                                                              .withEmphasis(Emphasis.ITALIC)));

        assertEquals("<em>Hello</em>", uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    /**
     * With a style too, the style span is the outer element and the emphasis sits inside it.
     */
    @Test
    public void testEmphasisSitsInsideTheStyleSpan() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newText()
                                                                                              .addText("Hello")
                                                                                              .withStyle(Style.MUTED)
                                                                                              .withEmphasis(Emphasis.BOLD, Emphasis.STRIKETHROUGH)));

        assertEquals("<span class=\"" + Style.MUTED.toCssClass() + "\"><strong><del>Hello</del></strong></span>",
                     uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    /**
     * A muted text wraps ALL its texts in exactly one span carrying the mapped theme class, and the texts are escaped exactly as without a style.
     */
    @Test
    public void testMutedTextWrapsTheEscapedTextsInOneSpanWithTheMappedClass() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newText()
                                                                                              .addText("Hello")
                                                                                              .addText("A & B <x>")
                                                                                              .withStyle(Style.MUTED)));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertEquals("<span class=\"" + Style.MUTED.toCssClass() + "\">Hello A &amp; B &lt;x&gt;</span>", html);
    }
}
