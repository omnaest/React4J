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
import org.omnaest.react4j.domain.Stack.Direction;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * Goal-4 static-render fidelity test (plan-74 F2 mechanical burn-down): asserts that a {@code Stack}'s registered
 * HTML {@code NodeRenderer} emits a flexbox wrapper reflecting its configured direction/gap and composes its
 * content, through the REAL {@link NodeHierarchyStaticRenderer} pipeline.
 *
 * @see org.omnaest.react4j.service.internal.component.StackImpl#asRenderer()
 */
public class StackStaticRenderTest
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
    public void testHorizontalDirectionAndGapAreRendered() throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();

        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newStack()
                                                                                              .withDirection(Direction.HORIZONTAL)
                                                                                              .withGap(4)
                                                                                              .withContent(factory.newText()
                                                                                                                  .addText("Item"))));

        String html = uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);

        assertFalse(html.isEmpty());
        assertTrue(html.contains("d-flex"), () -> "expected the flexbox wrapper class in: " + html);
        assertTrue(html.contains("flex-row"), () -> "expected the horizontal direction class in: " + html);
        assertTrue(html.contains("gap-4"), () -> "expected the configured gap class in: " + html);
        assertTrue(html.contains("Item"), () -> "expected the composed content in: " + html);
    }

    private String renderStack(java.util.function.Function<org.omnaest.react4j.domain.Stack, org.omnaest.react4j.domain.Stack> configure) throws Exception
    {
        ReactUIServiceImpl uiService = this.newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> configure.apply(factory.newStack())
                                                                                                .withContent(factory.newText()
                                                                                                                    .addText("Item"))));
        return uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);
    }

    /**
     * plan-410 L1, policy criterion 2a, pinned BEFORE the wrap option existed: the complete output of a stack that never asked for wrapping, in both
     * directions, and the same output when wrap is explicitly {@code false}.
     */
    @Test
    public void testAStackThatNeverAskedForWrappingRendersAsItAlwaysDid() throws Exception
    {
        assertEquals("<div class=\"d-flex flex-row gap-2\"><span>Item</span></div>", this.renderStack(stack -> stack.withDirection(Direction.HORIZONTAL)
                                                                                                                    .withGap(2)));
        assertEquals("<div class=\"d-flex flex-column gap-0\"><span>Item</span></div>", this.renderStack(stack -> stack));
        assertEquals("<div class=\"d-flex flex-row gap-2\"><span>Item</span></div>", this.renderStack(stack -> stack.withDirection(Direction.HORIZONTAL)
                                                                                                                    .withGap(2)
                                                                                                                    .withWrap(false)));
    }

    /**
     * plan-410 L1: a horizontal stack with wrap adds Bootstrap's {@code flex-wrap}, as {@code Stack.tsx} does; a vertical stack ignores the option.
     */
    @Test
    public void testWrapAddsFlexWrapToAHorizontalStackOnly() throws Exception
    {
        assertEquals("<div class=\"d-flex flex-row flex-wrap gap-2\"><span>Item</span></div>", this.renderStack(stack -> stack.withDirection(Direction.HORIZONTAL)
                                                                                                                              .withGap(2)
                                                                                                                              .withWrap(true)));
        assertEquals("<div class=\"d-flex flex-column gap-3\"><span>Item</span></div>", this.renderStack(stack -> stack.withGap(3)
                                                                                                                       .withWrap(true)));
    }
}
