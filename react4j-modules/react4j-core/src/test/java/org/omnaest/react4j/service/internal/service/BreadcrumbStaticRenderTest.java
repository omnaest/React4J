/*******************************************************************************
 * Copyright 2021 Danny Kunz
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You may obtain a copy
 * of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 ******************************************************************************/
package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * Goal-4 static-render fidelity test (plan-74 F2 mechanical burn-down): asserts that a {@code Breadcrumb}'s
 * registered HTML {@code NodeRenderer} emits a semantic {@code <nav><ol class="breadcrumb">} with a linked entry and
 * an active (unlinked) entry, through the REAL {@link NodeHierarchyStaticRenderer} pipeline.
 *
 * @see org.omnaest.react4j.service.internal.component.BreadcrumbImpl#asRenderer()
 */
public class BreadcrumbStaticRenderTest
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

    @Test
    public void testLinkedAndActiveEntriesAreRenderedAsNavAndOl() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBreadcrumb()
                                                                                              .addEntry(entry -> entry.withText("Home")
                                                                                                                      .withLink("/home"))
                                                                                              .addEntry(entry -> entry.withText("Current")
                                                                                                                      .withActiveState(true))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertFalse(html.isEmpty());
        assertTrue(html.contains("<nav aria-label=\"breadcrumb\">"), () -> "expected the breadcrumb nav landmark in: " + html);
        assertTrue(html.contains("<ol class=\"breadcrumb\">"), () -> "expected the breadcrumb list in: " + html);
        assertTrue(html.contains("<a href=\"/home\">Home</a>"), () -> "expected the linked entry in: " + html);
        assertTrue(html.contains("breadcrumb-item active"), () -> "expected the active entry class in: " + html);
        assertTrue(html.contains("Current"), () -> "expected the active entry's resolved text in: " + html);
    }

    /**
     * plan-320 S3a, property 4: the static href precedence is {@code link > linkedId} (the interactive renderer's frozen order is
     * {@code active > onClick > link > linkedId}, and a static render has no onClick). An entry with only a linked locator links to the in-page anchor, an
     * entry with only a link links to it, and with both the link wins.
     */
    @Test
    public void testLinkBeatsLinkedIdAndLinkedIdAloneLinksToTheAnchor() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBreadcrumb()
                                                                                              .addEntry(entry -> entry.withText("OnlyLink")
                                                                                                                      .withLink("/only-link"))
                                                                                              .addEntry(entry -> entry.withText("OnlyLinkedId")
                                                                                                                      .withLinkedLocator("section-a"))
                                                                                              .addEntry(entry -> entry.withText("Both")
                                                                                                                      .withLink("/both-link")
                                                                                                                      .withLinkedLocator("section-b"))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertTrue(html.contains("<a href=\"/only-link\">OnlyLink</a>"), () -> "expected the link entry in: " + html);
        assertTrue(html.contains("<a href=\"#section-a\">OnlyLinkedId</a>"), () -> "expected the linked-locator-only entry to point at the anchor in: " + html);
        assertTrue(html.contains("<a href=\"/both-link\">Both</a>"), () -> "expected the link to win over the linked locator in: " + html);
        assertFalse(html.contains("#section-b"), () -> "the linked locator of an entry that also has a link must not surface in: " + html);
    }

    /**
     * plan-320 S3a, property 4: an active entry beats link and linked locator alike and renders no anchor at all.
     */
    @Test
    public void testAnActiveEntryRendersNoAnchorEvenWithLinkAndLinkedId() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBreadcrumb()
                                                                                              .addEntry(entry -> entry.withText("Current")
                                                                                                                      .withLink("/current")
                                                                                                                      .withLinkedLocator("section-a")
                                                                                                                      .withActiveState(true))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertTrue(html.contains("<li class=\"breadcrumb-item active\">Current</li>"), () -> "expected the active entry as bare text in: " + html);
        assertFalse(html.contains("<a"), () -> "an active entry must not be an anchor in: " + html);
    }

    /**
     * plan-320 S3a, property 4: a non-active entry with neither link nor linked locator renders its anchor without any {@code href} attribute (never
     * {@code href="null"}), as {@code Breadcrumb.tsx} sets no href then.
     */
    @Test
    public void testAnEntryWithNeitherLinkNorLinkedIdRendersNoHrefAttribute() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBreadcrumb()
                                                                                              .addEntry(entry -> entry.withText("Nowhere"))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertTrue(html.contains("<li class=\"breadcrumb-item\"><a>Nowhere</a></li>"), () -> "expected an anchor without href in: " + html);
        assertFalse(html.contains("href"), () -> "expected no href attribute at all in: " + html);
    }

    /**
     * plan-262 AC-6 (S1), the criterion-2a drift guard: a {@code Breadcrumb} that calls neither
     * {@code withLinkLocator} nor {@code onClick} must render its {@code <nav>} with NO {@code id} attribute at
     * all - not {@code id=""}, not {@code id="null"}. Demonstrated to actually bite: temporarily emitting the
     * {@code id} unconditionally in {@link org.omnaest.react4j.service.internal.component.BreadcrumbImpl} turns
     * this RED naming the {@code id} attribute (reported verbatim in the implementer's report), then GREEN again
     * once reverted.
     */
    @Test
    public void testUnsetLinkLocatorRendersNoIdAttributeOnTheNav() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBreadcrumb()
                                                                                              .addEntry(entry -> entry.withText("Home")
                                                                                                                      .withLink("/home"))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertFalse(html.contains("<nav aria-label=\"breadcrumb\" id="), () -> "expected NO id attribute on the <nav> when withLinkLocator was never "
                                                                               + "called, in: " + html);
    }

    /**
     * plan-262 AC-7 (S1): with {@code withLinkLocator("x")} set, the HTML renderer emits {@code id="x"} on the
     * {@code <nav>}.
     */
    @Test
    public void testLinkLocatorRendersAsIdAttributeOnTheNav() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBreadcrumb()
                                                                                              .withLinkLocator("ancestor-trail")
                                                                                              .addEntry(entry -> entry.withText("Home")
                                                                                                                      .withLink("/home"))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertTrue(html.contains("<nav aria-label=\"breadcrumb\" id=\"ancestor-trail\">"),
                   () -> "expected the withLinkLocator value rendered as the <nav>'s id attribute, in: " + html);
    }

    /** plan-422 S3, AC3.1: an entry without aria label and tooltip renders byte-for-byte as before (pinned from HEAD cda5f59 before the change). */
    @Test
    public void testAnEntryWithoutAriaLabelAndTooltipRendersByteIdentically() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBreadcrumb()
                                                                                              .addEntry(entry -> entry.withText("Home")
                                                                                                                      .withLink("/home"))
                                                                                              .addEntry(entry -> entry.withText("Current")
                                                                                                                      .withActiveState(true))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertTrue(html.contains("<nav aria-label=\"breadcrumb\"><ol class=\"breadcrumb\"><li class=\"breadcrumb-item\"><a href=\"/home\">Home</a></li>"
                                 + "<li class=\"breadcrumb-item active\">Current</li></ol></nav>"),
                   () -> "unset output changed: " + html);
    }

    /** plan-422 S3, AC3.1: aria label and tooltip are written on the anchor (escaped); an active entry has no anchor and carries neither. */
    @Test
    public void testAriaLabelAndTooltipAreWrittenOnTheAnchorEscapedAndNotOnTheActiveEntry() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBreadcrumb()
                                                                                              .addEntry(entry -> entry.withText("Home")
                                                                                                                      .withLink("/home")
                                                                                                                      .withAriaLabel("Home \"start\" <b>&")
                                                                                                                      .withTooltip("Go \"home\""))
                                                                                              .addEntry(entry -> entry.withText("Current")
                                                                                                                      .withActiveState(true)
                                                                                                                      .withAriaLabel("Ignored")
                                                                                                                      .withTooltip("Ignored too"))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertTrue(html.contains("<a href=\"/home\" aria-label=\"Home &quot;start&quot; &lt;b&gt;&amp;\" title=\"Go &quot;home&quot;\">Home</a>"),
                   () -> "expected the escaped attributes on the anchor in: " + html);
        assertTrue(html.contains("<li class=\"breadcrumb-item active\">Current</li>"), () -> "the active entry must carry neither attribute in: " + html);
        assertFalse(html.contains("Ignored"), () -> "the active entry's label and tooltip must not be written in: " + html);
    }
}
