package org.omnaest.react4j.component.emptystate.internal.renderer;

import java.util.Optional;
import java.util.stream.Stream;

import org.omnaest.react4j.component.emptystate.internal.renderer.node.EmptyStateNode;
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
import org.omnaest.react4j.service.internal.component.IconMarkup;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;
import org.omnaest.utils.functional.Provider;
import org.omnaest.utils.template.TemplateUtils;
import org.omnaest.utils.template.TemplateUtils.PreparableTemplateProcessor;

import lombok.RequiredArgsConstructor;

/**
 * Renders an {@link org.omnaest.react4j.component.emptystate.EmptyState} to its {@link EmptyStateNode} and, statically, to the markup the client component
 * {@code EmptyState.tsx} also produces (the element order and the classes are the contract between the two renderers).
 * <p>
 * The action is the one child. It is located under {@code action/component0} (a segment of its own, like the child lists of {@code Page} and {@code Section}),
 * and {@link #render} and {@link #getSubComponents} derive that location through the same method, so the event handler of the action routes.
 */
@RequiredArgsConstructor
public class EmptyStateRenderer implements UIComponentRenderer
{
    private static final String                ACTION_SEGMENT = "action";

    /**
     * The class of the glyph: a hook only, which the client's {@code renderIconElement} writes as its extra class
     */
    public static final String                 GLYPH_CLASS    = "react4j-empty-state-glyph";

    private final LocalizedTextResolverService textResolver;
    private final String                       iconKey;
    private final I18nText                     title;
    private final I18nText                     text;
    private final UIComponent<?>               action;
    private final Provider<String>             idProvider;

    @Override
    public Location getLocation(LocationSupport locationSupport)
    {
        return locationSupport.createLocation(this.idProvider.get());
    }

    @Override
    public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> data)
    {
        return new EmptyStateNode().setIcon(this.iconKey)
                                   .setTitle(this.resolve(this.title, location))
                                   .setText(this.resolve(this.text, location))
                                   .setAction(this.action == null ? null : renderingProcessor.process(this.action, actionLocation(location)));
    }

    private static Location actionLocation(Location parentLocation)
    {
        return ChildLocationSupport.indexedChildLocation(Optional.ofNullable(parentLocation)
                                                                 .map(location -> location.and(ACTION_SEGMENT))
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
        registry.register(EmptyStateNode.class, NodeRenderType.HTML, new NodeRenderer<EmptyStateNode>() {
            @Override
            public String render(EmptyStateNode node, NodeRenderingProcessor nodeRenderingProcessor)
            {
                PreparableTemplateProcessor template = TemplateUtils.builder()
                                                                    .useTemplateClassResource(this.getClass(), "/render/templates/html/empty_state.html");
                // the keys stay absent without the value, so that the template emits the element only when there is one
                if (node.getIcon() != null)
                {
                    template.add("icon", IconMarkup.decorated(node.getIcon(), GLYPH_CLASS));
                }
                if (node.getTitle() != null)
                {
                    template.add("title", nodeRenderingProcessor.render(node.getTitle()));
                }
                if (node.getText() != null)
                {
                    template.add("text", nodeRenderingProcessor.render(node.getText()));
                }
                if (node.getAction() != null)
                {
                    template.add("action", nodeRenderingProcessor.render(node.getAction()));
                }
                return template.build()
                               .get();
            }
        });
    }

    @Override
    public Stream<ParentLocationAndComponent> getSubComponents(Location parentLocation)
    {
        return this.action == null ? Stream.empty() : Stream.of(ParentLocationAndComponent.of(actionLocation(parentLocation), this.action));
    }

    @Override
    public void manageEventHandler(EventHandlerRegistrationSupport eventHandlerRegistrationSupport)
    {
        // the empty state itself has no handler, its action registers its own
    }
}
