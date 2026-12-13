package org.omnaest.react4j.component.page.internal.renderer;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.page.internal.renderer.node.PageNode;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.i18n.I18nText;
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
import org.omnaest.utils.MapperUtils;
import org.omnaest.utils.functional.Provider;
import org.omnaest.utils.template.TemplateUtils;
import org.omnaest.utils.template.TemplateUtils.PreparableTemplateProcessor;

import lombok.RequiredArgsConstructor;

/**
 * Renders a {@link Page} to its {@link PageNode} and, statically, to the markup the client component {@code Page.tsx} also produces (plan-372 section 8: the
 * element order and the classes are the contract between the two renderers).
 * <p>
 * The page has two child lists, so each child is located under the segment of its own list first and its index second ({@code actions/component0},
 * {@code content/component0}): one shared index would give the first action and the first content block the same location, and an event of one would be
 * routed to the other. {@link #render} and {@link #getSubComponents} derive every location through the same method.
 */
@RequiredArgsConstructor
public class PageRenderer implements UIComponentRenderer
{
    private static final String                ACTIONS_SEGMENT    = "actions";
    private static final String                CONTENT_SEGMENT    = "content";
    private static final String                WIDTH_CLASS_PREFIX = "react4j-page-width-";

    private final LocalizedTextResolverService textResolver;
    private final I18nText                     title;
    private final I18nText                     subtitle;
    private final Page.Width                   width;
    private final List<UIComponent<?>>         actions;
    private final List<UIComponent<?>>         content;
    private final Provider<String>             idProvider;

    /**
     * The class the page element carries for a width. Total over {@link Page.Width}: the token is the lower case member name, for every member, and this is
     * the only place that derives it. {@code null} is the {@link Page.Width#DEFAULT}.
     *
     * @param width
     * @return
     */
    public static String toWidthClass(Page.Width width)
    {
        return WIDTH_CLASS_PREFIX + Optional.ofNullable(width)
                                            .orElse(Page.Width.DEFAULT)
                                            .name()
                                            .toLowerCase();
    }

    @Override
    public Location getLocation(LocationSupport locationSupport)
    {
        return locationSupport.createLocation(this.idProvider.get());
    }

    @Override
    public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> data)
    {
        return new PageNode().setTitle(this.resolve(this.title, location))
                             .setSubtitle(this.resolve(this.subtitle, location))
                             .setWidth(this.width)
                             .setActions(this.actions.isEmpty() ? null
                                     : this.renderChildren(renderingProcessor, location, ACTIONS_SEGMENT, this.actions))
                             .setContent(this.renderChildren(renderingProcessor, location, CONTENT_SEGMENT, this.content));
    }

    private org.omnaest.react4j.domain.i18n.I18nTextValue resolve(I18nText text, Location location)
    {
        return text == null ? null : this.textResolver.apply(text, location);
    }

    private List<Node> renderChildren(RenderingProcessor renderingProcessor, Location location, String segment, List<UIComponent<?>> children)
    {
        return children.stream()
                       .map(MapperUtils.withIntCounter())
                       .map(componentAndIndex -> renderingProcessor.process(componentAndIndex.getFirst(),
                                                                            childLocation(location, segment, componentAndIndex.getSecond())))
                       .collect(Collectors.toList());
    }

    private static Location childLocation(Location parentLocation, String segment, int index)
    {
        return ChildLocationSupport.indexedChildLocation(Optional.ofNullable(parentLocation)
                                                                 .map(location -> location.and(segment))
                                                                 .orElse(null),
                                                         index);
    }

    @Override
    public void manageNodeRenderers(NodeRendererRegistry registry)
    {
        registry.register(PageNode.class, NodeRenderType.HTML, new NodeRenderer<PageNode>() {
            @Override
            public String render(PageNode node, NodeRenderingProcessor nodeRenderingProcessor)
            {
                List<String> actions = this.renderAll(node.getActions(), nodeRenderingProcessor);
                List<String> content = this.renderAll(node.getContent(), nodeRenderingProcessor);
                boolean hasActions = !actions.isEmpty();
                boolean hasHeader = node.getTitle() != null || node.getSubtitle() != null || hasActions;

                PreparableTemplateProcessor template = TemplateUtils.builder()
                                                                    .useTemplateClassResource(this.getClass(), "/render/templates/html/page.html")
                                                                    .add("widthClass", toWidthClass(node.getWidth()))
                                                                    .add("hasHeader", hasHeader)
                                                                    .add("hasActions", hasActions)
                                                                    .add("actions", actions)
                                                                    .add("content", content);
                // the keys stay absent without the text, so that the template emits the element only when there is one
                if (node.getTitle() != null)
                {
                    template.add("title", nodeRenderingProcessor.render(node.getTitle()));
                }
                if (node.getSubtitle() != null)
                {
                    template.add("subtitle", nodeRenderingProcessor.render(node.getSubtitle()));
                }
                return template.build()
                               .get();
            }

            private List<String> renderAll(List<Node> nodes, NodeRenderingProcessor nodeRenderingProcessor)
            {
                return Optional.ofNullable(nodes)
                               .orElse(java.util.Collections.emptyList())
                               .stream()
                               .map(nodeRenderingProcessor::render)
                               .collect(Collectors.toList());
            }
        });
    }

    @Override
    public Stream<ParentLocationAndComponent> getSubComponents(Location parentLocation)
    {
        return Stream.concat(this.subComponents(parentLocation, ACTIONS_SEGMENT, this.actions), this.subComponents(parentLocation, CONTENT_SEGMENT, this.content));
    }

    private Stream<ParentLocationAndComponent> subComponents(Location parentLocation, String segment, List<UIComponent<?>> children)
    {
        return children.stream()
                       .map(MapperUtils.withIntCounter())
                       .map(componentAndIndex -> ParentLocationAndComponent.of(childLocation(parentLocation, segment, componentAndIndex.getSecond()),
                                                                               componentAndIndex.getFirst()));
    }

    @Override
    public void manageEventHandler(EventHandlerRegistrationSupport eventHandlerRegistrationSupport)
    {
        // the page itself has no handler, its children register theirs
    }
}
