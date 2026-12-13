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
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * Goal-4 static-render fidelity test (plan-74 F2 mechanical burn-down): asserts that an {@code Icon}'s registered
 * HTML {@code NodeRenderer} emits a semantic icon element carrying the configured icon key, through the REAL
 * {@link NodeHierarchyStaticRenderer} pipeline.
 *
 * @see org.omnaest.react4j.service.internal.component.IconImpl#asRenderer()
 */
public class IconStaticRenderTest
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

    private String render(UIComponentFactoryFunction root)
    {
        ReactUIServiceImpl uiService = this.newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(root));
        return uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);
    }

    /**
     * Accepted deviation from criterion 2a (plan-372 K6): the static icon follows the client ({@code fas}, a trailing {@code &nbsp;}) and is
     * hidden from assistive technology.
     */
    @Test
    public void testIconRendersTheClientsElementWithIconKeyAndIsHiddenFromAssistiveTechnology() throws Exception
    {
        String html = this.render(factory -> factory.newIcon()
                                                    .from(StandardIcon.DNA));

        assertFalse(html.isEmpty());
        assertTrue(html.contains("<i class=\"fas fa-dna\" aria-hidden=\"true\">&nbsp;</i>"), () -> "expected the decorative icon element for 'dna' in: " + html);
        assertFalse(html.contains("class=\"fa fa-"), () -> "the old 'fa' prefix must be gone in: " + html);
    }

    @Test
    public void testALabelledIconIsNamedByExactlyItsLabelAndNotHidden() throws Exception
    {
        String html = this.render(factory -> factory.newIcon()
                                                    .from(StandardIcon.DNA)
                                                    .withAriaLabel("Genome data"));

        assertTrue(html.contains("<i class=\"fas fa-dna\" role=\"img\" aria-label=\"Genome data\">&nbsp;</i>"), html);
        assertFalse(html.contains("aria-hidden"), html);
    }

    @Test
    public void testAnIconWithoutAKeyRendersNothingLikeTheClient() throws Exception
    {
        String html = this.render(factory -> factory.newIcon());

        assertFalse(html.contains("<i"), html);
    }

    @Test
    public void testTheParagraphAndTheUnsortedListReachTheSameDecorativeIcon() throws Exception
    {
        String paragraph = this.render(factory -> factory.newParagraph()
                                                         .addText(StandardIcon.HEARTBEAT, "pulse"));
        String list = this.render(factory -> factory.newUnsortedList()
                                                    .addText(StandardIcon.HEARTBEAT, "pulse"));

        assertTrue(paragraph.contains("<i class=\"fas fa-heartbeat\" aria-hidden=\"true\">&nbsp;</i>"), paragraph);
        assertTrue(list.contains("<i class=\"fas fa-heartbeat\" aria-hidden=\"true\">&nbsp;</i>"), list);
    }
}
