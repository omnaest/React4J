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

import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.omnaest.react4j.domain.EventHandler;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.Modal;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.raw.Handler;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.raw.Target;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.components.HandlerEmitter;
import org.omnaest.react4j.domain.rendering.components.LocationSupport;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.domain.rendering.node.NodeRendererRegistry;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.nodes.ModalNode;
import org.omnaest.react4j.service.internal.nodes.handler.ServerHandler;
import org.omnaest.react4j.service.internal.service.FrameworkLabel;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;

public class ModalImpl extends AbstractUIComponentAndContentHolder<Modal> implements Modal
{
    private I18nText       title;
    private UIComponent<?> content;
    private UIComponent<?> footer;
    private boolean        visible;
    private Size           size;
    private boolean        centered;
    private boolean        fullscreen;
    private EventHandler   eventHandler;

    public ModalImpl(ComponentContext context)
    {
        super(context);
    }

    public ModalImpl(ComponentContext context, I18nText title, UIComponent<?> content, UIComponent<?> footer, boolean visible, Size size, boolean centered, boolean fullscreen, EventHandler eventHandler)
    {
        super(context);
        this.title = title;
        this.content = content;
        this.footer = footer;
        this.visible = visible;
        this.size = size;
        this.centered = centered;
        this.fullscreen = fullscreen;
        this.eventHandler = eventHandler;
    }

    @Override
    public Modal withTitle(String title)
    {
        this.title = this.toI18nText(title);
        return this;
    }

    @Override
    public Modal withContent(UIComponent<?> component)
    {
        this.content = component;
        return this;
    }

    @Override
    public Modal withFooter(UIComponent<?> footer)
    {
        this.footer = footer;
        return this;
    }

    @Override
    public Modal withVisible(boolean visible)
    {
        this.visible = visible;
        return this;
    }

    @Override
    public Modal withSize(Size size)
    {
        this.size = size;
        return this;
    }

    @Override
    public Modal withCentered(boolean centered)
    {
        this.centered = centered;
        return this;
    }

    @Override
    public Modal withFullscreen(boolean fullscreen)
    {
        this.fullscreen = fullscreen;
        return this;
    }

    @Override
    public Modal onClose(EventHandler eventHandler)
    {
        this.eventHandler = eventHandler;
        return this;
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new UIComponentRenderer() {
            @Override
            public Location getLocation(LocationSupport locationSupport)
            {
                return locationSupport.createLocation(ModalImpl.this.getId());
            }

            @Override
            public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> data)
            {
                LocalizedTextResolverService textResolver = ModalImpl.this.getTextResolver();
                ModalNode node = new ModalNode().setTitle(ModalImpl.this.title != null ? textResolver.apply(ModalImpl.this.title, location) : null)
                                                .setDialogLabel(ModalImpl.this.title == null ? FrameworkLabel.DIALOG.resolve(textResolver) : null)
                                                .setContent(renderingProcessor.process(ModalImpl.this.content, location))
                                                .setFooter(Optional.ofNullable(ModalImpl.this.footer)
                                                                   .map(footer -> renderingProcessor.process(footer, location))
                                                                   .orElse(null))
                                                .setVisible(ModalImpl.this.visible)
                                                .setSize(ModalImpl.this.size != null ? ModalImpl.this.size.toBootstrapToken() : null)
                                                .setCentered(ModalImpl.this.centered)
                                                .setFullscreen(ModalImpl.this.fullscreen);
                if (ModalImpl.this.eventHandler != null)
                {
                    node.setOnClose(ModalImpl.this.emitOnCloseHandler(renderingProcessor, Target.from(location)));
                }
                return node;
            }

            @Override
            public void manageNodeRenderers(NodeRendererRegistry registry)
            {
            }

            @Override
            public void manageEventHandler(EventHandlerRegistrationSupport eventHandlerRegistrationSupport)
            {
                if (ModalImpl.this.eventHandler != null)
                {
                    eventHandlerRegistrationSupport.register(ModalImpl.this.eventHandler);
                }
            }

            @Override
            public Stream<ParentLocationAndComponent> getSubComponents(Location parentLocation)
            {
                return Stream.of(ModalImpl.this.content, ModalImpl.this.footer)
                             .filter(Objects::nonNull)
                             .map(component -> ParentLocationAndComponent.of(parentLocation, component));
            }

        };
    }

    @Override
    public UIComponentProvider<Modal> asTemplateProvider()
    {
        return () -> new ModalImpl(this.context, this.title, this.content, this.footer, this.visible, this.size, this.centered, this.fullscreen,
                                   this.eventHandler);
    }

    /**
     * plan-78 Cliff C1-A: obtains the {@code onClose} node-DTO {@link Handler} through the
     * {@link RenderingProcessor}'s {@link HandlerEmitter} instead of constructing
     * {@code new ServerHandler(target)} directly - the emitter registers the handler AND returns the node
     * DTO in one call. Null-tolerant: a raw Mockito {@code mock(RenderingProcessor.class)} returns
     * {@code null} for {@link RenderingProcessor#handlers()} (Mockito stubs default methods too, unlike a
     * hand-rolled anonymous subclass), so this falls back to the pre-Slice-2 behavior of building the
     * {@link ServerHandler} directly - keeping the existing {@code *ImplTest} suite green without requiring
     * every test to stub a real {@link HandlerEmitter}.
     *
     * @param renderingProcessor
     * @param target
     * @return
     */
    private Handler emitOnCloseHandler(RenderingProcessor renderingProcessor, Target target)
    {
        HandlerEmitter handlerEmitter = renderingProcessor != null ? renderingProcessor.handlers() : null;
        return handlerEmitter != null ? handlerEmitter.emitEventHandler(target, this.eventHandler) : new ServerHandler(target);
    }
}
