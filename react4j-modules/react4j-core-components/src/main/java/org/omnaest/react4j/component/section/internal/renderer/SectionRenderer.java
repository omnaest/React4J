package org.omnaest.react4j.component.section.internal.renderer;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.section.internal.SectionStructureRules;
import org.omnaest.react4j.component.section.internal.renderer.node.SectionNode;
import org.omnaest.react4j.component.section.lint.SectionLintRule;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import lombok.RequiredArgsConstructor;

/**
 * Renders a {@link Section} to its {@link SectionNode} and, statically, to the markup the client component {@code Section.tsx} also produces (the element
 * order and the classes are the contract between the two renderers).
 * <p>
 * <b>The level comes from the location.</b> The location a renderer is given is the location of its parent plus the id of the component
 * ({@code LocationSupport#createLocation}), so it names every ancestor, and a section always uses {@link #SEGMENT} as its id. The level is therefore the
 * number of {@link #SEGMENT} segments in the location of the section (its own included), however many other components lie between two sections. The
 * level and the role select the look through {@link Look#of}, the one total mapping from (level, role) to markup (nesting deeper than level 3 clamps to the level 3 look).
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
    public static final String   SEGMENT         = "section";

    private static final String  ACTIONS_SEGMENT = "actions";
    private static final String  CONTENT_SEGMENT = "content";
    private static final String  HEADING_PREFIX  = "react4j-section-heading-";

    /**
     * The segment {@code ChildLocationSupport#indexedChildLocation} gives a child: {@code component} and its index
     */
    private static final Pattern INDEXED_CHILD   = Pattern.compile("component(\\d+)");

    private static final Logger  LOG             = LoggerFactory.getLogger(SectionRenderer.class);

    /**
     * What a section looks like: the ONE total mapping from (level, role) to markup of the static renderer ({@code Section.tsx} holds the same table, and both
     * are pinned). Everything the look consists of is a field here, so the template contains no level or role logic and no combination is a special case in it.
     * <p>
     * <b>Levels.</b> Three level looks exist, one per information level (see the table of plan-372 section 17); {@link #of} clamps every level above the last
     * to it, so a section nested deeper than level 3 renders the level 3 look with the level 3 heading, and no level has no look. The heading element is the
     * outline level (h2, h3, h4: a real outline), while its size comes from the utility class (Bootstrap's {@code fs-N}) or, on the Tabler sheet, from the
     * hook class {@code react4j-section-title-level-N} (Tabler redefines the {@code fs-N} scale; {@code react4j-tabler.scss}).
     * <p>
     * <b>Roles</b> (plan-372 K10c) modify the level look and never replace the element it stands on, so the root element stays the level's own:
     * <ul>
     * <li>GROUP and DETAIL: the level look as it is (DETAIL only marks the root);</li>
     * <li>SUMMARY: the content flows as a grid of tiles ({@code row row-cols-2 row-cols-md-4 g-3}, each child in a {@code col}); at level 1 there is no outer
     * surface and no body padding, so the tiles line up with the sections around it;</li>
     * <li>ASIDE: the content is muted and small;</li>
     * <li>WARNING and NOTE: the boundary of the level is replaced by an {@code alert} and the title becomes one bold lead sentence in a {@code p}, which
     * labels the root; it must not carry {@code react4j-section-title}, whose Tabler hook sizes it as a heading.</li>
     * </ul>
     * Every role but GROUP adds {@code data-role} to the root.
     */
    public static final class Look
    {
        /**
         * Level 1: the card.
         */
        private static final Look     CARD         = new Look("section", false, "react4j-section card", "react4j-section-body card-body p-3 p-md-4", "mb-3", "gap-3", "h2",
                                                              "react4j-section-title fs-5 fw-semibold m-0 p-0");

        /**
         * Level 2: the panel, an inset surface (no second border inside the border of the card above).
         */
        private static final Look     PANEL        = new Look("section", false, "react4j-section bg-body-tertiary rounded", "react4j-section-body p-3", "mb-2", "gap-2", "h3",
                                                              "react4j-section-title react4j-section-title-level-2 fs-6 fw-semibold m-0 p-0");

        /**
         * Level 3 and deeper: the detail group, a rule on the start side.
         */
        private static final Look     DETAIL_GROUP = new Look("div", true, "react4j-section border-start border-2 ps-3", "react4j-section-body", "mb-1", "gap-1", "h4",
                                                              "react4j-section-title react4j-section-title-level-3 fs-6 text-body-secondary m-0 p-0");

        private static final Look[]   LEVEL_LOOKS  = {CARD, PANEL, DETAIL_GROUP};

        /**
         * every (role, level) pair, derived once, so that the same pair is always the same look
         */
        private static final Look[][] LOOKS        = allLooks();

        final String                  element;
        final boolean                 group;
        final String                  rootClasses;
        final String                  bodyClasses;
        final String                  headerSpacing;
        final String                  contentGap;
        final String                  headingElement;
        final String                  headingClasses;
        final String                  contentClasses;
        final String                  itemClasses;
        /**
         * The value of {@code data-role} of the root, or null for the role GROUP (no attribute)
         */
        final String                  dataRole;

        private Look(String element, boolean group, String rootClasses, String bodyClasses, String headerSpacing, String contentGap, String headingElement, String headingClasses)
        {
            this(element, group, rootClasses, bodyClasses, headerSpacing, contentGap, headingElement, headingClasses, "react4j-section-content vstack " + contentGap,
                 "react4j-section-item", null);
        }

        private Look(String element, boolean group, String rootClasses, String bodyClasses, String headerSpacing, String contentGap, String headingElement, String headingClasses, String contentClasses, String itemClasses, String dataRole)
        {
            this.element = element;
            this.group = group;
            this.rootClasses = rootClasses;
            this.bodyClasses = bodyClasses;
            this.headerSpacing = headerSpacing;
            this.contentGap = contentGap;
            this.headingElement = headingElement;
            this.headingClasses = headingClasses;
            this.contentClasses = contentClasses;
            this.itemClasses = itemClasses;
            this.dataRole = dataRole;
        }

        /**
         * The look of a section: the look of its level (level 1 and below the card, level 2 the panel, level 3 and every deeper level the detail group)
         * modified by its role. Total over every level and every role; a {@code null} role is {@link Section.Role#GROUP}.
         *
         * @param level
         * @param role
         * @return
         */
        public static Look of(int level, Section.Role role)
        {
            int levelIndex = Math.min(Math.max(level, 1), LEVEL_LOOKS.length) - 1;
            return LOOKS[(role == null ? Section.Role.GROUP : role).ordinal()][levelIndex];
        }

        private static Look[][] allLooks()
        {
            Look[][] looks = new Look[Section.Role.values().length][LEVEL_LOOKS.length];
            for (Section.Role role : Section.Role.values())
            {
                for (int levelIndex = 0; levelIndex < LEVEL_LOOKS.length; levelIndex++)
                {
                    looks[role.ordinal()][levelIndex] = derive(LEVEL_LOOKS[levelIndex], role);
                }
            }
            return looks;
        }

        /**
         * The one place a role is mapped; the switch is exhaustive over the enum, so a new role does not compile until it has a look here.
         */
        private static Look derive(Look base, Section.Role role)
        {
            String dataRole = role.name()
                                  .toLowerCase(Locale.ROOT);
            return switch (role)
            {
                case GROUP -> base;
                case DETAIL -> base.with(base.rootClasses, base.bodyClasses, base.contentClasses, base.itemClasses, base.headingElement, base.headingClasses, dataRole);
                case ASIDE -> base.with(base.rootClasses, base.bodyClasses, base.contentClasses + " text-body-secondary small", base.itemClasses, base.headingElement,
                                        base.headingClasses, dataRole);
                case SUMMARY -> base.summary(dataRole);
                case WARNING -> base.callout("alert-warning", dataRole);
                case NOTE -> base.callout("alert-info", dataRole);
            };
        }
        /**
         * The classes only the LAST item of the content adds (plan-372 K9 fix round 3, the same rule as {@code lastSummaryItemClass} in {@code Section.tsx}). A summary
         * strip shows two tiles per line on a phone, so an odd number of tiles leaves the last one alone in a half-width slot: it gets {@code col-12}, a full-width
         * tile on a phone, which the wider grid ({@code row-cols-md-4}, defined after it in Bootstrap's sheet) overrides again, so desktop and every even count are
         * unchanged. Empty for every other role and for an even count.
         *
         * @param itemCount
         *            the number of content items of the section
         * @return the classes to append to the item classes of the last item, with a leading space, or the empty string
         */
        String lastItemExtraClasses(int itemCount)
        {
            return "summary".equals(this.dataRole) && itemCount % 2 == 1 ? " col-12" : "";
        }

        /**
         * The tiles flow in a grid. At level 1 there is no outer surface and no body padding: the tiles are the surfaces and must line up with the sections around.
         */
        private Look summary(String dataRole)
        {
            boolean card = this == CARD;
            return this.with(card ? "react4j-section" : this.rootClasses, card ? "react4j-section-body" : this.bodyClasses,
                             "react4j-section-content row row-cols-2 row-cols-md-4 g-3", "col react4j-section-item", this.headingElement, this.headingClasses, dataRole);
        }

        /**
         * The boundary of the level is replaced by an alert (which brings its own padding), the content keeps the gap of the level, and the title is one bold
         * lead sentence in a {@code p}.
         */
        private Look callout(String alertClass, String dataRole)
        {
            return this.with("react4j-section alert " + alertClass + " mb-0", "react4j-section-body", this.contentClasses, this.itemClasses, "p",
                             "react4j-section-lead fw-bold m-0", dataRole);
        }

        private Look with(String rootClasses, String bodyClasses, String contentClasses, String itemClasses, String headingElement, String headingClasses, String dataRole)
        {
            return new Look(this.element, this.group, rootClasses, bodyClasses, this.headerSpacing, this.contentGap, headingElement, headingClasses, contentClasses,
                            itemClasses, dataRole);
        }
    }
    private final LocalizedTextResolverService textResolver;
    private final I18nText                     title;
    private final I18nText                     subtitle;
    private final Section.Role                 role;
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
        int level = levelOf(location);
        SectionNode node = new SectionNode().setLevel(level)
                                            .setRole(this.role == null || this.role == Section.Role.GROUP ? null : this.role.name())
                                            .setHeadingId(this.title == null ? null : headingIdOf(location))
                                            .setTitle(this.resolve(this.title, location))
                                            .setSubtitle(this.resolve(this.subtitle, location))
                                            .setActions(this.actions.isEmpty() ? null
                                                    : this.renderChildren(renderingProcessor, location, ACTIONS_SEGMENT, this.actions))
                                            .setContent(this.renderChildren(renderingProcessor, location, CONTENT_SEGMENT, this.content));
        this.warnAboutStructure(location, level, node.getContent());
        return node;
    }

    /**
     * The render-time half of the structure lint (plan-372 K10d): logs one WARN per finding, once per JVM and location (see {@link SectionStructureWarnings}).
     * It reads the level it was given, its own position (from its location) and the types of the nodes it rendered, and asks the predicates of
     * {@link SectionStructureRules}, the ones the test helper {@code SectionStructureLint} asks of the JSON. Advisory: it never throws and it does not touch the
     * node, so the output is the one the section has without the lint.
     */
    private void warnAboutStructure(Location location, int level, List<Node> renderedContent)
    {
        try
        {
            if (SectionStructureRules.isDeeperThanLevel3(level))
            {
                SectionStructureWarnings.warnOnce(SectionLintRule.DEEPER_THAN_LEVEL_3, location);
            }
            if (SectionStructureRules.isSummaryNotFirst(this.role == null ? null : this.role.name(), indexInParentContent(location)))
            {
                SectionStructureWarnings.warnOnce(SectionLintRule.SUMMARY_NOT_FIRST, location);
            }
            for (int index = 0; index < renderedContent.size(); index++)
            {
                Node child = renderedContent.get(index);
                if (child != null && SectionStructureRules.isCardInSection(child.getType()))
                {
                    SectionStructureWarnings.warnOnce(SectionLintRule.CARD_IN_SECTION, childLocation(location, CONTENT_SEGMENT, index));
                }
            }
        }
        catch (RuntimeException e)
        {
            // the lint is advisory: whatever goes wrong in it must never fail a render
            LOG.debug("the section structure lint failed and was skipped", e);
        }
    }

    /**
     * The position of the section in the {@code content} list of its parent, read from its location: the segments before its own are the pair
     * {@code content} / {@code component<N>}. Only a page and a section locate their children under {@code content}, so the pair identifies a block of a page
     * or a section; a section anywhere else (an {@code actions} list, a card, no pair at all) has no position, and so is never "not first".
     */
    static int indexInParentContent(Location location)
    {
        List<String> segments = Optional.ofNullable(location)
                                        .map(Location::get)
                                        .orElse(Collections.emptyList());
        int size = segments.size();
        if (size >= 3 && SEGMENT.equals(segments.get(size - 1)) && CONTENT_SEGMENT.equals(segments.get(size - 3)))
        {
            Matcher matcher = INDEXED_CHILD.matcher(segments.get(size - 2));
            if (matcher.matches())
            {
                return Integer.parseInt(matcher.group(1));
            }
        }
        return SectionStructureRules.NO_CONTENT_INDEX;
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
                Look look = Look.of(node.getLevel(), node.getRole() == null ? null : Section.Role.valueOf(node.getRole()));

                PreparableTemplateProcessor template = TemplateUtils.builder()
                                                                    .useTemplateClassResource(this.getClass(), "/render/templates/html/section.html")
                                                                    .add("level", String.valueOf(node.getLevel()))
                                                                    .add("element", look.element)
                                                                    .add("group", look.group)
                                                                    .add("rootClasses", look.rootClasses)
                                                                    .add("bodyClasses", look.bodyClasses)
                                                                    .add("headerSpacing", look.headerSpacing)
                                                                    .add("contentGap", look.contentGap)
                                                                    .add("contentClasses", look.contentClasses)
                                                                    .add("itemClasses", look.itemClasses)
                                                                    .add("lastItemExtraClasses", look.lastItemExtraClasses(content.size()))
                                                                    .add("headingElement", look.headingElement)
                                                                    .add("headingClasses", look.headingClasses)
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
                if (look.dataRole != null)
                {
                    template.add("dataRole", look.dataRole);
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
