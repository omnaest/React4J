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

import org.apache.commons.text.StringEscapeUtils;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.StreamingText;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.components.LocationSupport;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.rendering.node.NodeRendererRegistry;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.nodes.StreamingTextNode;

public class StreamingTextImpl extends AbstractUIComponent<StreamingText> implements StreamingText
{
    private String name;
    private String text = "";

    public StreamingTextImpl(ComponentContext context)
    {
        super(context);
    }

    private StreamingTextImpl(ComponentContext context, String name, String text)
    {
        super(context);
        this.name = name;
        this.text = text;
    }

    @Override
    public StreamingText withName(String name)
    {
        this.name = name;
        return this;
    }

    @Override
    public StreamingText withText(String initialText)
    {
        this.text = Optional.ofNullable(initialText)
                            .orElse("");
        return this;
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new UIComponentRenderer() {
            @Override
            public Location getLocation(LocationSupport locationSupport)
            {
                return locationSupport.createLocation(StreamingTextImpl.this.getId());
            }

            @Override
            public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> data)
            {
                String name = ServerPushRequirement.requireEnabledAndNamed(StreamingTextImpl.this.context, StreamingText.class.getSimpleName(),
                                                                           StreamingTextImpl.this.name);
                return new StreamingTextNode().setName(name)
                                              .setText(StreamingTextImpl.this.text);
            }

            @Override
            public void manageNodeRenderers(NodeRendererRegistry registry)
            {
                // the initial text as escaped text; streaming needs the interactive client
                registry.register(StreamingTextNode.class, NodeRenderType.HTML,
                                  (node, nodeRenderingProcessor) -> "<span>" + StringEscapeUtils.escapeHtml4(Optional.ofNullable(node.getText())
                                                                                                                     .orElse(""))
                                                                    + "</span>");
            }

            @Override
            public void manageEventHandler(EventHandlerRegistrationSupport eventHandlerRegistrationSupport)
            {
            }

            @Override
            public Stream<ParentLocationAndComponent> getSubComponents(Location parentLocation)
            {
                return Stream.empty();
            }
        };
    }

    @Override
    public UIComponentProvider<StreamingText> asTemplateProvider()
    {
        return () -> new StreamingTextImpl(this.context, this.name, this.text);
    }

}
