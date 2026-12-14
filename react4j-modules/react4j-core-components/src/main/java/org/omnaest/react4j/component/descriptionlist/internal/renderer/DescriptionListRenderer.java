package org.omnaest.react4j.component.descriptionlist.internal.renderer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.omnaest.react4j.component.descriptionlist.internal.renderer.node.DescriptionListNode;
import org.omnaest.react4j.component.descriptionlist.internal.renderer.node.DescriptionListNode.ItemNode;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.components.LocationSupport;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.rendering.node.NodeRenderer;
import org.omnaest.react4j.domain.rendering.node.NodeRendererRegistry;
import org.omnaest.react4j.domain.rendering.node.NodeRenderingProcessor;
import org.omnaest.react4j.service.internal.component.ChildLocationSupport;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;
import org.omnaest.utils.functional.Provider;
import org.omnaest.utils.template.TemplateUtils;

import lombok.RequiredArgsConstructor;

/**
 * Renders a {@link org.omnaest.react4j.component.descriptionlist.DescriptionList} to its {@link DescriptionListNode} and, statically, to the markup the
 * client component {@code DescriptionList.tsx} also produces (the element order and the classes are the contract between the two renderers).
 * <p>
 * The description component of an item is its one child. It is located under {@code item<N>/component0} (a segment per item, like the child lists of
 * {@code Page} and {@code Section}), and {@link #render} and {@link #getSubComponents} derive that location through the same method, so the event handler
 * of a component in a description routes.
 */
@RequiredArgsConstructor
public class DescriptionListRenderer implements UIComponentRenderer
{
    private static final String                ITEM_SEGMENT = "item";

    /**
     * One pair as the caller stated it: the term, and either a text or a component as description, or neither.
     */
    public static final class Item
    {
        private final I18nText         term;
        private final I18nText         description;
        private final UIComponent<?>   component;

        public Item(I18nText term, I18nText description, UIComponent<?> component)
        {
            this.term = term;
            this.description = description;
            this.component = component;
        }
    }

    private final LocalizedTextResolverService textResolver;
    private final List<Item>                   items;
    private final Provider<String>             idProvider;

    @Override
    public Location getLocation(LocationSupport locationSupport)
    {
        return locationSupport.createLocation(this.idProvider.get());
    }

    @Override
    public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> data)
    {
        List<ItemNode> itemNodes = new ArrayList<>();
        for (int index = 0; index < this.items.size(); index++)
        {
            Item item = this.items.get(index);
            itemNodes.add(new ItemNode().setTerm(this.resolve(item.term, location))
                                        .setDescription(this.resolve(item.description, location))
                                        .setContent(item.component == null ? null : renderingProcessor.process(item.component, componentLocation(location, index))));
        }
        return new DescriptionListNode().setItems(itemNodes);
    }

    private static Location componentLocation(Location parentLocation, int itemIndex)
    {
        return ChildLocationSupport.indexedChildLocation(Optional.ofNullable(parentLocation)
                                                                 .map(location -> location.and(ITEM_SEGMENT + itemIndex))
                                                                 .orElse(null),
                                                         0);
    }

    private I18nTextValue resolve(I18nText text, Location location)
    {
        return text == null ? null : this.textResolver.apply(text, location);
    }

    @Override
    public void manageNodeRenderers(NodeRendererRegistry registry)
    {
        registry.register(DescriptionListNode.class, NodeRenderType.HTML, new NodeRenderer<DescriptionListNode>() {
            @Override
            public String render(DescriptionListNode node, NodeRenderingProcessor nodeRenderingProcessor)
            {
                List<Map<String, String>> items = new ArrayList<>();
                for (ItemNode item : node.getItems())
                {
                    Map<String, String> values = new HashMap<>();
                    values.put("term", nodeRenderingProcessor.render(item.getTerm()));
                    // the description stays empty (not absent) when the item has none: the dd element is always there
                    String description = item.getContent() != null ? nodeRenderingProcessor.render(item.getContent())
                            : item.getDescription() != null ? nodeRenderingProcessor.render(item.getDescription()) : "";
                    values.put("description", description == null ? "" : description);
                    items.add(values);
                }
                return TemplateUtils.builder()
                                    .useTemplateClassResource(this.getClass(), "/render/templates/html/description_list.html")
                                    .add("items", items)
                                    .build()
                                    .get();
            }
        });
    }

    @Override
    public Stream<ParentLocationAndComponent> getSubComponents(Location parentLocation)
    {
        return IntStream.range(0, this.items.size())
                        .filter(index -> this.items.get(index).component != null)
                        .mapToObj(index -> ParentLocationAndComponent.of(componentLocation(parentLocation, index), this.items.get(index).component));
    }

    @Override
    public void manageEventHandler(EventHandlerRegistrationSupport eventHandlerRegistrationSupport)
    {
        // the list itself has no handler, the components in its descriptions register their own
    }
}
