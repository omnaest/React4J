package org.omnaest.react4j.component.section.internal.renderer;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.section.internal.renderer.node.SectionNode;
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
import org.omnaest.utils.MapperUtils;
import org.omnaest.utils.functional.Provider;
import org.omnaest.utils.template.TemplateUtils;
import org.omnaest.utils.template.TemplateUtils.PreparableTemplateProcessor;

import lombok.RequiredArgsConstructor;

/**
 * Renders a {@link Section} to its {@link SectionNode} and, statically, to the markup the client component {@code Section.tsx} also produces (the element
 * order and the classes are the contract between the two renderers).
 * <p>
 * <b>The level comes from the location.</b> The location a renderer is given is the location of its parent plus the id of the component
 * ({@code LocationSupport#createLocation}), so it names every ancestor, and a section always uses {@link #SEGMENT} as its id. The level is therefore the
 * number of {@link #SEGMENT} segments in the location of the section (its own included), however many other components lie between two sections.
 * {@link #levelOf} is the only place that counts, and {@link #headingIdOf} is the only place that derives the heading id from the same location, so the id
 * is unique per section.
 * <p>
 * Like the page, the section has two child lists, so each child is located under the segment of its own list first and its index second
 * ({@code actions/component0}, {@code content/component0}); {@link #render} and {@link #getSubComponents} derive every location through the same method.
 */
@RequiredArgsConstructor
public class SectionRenderer implements UIComponentRenderer
{
    /**
     * The id of every section, and so the segment of its location that marks it.
     */
    public static final String                 SEGMENT         = "section";

    private static final String                ACTIONS_SEGMENT = "actions";
    private static final String                CONTENT_SEGMENT = "content";
    private static final String                HEADING_PREFIX  = "react4j-section-heading-";

    private final LocalizedTextResolverService textResolver;
    private final I18nText                     title;
    private final I18nText                     subtitle;
    private final List<UIComponent<?>>         actions;
    private final List<UIComponent<?>>         content;
    private final Provider<String>             idProvider;

    /**
     * The level of a section: 1 plus the number of sections that enclose it. Counts the {@link #SEGMENT} segments of the location of the section itself;
     * never below 1, so a location that does not carry the own segment (a caller that renders a section by hand) still yields the outermost level.
     *
     * @param location
     *            the location the section is rendered at
     * @return
     */
    public static int levelOf(Location location)
    {
        long sections = Optional.ofNullable(location)
                                .map(Location::get)
                                .orElse(Collections.emptyList())
                                .stream()
                                .filter(SEGMENT::equals)
                                .count();
        return (int) Math.max(1, sections);
    }

    /**
     * The id of the heading element of the section at a location: every segment of the location, joined, with every character that is not valid in an id
     * token replaced. Never a fixed string, so two sections of one document never share it.
     *
     * @param location
     * @return
     */
    public static String headingIdOf(Location location)
    {
        return HEADING_PREFIX + Optional.ofNullable(location)
                                        .map(Location::get)
                                        .orElse(Collections.emptyList())
                                        .stream()
                                        .map(segment -> segment.replaceAll("[^A-Za-z0-9_]", "_"))
                                        .collect(Collectors.joining("-"));
    }

    @Override
    public Location getLocation(LocationSupport locationSupport)
    {
        return locationSupport.createLocation(this.idProvider.get());
    }

    @Override
    public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> data)
    {
        return new SectionNode().setLevel(levelOf(location))
                                .setHeadingId(this.title == null ? null : headingIdOf(location))
                                .setTitle(this.resolve(this.title, location))
                                .setSubtitle(this.resolve(this.subtitle, location))
                                .setActions(this.actions.isEmpty() ? null : this.renderChildren(renderingProcessor, location, ACTIONS_SEGMENT, this.actions))
                                .setContent(this.renderChildren(renderingProcessor, location, CONTENT_SEGMENT, this.content));
    }

    private I18nTextValue resolve(I18nText text, Location location)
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
        registry.register(SectionNode.class, NodeRenderType.HTML, new NodeRenderer<SectionNode>() {
            @Override
            public String render(SectionNode node, NodeRenderingProcessor nodeRenderingProcessor)
            {
                List<String> actions = this.renderAll(node.getActions(), nodeRenderingProcessor);
                List<String> content = this.renderAll(node.getContent(), nodeRenderingProcessor);
                boolean hasActions = !actions.isEmpty();
                boolean hasHeader = node.getTitle() != null || node.getSubtitle() != null || hasActions;

                PreparableTemplateProcessor template = TemplateUtils.builder()
                                                                    .useTemplateClassResource(this.getClass(), "/render/templates/html/section.html")
                                                                    .add("level", String.valueOf(node.getLevel()))
                                                                    .add("hasHeader", hasHeader)
                                                                    .add("hasActions", hasActions)
                                                                    .add("actions", actions)
                                                                    .add("content", content);
                // the keys stay absent without the value, so that the template emits the element or attribute only when there is one
                if (node.getTitle() != null)
                {
                    template.add("title", nodeRenderingProcessor.render(node.getTitle()));
                }
                if (node.getSubtitle() != null)
                {
                    template.add("subtitle", nodeRenderingProcessor.render(node.getSubtitle()));
                }
                if (node.getHeadingId() != null)
                {
                    template.add("headingId", node.getHeadingId());
                }
                return template.build()
                               .get();
            }

            private List<String> renderAll(List<Node> nodes, NodeRenderingProcessor nodeRenderingProcessor)
            {
                return Optional.ofNullable(nodes)
                               .orElse(Collections.emptyList())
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
        // the section itself has no handler, its children register theirs
    }
}
