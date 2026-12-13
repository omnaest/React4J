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
import org.omnaest.react4j.domain.Badge.Style;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * Goal-4 static-render fidelity test (plan-74 F2 mechanical burn-down): asserts that a {@code Badge}'s registered
 * HTML {@code NodeRenderer} emits a semantic {@code <span class="badge ...">} carrying its resolved text and style,
 * through the REAL {@link NodeHierarchyStaticRenderer} pipeline.
 *
 * @see org.omnaest.react4j.service.internal.component.BadgeImpl#asRenderer()
 */
public class BadgeStaticRenderTest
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
    public void testBadgeRendersSemanticSpanWithStyleAndText() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBadge()
                                                                                              .withText("New")
                                                                                              .withStyle(Style.SUCCESS)));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertFalse(html.isEmpty());
        assertTrue(html.contains("<span class=\"badge bg-success-subtle text-success-emphasis border border-success-subtle\">New</span>"), () -> "expected a semantic badge span in: " + html);
    }

    /**
     * plan-372 R4-F, kanban 2340d202: every style carries Bootstrap's text-bg helper (the background AND the text colour that reads on it) and no bare
     * bg class, exactly as {@code Badge.tsx} does, so a visitor sees the same readable badge before React mounts.
     */
    @Test
    public void testEveryStyleRendersTheSubtlePairingAndNoBareBgClass() throws Exception
    {
        for (Style style : Style.values())
        {
            ReactUIServiceImpl uiService = this.newUiService();

            uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newBadge()
                                                                                                  .withText("New")
                                                                                                  .withStyle(style)));

            String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);
            String lowerCase = style.name()
                                    .toLowerCase();

            String expected = style == Style.DARK ? "badge text-bg-dark" : "badge bg-" + lowerCase + "-subtle text-" + lowerCase + "-emphasis border border-" + lowerCase + "-subtle";
            assertTrue(html.contains("<span class=\"" + expected + "\">New</span>"), () -> "style " + style + " in: " + html);
        }
    }
}
