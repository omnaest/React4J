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

import java.util.Optional;
import java.util.stream.Stream;

import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.PushRerenderingContainer;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.raw.Target;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.components.LocationSupport;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.rendering.node.NodeRendererRegistry;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.nodes.PushRerenderingContainerNode;

/**
 * Built on {@link IntervalRerenderingContainerImpl}: registers as a rerendering node, so the client re-fetches the content through the existing
 * {@code POST ui {target}} path; only the trigger differs (a pushed {@code rerender(name)} instead of a timer).
 */
public class PushRerenderingContainerImpl extends AbstractUIComponentWithSubComponents<PushRerenderingContainer> implements PushRerenderingContainer
{
    private String                 name;
    private UIComponentProvider<?> content;

    public PushRerenderingContainerImpl(ComponentContext context)
    {
        super(context);
    }

    private PushRerenderingContainerImpl(ComponentContext context, String name, UIComponentProvider<?> content)
    {
        super(context);
        this.name = name;
        this.content = content;
    }

    @Override
    public PushRerenderingContainer withName(String name)
    {
        this.name = name;
        return this;
    }

    @Override
    public PushRerenderingContainer withRefreshedContent(UIComponentProvider<?> uiComponentProvider)
    {
        this.content = uiComponentProvider;
        return this;
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new UIComponentRenderer() {
            @Override
            public Location getLocation(LocationSupport locationSupport)
            {
                return locationSupport.createLocation(PushRerenderingContainerImpl.this.getId());
            }

            @Override
            public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> data)
            {
                String name = ServerPushRequirement.requireEnabledAndNamed(PushRerenderingContainerImpl.this.context,
                                                                           PushRerenderingContainer.class.getSimpleName(),
                                                                           PushRerenderingContainerImpl.this.name);
                return new PushRerenderingContainerNode().setName(name)
                                                         .setContent(Optional.ofNullable(PushRerenderingContainerImpl.this.content)
                                                                             .map(UIComponentProvider::get)
                                                                             .map(content -> renderingProcessor.process(content, location))
                                                                             .orElse(null))
                                                         .setTarget(Target.from(location));
            }

            @Override
            public void manageEventHandler(EventHandlerRegistrationSupport eventHandlerRegistrationSupport)
            {
                eventHandlerRegistrationSupport.registerAsRerenderingNode();
            }

            @Override
            public void manageNodeRenderers(NodeRendererRegistry registry)
            {
                // the content as rendered now; no element of its own, so no class name
                registry.register(PushRerenderingContainerNode.class, NodeRenderType.HTML,
                                  (node, nodeRenderingProcessor) -> Optional.ofNullable(node.getContent())
                                                                            .map(nodeRenderingProcessor::render)
                                                                            .orElse(""));
            }

            @Override
            public Stream<ParentLocationAndComponent> getSubComponents(Location parentLocation)
            {
                return Optional.ofNullable(PushRerenderingContainerImpl.this.content)
                               .map(UIComponentProvider::get)
                               .map(content -> Stream.of(ParentLocationAndComponent.of(parentLocation, content)))
                               .orElse(Stream.empty());
            }

            // as IntervalRerenderingContainerImpl: the content is Data-independent, so the inherited
            // getSubComponents(Location, Optional<Data>) default returns the identical subtree.
        };
    }

    @Override
    public UIComponentProvider<PushRerenderingContainer> asTemplateProvider()
    {
        return () -> new PushRerenderingContainerImpl(this.context, this.name, this.content);
    }

}
