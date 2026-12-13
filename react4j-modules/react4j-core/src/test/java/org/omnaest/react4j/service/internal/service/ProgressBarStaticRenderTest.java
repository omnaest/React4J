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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.domain.ProgressBar;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * plan-372 R4-F, kanban 998bb624: the width of the static progress bar is {@code (value - min) / (max - min)}, as the client component computes it. The
 * default minimum (0) is pinned to the output it always had.
 *
 * @see org.omnaest.react4j.service.internal.component.ProgressBarImpl#asRenderer()
 */
public class ProgressBarStaticRenderTest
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
                                                                                               text != null ? text.getDefaultText() : "")
                                                                                          .build());
                    }
                };
            }
        };
    }

    private String render(Consumer<ProgressBar> configuration)
    {
        ReactUIServiceImpl uiService = this.newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory ->
        {
            ProgressBar progressBar = factory.newProgressBar()
                                             .withoutPadding();
            configuration.accept(progressBar);
            return progressBar;
        }));
        return uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML);
    }

    /**
     * Pinned BEFORE the change: with the default minimum 0 the output is what it always was
     */
    @Test
    public void testAProgressBarWithMinimumZeroRendersAsItAlwaysDid()
    {
        String html = this.render(progressBar -> progressBar.withValue(30));

        assertTrue(html.contains("style=\"width: 30%;\""), () -> "width of a min=0 bar in: " + html);
        assertTrue(html.contains("aria-valuenow=\"30\" aria-valuemin=\"0\" aria-valuemax=\"100\""), () -> "aria values of a min=0 bar in: " + html);
    }

    @Test
    public void testTheWidthIsMeasuredFromTheMinimum()
    {
        String html = this.render(progressBar -> progressBar.withMinimum(10)
                                                            .withMaximum(20)
                                                            .withValue(15));

        assertTrue(html.contains("style=\"width: 50%;\""), () -> "min=10 max=20 value=15 must be 50% wide in: " + html);
        assertTrue(html.contains("aria-valuenow=\"15\" aria-valuemin=\"10\" aria-valuemax=\"20\""), () -> "aria values in: " + html);
    }

    @Test
    public void testTheRatioTextIsMeasuredFromTheMinimumToo()
    {
        String html = this.render(progressBar -> progressBar.withMinimum(10)
                                                            .withMaximum(20)
                                                            .withValue(15)
                                                            .withRatioText());

        assertTrue(html.contains(">50%</div>"), () -> "the ratio text of min=10 max=20 value=15 must say 50% in: " + html);
    }
}
