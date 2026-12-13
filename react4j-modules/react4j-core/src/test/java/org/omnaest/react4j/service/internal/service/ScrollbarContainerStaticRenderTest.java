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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.domain.ScrollbarContainer.VerticalBoxMode;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * Goal-4 static-render fidelity test (plan-74 F2 mechanical burn-down): asserts that a {@code ScrollbarContainer}'s
 * registered HTML {@code NodeRenderer} emits an overflow-auto wrapper carrying its configured box-mode classes and
 * composes its content, through the REAL {@link NodeHierarchyStaticRenderer} pipeline.
 *
 * @see org.omnaest.react4j.service.internal.component.ScrollbarContainerImpl#asRenderer()
 */
public class ScrollbarContainerStaticRenderTest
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
    public void testVerticalBoxModeIsRenderedAsAClassAndOverflowIsAuto() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newScrollbarContainer()
                                                                                              .withVerticalBox(VerticalBoxMode.FULL_PARENT_HEIGHT)
                                                                                              .withContent(factory.newText()
                                                                                                                  .addText("Scrollable"))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertFalse(html.isEmpty());
        assertTrue(html.contains("overflow-auto"), () -> "expected the overflow-auto class in: " + html);
        assertTrue(html.contains("v-box-full-parent-height"), () -> "expected the vertical box mode class in: " + html);
        assertTrue(html.contains("Scrollable"), () -> "expected the composed content in: " + html);
    }

    /**
     * plan-320 S13 (kanban 3277cf97): pinned BEFORE the static renderer read {@code announcedUpdates} (plan-261 policy criterion 2a), the complete output
     * of a scrollbar container with the default modes and no announced updates.
     */
    @Test
    public void testContainerWithoutAnnouncedUpdatesRendersAsItAlwaysDid() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newScrollbarContainer()
                                                                                              .withContent(factory.newText()
                                                                                                                  .addText("Scrollable"))));

        assertEquals("<div class=\"overflow-auto v-box-default-height h-box-default-width\"><span>Scrollable</span></div>",
                     uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    /**
     * plan-320 S13, ScrollbarContainer.tsx lines 69-75: announced updates put the live region attributes on a div around the content INSIDE the scroll
     * container (not on the scroll container itself), exactly as the client component does.
     */
    @Test
    public void testAnnouncedUpdatesRenderALiveRegionAroundTheContent() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newScrollbarContainer()
                                                                                              .withAnnouncedUpdates(true)
                                                                                              .withContent(factory.newText()
                                                                                                                  .addText("Scrollable"))));

        assertEquals("<div class=\"overflow-auto v-box-default-height h-box-default-width\">"
                     + "<div role=\"log\" aria-live=\"polite\" aria-relevant=\"additions\"><span>Scrollable</span></div></div>",
                     uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML));
    }

    /**
     * Announced updates switched off again are the unset state: no live region.
     */
    @Test
    public void testAnnouncedUpdatesSwitchedOffAgainRenderNoLiveRegion() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newScrollbarContainer()
                                                                                              .withAnnouncedUpdates(true)
                                                                                              .withAnnouncedUpdates(false)
                                                                                              .withContent(factory.newText()
                                                                                                                  .addText("Scrollable"))));

        assertFalse(uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML)
                             .contains("role=\"log\""));
    }
}
