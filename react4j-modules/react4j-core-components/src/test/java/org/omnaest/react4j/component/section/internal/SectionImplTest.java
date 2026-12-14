package org.omnaest.react4j.component.section.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.page.internal.PageImpl;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.section.internal.renderer.SectionRenderer;
import org.omnaest.react4j.component.section.internal.renderer.node.SectionNode;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.i18n.UILocale;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.RenderableUIComponent;
import org.omnaest.react4j.domain.rendering.components.LocationSupport;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.service.internal.component.ComponentContext;
import org.omnaest.react4j.service.internal.component.CompositeImpl;
import org.omnaest.react4j.service.internal.nodes.TextNode;

/**
 * Algorithmic test of {@link SectionImpl} and of the level derivation of {@link SectionRenderer} (plan-372 K10a, AC0 and AC1). No Spring and no mock of
 * an internal collaborator: real components, and a recording {@link RenderingProcessor} that builds the location of each child exactly as the real
 * {@code RenderingProcessorImpl} does ({@code renderer.getLocation(createLocation)} below the parent location). The same derivation through the real
 * pipeline is {@code SectionLevelDerivationTest} in {@code react4j-core}.
 */
public class SectionImplTest
{
    private final UIComponentFactory            factory = mock(UIComponentFactory.class);
    private final ComponentContext              context = new ComponentContext(UILocale.of(java.util.Locale.ENGLISH),
                                                                               (text, location) -> new I18nTextValue(Map.of("DEFAULT", text.getDefaultText())),
                                                                               null, null, () -> this.factory, null);

    private final Map<UIComponent<?>, String>   labels  = new IdentityHashMap<>();
    private final Map<UIComponent<?>, Location> seen    = new IdentityHashMap<>();
    private final List<SectionNode>             nodes   = new ArrayList<>();

    private UIComponent<?> leaf(String label)
    {
        UIComponent<?> leaf = new CompositeImpl(this.context);
        this.labels.put(leaf, label);
        return leaf;
    }

    /**
     * Renders like the real pipeline: the location of a component is its parent location plus its own id, and sections and pages render their children
     * through this same processor.
     */
    private RenderingProcessor pipeline()
    {
        return new RenderingProcessor() {
            @Override
            public Node process(UIComponent<?> component, Location parentLocation, Optional<Data> data)
            {
                if (component instanceof org.omnaest.react4j.domain.rendering.RenderableUIComponent && this.isStructural(component))
                {
                    LocationSupport support = new LocationSupport() {
                        @Override
                        public Location getParentLocation()
                        {
                            return parentLocation;
                        }

                        @Override
                        public Location createLocation(String id)
                        {
                            return Location.of(parentLocation, id);
                        }
                    };
                    org.omnaest.react4j.domain.rendering.UIComponentRenderer renderer = ((RenderableUIComponent<?>) component).asRenderer();
                    Location location = renderer.getLocation(support);
                    SectionImplTest.this.seen.put(component, location);
                    Node node = renderer.render(this, location, data);
                    if (node instanceof SectionNode)
                    {
                        SectionImplTest.this.nodes.add((SectionNode) node);
                    }
                    return node;
                }
                SectionImplTest.this.seen.put(component, parentLocation);
                return new TextNode().setTexts(List.of(new I18nTextValue(Map.of("DEFAULT", SectionImplTest.this.labels.get(component)))));
            }

            private boolean isStructural(UIComponent<?> component)
            {
                return component instanceof SectionImpl || component instanceof PageImpl || component instanceof CompositeImpl && !SectionImplTest.this.labels.containsKey(component);
            }
        };
    }

    private SectionNode render(SectionImpl section)
    {
        return (SectionNode) this.pipeline()
                                 .process(section, Location.empty(), Optional.empty());
    }

    private SectionImpl section()
    {
        return new SectionImpl(this.context);
    }

    @Test
    public void testASectionOutsideAnyPageIsLevelOne()
    {
        SectionNode node = this.render(this.section());

        assertEquals(1, node.getLevel());
    }

    @Test
    public void testASectionDirectlyInAPageIsLevelOne()
    {
        PageImpl page = new PageImpl(this.context);
        when(this.factory.newSection()).thenAnswer(invocation -> this.section());
        page.addSection(section -> section.withTitle("t"));

        this.pipeline()
            .process(page, Location.empty(), Optional.empty());

        assertEquals(1, this.nodes.size());
        assertEquals(1, this.nodes.get(0)
                                  .getLevel());
        assertEquals(List.of("pageimpl", "content", "component0", "section"), this.seen.values()
                                                                                       .stream()
                                                                                       .filter(location -> location.get()
                                                                                                                   .contains("section"))
                                                                                       .findFirst()
                                                                                       .get()
                                                                                       .get(),
                     "the location handed to a section names its ancestors, which is the premise the derivation stands on");
    }

    @Test
    public void testASectionInsideASectionIsLevelTwoAndTheOuterOneStaysLevelOne()
    {
        SectionImpl outer = this.section();
        SectionImpl inner = this.section();
        outer.addContent(inner);

        SectionNode outerNode = this.render(outer);

        assertEquals(1, outerNode.getLevel());
        assertEquals(2, ((SectionNode) outerNode.getContent()
                                                .get(0)).getLevel());
    }

    @Test
    public void testAnInterveningNonSectionContainerDoesNotCountOnlySectionsDo()
    {
        SectionImpl outer = this.section();
        SectionImpl inner = this.section();
        CompositeImpl composite = new CompositeImpl(this.context);
        composite.addComponent(inner);
        outer.addContent(composite);

        this.render(outer);

        assertEquals(List.of(1, 2), this.nodes.stream()
                                              .map(SectionNode::getLevel)
                                              .sorted()
                                              .toList());
        assertTrue(this.seen.get(inner)
                            .get()
                            .contains("component0"),
                   "the composite really sits between the two sections: " + this.seen.get(inner));
        long segmentsBetween = this.seen.get(inner)
                                        .get()
                                        .size();
        assertTrue(segmentsBetween > 4, "more segments than a direct child would have: " + this.seen.get(inner));
    }

    @Test
    public void testThreeNestedSectionsCountThree()
    {
        SectionImpl a = this.section();
        SectionImpl b = this.section();
        SectionImpl c = this.section();
        a.addContent(b);
        b.addContent(c);

        this.render(a);

        assertEquals(List.of(1, 2, 3), this.nodes.stream()
                                                 .map(SectionNode::getLevel)
                                                 .sorted()
                                                 .toList());
    }

    @Test
    public void testSiblingSectionsHaveDistinctHeadingIdsAndNestedOnesToo()
    {
        SectionImpl outer = this.section();
        outer.withTitle("outer");
        SectionImpl first = this.section();
        SectionImpl second = this.section();
        SectionImpl nested = this.section();
        first.withTitle("first");
        second.withTitle("second");
        nested.withTitle("nested");
        outer.addContent(first)
             .addContent(second);
        first.addContent(nested);

        this.render(outer);

        Set<String> ids = new HashSet<>();
        this.nodes.forEach(node -> ids.add(node.getHeadingId()));
        assertEquals(4, this.nodes.size());
        assertEquals(4, ids.size(), "one heading id per section, never a fixed string: " + ids);
        assertTrue(ids.stream()
                      .allMatch(id -> id.matches("[A-Za-z][A-Za-z0-9_-]*")),
                   "every id is a valid id token: " + ids);
    }

    @Test
    public void testAnUntitledSectionHasNoHeadingIdAndATitledOneHas()
    {
        SectionImpl titled = this.section();
        titled.withTitle("x");

        assertNull(this.render(this.section()).getHeadingId());
        assertEquals(SectionRenderer.headingIdOf(Location.of("section")), this.render(titled).getHeadingId());
    }

    @Test
    public void testNodeJsonCarriesTheContractFields()
    {
        SectionImpl section = this.section();
        section.withTitle("Title")
               .withSubtitle("Subtitle")
               .addAction(this.leaf("act"))
               .addContent(this.leaf("c1"))
               .addContent(this.leaf("c2"));

        SectionNode node = this.render(section);

        assertEquals("SECTION", node.getType());
        assertEquals(1, node.getLevel());
        assertEquals("Title", node.getTitle()
                                  .getLocaleToText().get("DEFAULT"));
        assertEquals("Subtitle", node.getSubtitle()
                                     .getLocaleToText().get("DEFAULT"));
        assertEquals(1, node.getActions()
                            .size());
        assertEquals(2, node.getContent()
                            .size());
    }

    @Test
    public void testAMinimalSectionHasNoActionsAndAnEmptyContentList()
    {
        SectionNode node = this.render(this.section());

        assertNull(node.getActions());
        assertNull(node.getTitle());
        assertNull(node.getSubtitle());
        assertEquals(List.of(), node.getContent());
    }

    @Test
    public void testANullTextUnsetsItAndANullComponentIsIgnored()
    {
        SectionImpl section = this.section();
        section.withTitle("t")
               .withSubtitle("s");
        section.withTitle(null)
               .withSubtitle(null)
               .addAction(null)
               .addContent(null);

        SectionNode node = this.render(section);

        assertNull(node.getTitle());
        assertNull(node.getSubtitle());
        assertNull(node.getActions());
        assertEquals(List.of(), node.getContent());
    }

    @Test
    public void testContentChildrenAreLocatedUnderTheirOwnListSegmentAndIndex()
    {
        SectionImpl section = this.section();
        UIComponent<?> action = this.leaf("a");
        UIComponent<?> content0 = this.leaf("c0");
        UIComponent<?> content1 = this.leaf("c1");
        section.addAction(action)
               .addContent(content0)
               .addContent(content1);

        this.render(section);

        assertEquals(List.of("section", "actions", "component0"), this.seen.get(action)
                                                                           .get()
                                                                           .subList(0, 3));
        assertEquals(List.of("section", "content", "component0"), this.seen.get(content0)
                                                                           .get()
                                                                           .subList(0, 3));
        assertEquals(List.of("section", "content", "component1"), this.seen.get(content1)
                                                                           .get()
                                                                           .subList(0, 3));
    }

    @Test
    public void testSubComponentsListActionsAndContentWithTheLocationsRenderUses()
    {
        SectionImpl section = this.section();
        UIComponent<?> action = this.leaf("a");
        UIComponent<?> content = this.leaf("c");
        section.addAction(action)
               .addContent(content);

        List<String> walked = new ArrayList<>();
        section.asRenderer()
               .getSubComponents(Location.of("section"))
               .forEach(entry -> walked.add(String.join("/", entry.getParentLocation()
                                                                  .get())));

        assertEquals(List.of("section/actions/component0", "section/content/component0"), walked);
    }

    @Test
    public void testTemplatingCopiesTheListsSoAnAddedComponentStaysOutOfTheOriginal()
    {
        SectionImpl original = this.section();
        original.withTitle("t")
                .addContent(this.leaf("one"));

        Section copy = original.asTemplateProvider()
                               .get();
        copy.addContent(this.leaf("two"))
            .addAction(this.leaf("act"));

        SectionNode originalNode = this.render(original);
        this.nodes.clear();
        SectionNode copyNode = this.render((SectionImpl) copy);
        assertEquals(1, originalNode.getContent()
                                    .size());
        assertNull(originalNode.getActions());
        assertEquals(2, copyNode.getContent()
                                .size());
        assertEquals("t", copyNode.getTitle()
                                  .getLocaleToText().get("DEFAULT"));
    }

    @Test
    public void testEverySectionHasTheSameIdSoTheRendererCanCountThem()
    {
        assertEquals(SectionRenderer.SEGMENT, this.section()
                                                  .getId());
        assertEquals(SectionRenderer.SEGMENT, this.section()
                                                  .getId());
    }

    @Test
    public void testPageAddSectionCreatesTheSectionWithTheFactoryHandsItToTheConsumerAndAddsItAsContent()
    {
        SectionImpl created = this.section();
        when(this.factory.newSection()).thenReturn(created);
        PageImpl page = new PageImpl(this.context);

        Page result = page.addSection(section -> section.withTitle("filled"));

        assertEquals(page, result);
        this.pipeline()
            .process(page, Location.empty(), Optional.empty());
        assertEquals(1, this.nodes.size());
        assertEquals("filled", this.nodes.get(0)
                                         .getTitle()
                                         .getLocaleToText().get("DEFAULT"));
    }

    @Test
    public void testPageAddSectionWithANullConsumerThrows()
    {
        when(this.factory.newSection()).thenReturn(this.section());
        PageImpl page = new PageImpl(this.context);

        assertThrows(NullPointerException.class, () -> page.addSection((Consumer<Section>) null));
    }

    // ---- plan-372 K10b: nesting through addSection, the levels one to four, the clamp is a look and never a level

    private List<Integer> levelsInRenderOrder(SectionImpl root)
    {
        this.nodes.clear();
        this.render(root);
        return this.nodes.stream()
                         .map(SectionNode::getLevel)
                         .sorted()
                         .toList();
    }

    @Test
    public void testAddSectionNestsOneLevelDownAndReturnsTheOuterSection()
    {
        when(this.factory.newSection()).thenAnswer(invocation -> this.section());
        SectionImpl outer = this.section();

        Section result = outer.addSection(inner -> inner.withTitle("inner"));

        assertEquals(outer, result);
        this.render(outer);
        assertEquals(List.of(1, 2), this.nodes.stream()
                                              .map(SectionNode::getLevel)
                                              .sorted()
                                              .toList());
        SectionNode outerNode = this.nodes.stream()
                                          .filter(node -> node.getLevel() == 1)
                                          .findFirst()
                                          .get();
        assertEquals(1, outerNode.getContent()
                                 .size(),
                     "the nested section is a content block of the outer one");
    }

    @Test
    public void testAddSectionWithANullConsumerThrows()
    {
        when(this.factory.newSection()).thenAnswer(invocation -> this.section());

        assertThrows(NullPointerException.class, () -> this.section()
                                                           .addSection(null));
    }

    @Test
    public void testDepthsOneToFourGiveTheirLevelsThroughAddSectionAndThroughAddContent()
    {
        when(this.factory.newSection()).thenAnswer(invocation -> this.section());

        SectionImpl viaAddSection = this.section();
        viaAddSection.addSection(two -> two.addSection(three -> three.addSection(four -> four.withTitle("deepest"))));
        SectionImpl a = this.section();
        SectionImpl b = this.section();
        SectionImpl c = this.section();
        SectionImpl d = this.section();
        a.addContent(b);
        b.addContent(c);
        c.addContent(d);

        assertEquals(List.of(1, 2, 3, 4), this.levelsInRenderOrder(viaAddSection));
        assertEquals(List.of(1, 2, 3, 4), this.levelsInRenderOrder(a), "the same levels through addContent(newSection())");
    }

    @Test
    public void testDepthFiveKeepsItsTrueLevelInTheNodeWhileItsLookIsTheLevelThreeLook()
    {
        SectionImpl[] chain = new SectionImpl[5];
        for (int index = 0; index < chain.length; index++)
        {
            chain[index] = this.section();
            if (index > 0)
            {
                chain[index - 1].addContent(chain[index]);
            }
        }

        List<Integer> levels = this.levelsInRenderOrder(chain[0]);

        assertEquals(List.of(1, 2, 3, 4, 5), levels, "the node keeps the true depth");
        assertSame(SectionRenderer.Look.of(3, null), SectionRenderer.Look.of(5, null), "the clamp lives in the look, not in the level");
    }

    // ---- plan-372 K10c: roles
    /**
     * Writes an {@code Optional} as its content or null, as the production mapper does (the jdk8 module is not on this module's test classpath).
     */
    @SuppressWarnings("rawtypes")
    private static String json(SectionNode node) throws Exception
    {
        com.fasterxml.jackson.databind.module.SimpleModule module = new com.fasterxml.jackson.databind.module.SimpleModule();
        module.addSerializer(Optional.class, new com.fasterxml.jackson.databind.JsonSerializer<Optional>() {
            @Override
            public void serialize(Optional value, com.fasterxml.jackson.core.JsonGenerator generator, com.fasterxml.jackson.databind.SerializerProvider serializers) throws java.io.IOException
            {
                if (value.isPresent())
                {
                    generator.writeObject(value.get());
                }
                else
                {
                    generator.writeNull();
                }
            }
        });
        return new com.fasterxml.jackson.databind.ObjectMapper().registerModule(module)
                                                                .writeValueAsString(node);
    }

    @Test
    public void testASectionWithoutARoleAndOneWithTheRoleGroupHaveNoRoleOnTheNodeAndNoKeyInTheJson() throws Exception
    {
        SectionNode withoutRole = this.render(this.section());
        SectionNode asGroup = this.render((SectionImpl) this.section()
                                                            .withRole(Section.Role.GROUP));
        SectionNode asNull = this.render((SectionImpl) this.section()
                                                           .withRole(Section.Role.WARNING)
                                                           .withRole(null));

        for (SectionNode node : List.of(withoutRole, asGroup, asNull))
        {
            assertNull(node.getRole());
            assertFalse(json(node)
                                  .contains("\"role\""),
                        "the key is absent, not null: a section that never asked for a role serialises as it always did");
        }
    }

    @Test
    public void testEveryOtherRoleIsOnTheNodeAsItsEnumNameAndWithRoleIsRepeatable() throws Exception
    {
        for (Section.Role role : Section.Role.values())
        {
            if (role == Section.Role.GROUP)
            {
                continue;
            }
            SectionNode node = this.render((SectionImpl) this.section()
                                                             .withRole(Section.Role.NOTE)
                                                             .withRole(role));

            assertEquals(role.name(), node.getRole());
            assertTrue(json(node)
                                 .contains("\"role\":\"" + role.name() + "\""),
                       role.name());
        }
    }

    @Test
    public void testTheRoleSurvivesTemplatingAndANestedSectionHasItsOwnRole()
    {
        SectionImpl template = (SectionImpl) this.section()
                                                 .withRole(Section.Role.ASIDE);

        SectionNode fromTemplate = this.render((SectionImpl) template.asTemplateProvider()
                                                                     .get());
        SectionImpl outer = this.section();
        outer.addContent(this.section()
                             .withRole(Section.Role.WARNING));
        SectionNode outerNode = this.render(outer);

        assertEquals("ASIDE", fromTemplate.getRole());
        assertNull(outerNode.getRole(), "a role is not inherited downwards");
        assertEquals("WARNING", ((SectionNode) outerNode.getContent()
                                                        .get(0)).getRole());
    }

    @Test
    public void testLevelOfIsNeverBelowOneAndCountsOwnSegment()
    {
        assertEquals(1, SectionRenderer.levelOf(null));
        assertEquals(1, SectionRenderer.levelOf(Location.of("root")));
        assertEquals(2, SectionRenderer.levelOf(Location.of(List.of("section", "content", "component0", "section"))));
        assertFalse(SectionRenderer.headingIdOf(Location.of(List.of("a b", "section")))
                                   .contains(" "));
    }
}
