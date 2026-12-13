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
package org.omnaest.react4j.service.internal.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.EventHandler;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.raw.Handler;
import org.omnaest.react4j.domain.raw.Target;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer.EventHandlerRegistrationSupport;
import org.omnaest.react4j.domain.rendering.components.HandlerEmitter;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.service.internal.nodes.ButtonNode;
import org.omnaest.react4j.service.internal.nodes.handler.ServerHandler;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;
import org.omnaest.react4j.testsupport.NodeJson;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Regression test for plan-29 Bug 2a: a {@link ButtonImpl} with no {@code onClick} handler must render with a null
 * {@code onClick} node property and must not register any handler - it must not trigger a server click round-trip at
 * all.
 *
 * @see ButtonImpl
 */
public class ButtonImplTest
{
    private ComponentContext newContext()
    {
        ComponentContext context = mock(ComponentContext.class);
        when(context.getTextResolver()).thenReturn(mock(LocalizedTextResolverService.class));
        return context;
    }

    @Test
    public void testButtonWithOnClickRendersNonNullServerHandlerAndWithoutIsNull()
    {
        ComponentContext context = this.newContext();

        ButtonImpl buttonWithHandler = new ButtonImpl(context);
        buttonWithHandler.onClick(mock(EventHandler.class));

        Location location0 = mock(Location.class);
        when(location0.get()).thenReturn(Arrays.asList("root", buttonWithHandler.getId()));

        ButtonNode node0 = (ButtonNode) buttonWithHandler.asRenderer()
                                                         .render(mock(RenderingProcessor.class), location0, Optional.empty());
        assertNotNull(node0.getOnClick());
        assertTrue(node0.getOnClick() instanceof ServerHandler);

        ButtonImpl buttonWithoutHandler = new ButtonImpl(context);
        Location location1 = mock(Location.class);
        when(location1.get()).thenReturn(Arrays.asList("root", buttonWithoutHandler.getId()));

        ButtonNode node1 = (ButtonNode) buttonWithoutHandler.asRenderer()
                                                            .render(mock(RenderingProcessor.class), location1, Optional.empty());
        assertNull(node1.getOnClick());
    }

    /**
     * AC-2b (plan-78 Slice 2, Cliff C1-A): the {@code onClick} node DTO is produced by the
     * {@link RenderingProcessor}'s {@link HandlerEmitter}, not by {@code new ServerHandler(...)} constructed
     * directly inside {@code render(...)} - and the {@link Handler} the emitter returns is embedded verbatim,
     * carrying the correct {@link Target} derived from the render {@link Location}.
     */
    @Test
    public void testButtonObtainsOnClickFromRenderingProcessorHandlerEmitterWithCorrectTarget()
    {
        ComponentContext context = this.newContext();

        ButtonImpl button = new ButtonImpl(context);
        EventHandler handler = mock(EventHandler.class);
        button.onClick(handler);

        Location location = mock(Location.class);
        when(location.get()).thenReturn(Arrays.asList("root", button.getId()));
        Target expectedTarget = Target.from(location);

        RenderingProcessor renderingProcessor = mock(RenderingProcessor.class);
        HandlerEmitter handlerEmitter = mock(HandlerEmitter.class);
        ServerHandler emittedHandler = new ServerHandler(expectedTarget);
        when(renderingProcessor.handlers()).thenReturn(handlerEmitter);
        when(handlerEmitter.emitEventHandler(eq(expectedTarget), eq(handler))).thenReturn(emittedHandler);

        ButtonNode node = (ButtonNode) button.asRenderer()
                                             .render(renderingProcessor, location, Optional.empty());

        verify(handlerEmitter, times(1)).emitEventHandler(expectedTarget, handler);
        assertSame(emittedHandler, node.getOnClick());
        assertEquals(expectedTarget, ((ServerHandler) node.getOnClick()).getTarget());
    }

    private ButtonNode render(ButtonImpl button)
    {
        return (ButtonNode) button.asRenderer()
                                  .render(mock(RenderingProcessor.class), mock(Location.class), Optional.empty());
    }

    @Test
    public void testWithIconCarriesTheFontAwesomeKeyOfTheIconOnTheNode()
    {
        ButtonImpl button = new ButtonImpl(this.newContext());
        button.withName("Add")
              .withIcon(StandardIcon.ADD);

        assertEquals(StandardIcon.ADD.get(), this.render(button)
                                                 .getIcon());
    }

    @Test
    public void testAButtonWithoutAnIconKeepsItsJsonFreeOfTheIconField() throws Exception
    {
        ButtonImpl button = new ButtonImpl(this.newContext());
        button.withName("Save");

        JsonNode json = NodeJson.of(this.render(button));

        assertFalse(json.has("icon"), json::toString);
        assertTrue(json.has("ariaLabel"), "the existing fields stay: " + json);
    }

    @Test
    public void testAnIconOnlyButtonWithoutAnAriaLabelFailsNamingWithAriaLabel()
    {
        ButtonImpl button = new ButtonImpl(this.newContext());
        button.withIcon(StandardIcon.MORE);

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> this.render(button));

        assertTrue(exception.getMessage()
                            .contains("withAriaLabel"),
                   exception.getMessage());
    }

    @Test
    public void testAnIconOnlyButtonWithAnAriaLabelRendersAndKeepsTheLabel()
    {
        ButtonImpl button = new ButtonImpl(this.newContext());
        button.withIcon(StandardIcon.MORE)
              .withAriaLabel("More actions");

        ButtonNode node = this.render(button);

        assertEquals("More actions", node.getAriaLabel());
        assertEquals("ellipsis-v", node.getIcon());
    }

    @Test
    public void testIconAndLabelSurviveTemplating()
    {
        ButtonImpl button = new ButtonImpl(this.newContext());
        button.withIcon(StandardIcon.MORE)
              .withAriaLabel("More actions");

        ButtonNode node = this.render((ButtonImpl) button.asTemplateProvider()
                                                         .get());

        assertEquals("ellipsis-v", node.getIcon());
        assertEquals("More actions", node.getAriaLabel());
    }

    @Test
    public void testManageEventHandlerRegistersOnlyWhenOnClickSet()
    {
        ComponentContext context = this.newContext();

        ButtonImpl buttonWithHandler = new ButtonImpl(context);
        EventHandler handler = mock(EventHandler.class);
        buttonWithHandler.onClick(handler);

        EventHandlerRegistrationSupport supportWithHandler = mock(EventHandlerRegistrationSupport.class);
        UIComponentRenderer rendererWithHandler = buttonWithHandler.asRenderer();
        rendererWithHandler.manageEventHandler(supportWithHandler);
        verify(supportWithHandler, times(1)).register(handler);

        ButtonImpl buttonWithoutHandler = new ButtonImpl(context);
        EventHandlerRegistrationSupport supportWithoutHandler = mock(EventHandlerRegistrationSupport.class);
        UIComponentRenderer rendererWithoutHandler = buttonWithoutHandler.asRenderer();
        rendererWithoutHandler.manageEventHandler(supportWithoutHandler);
        verify(supportWithoutHandler, never()).register(any(EventHandler.class));
    }
}
