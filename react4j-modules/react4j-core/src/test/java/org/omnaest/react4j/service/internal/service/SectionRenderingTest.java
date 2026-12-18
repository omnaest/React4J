package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.form.internal.factory.FormFactory;
import org.omnaest.react4j.component.table.internal.factory.TableFactory;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.CustomUIComponentFactoryManager;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Plan-372 K10a through the REAL pipeline ({@code RenderingProcessorImpl} for the nodes, {@link NodeHierarchyStaticRenderer} for the markup):
 * <ul>
 * <li>AC0: the {@code Location} a section is rendered at carries the segments of its ancestors, so the level is derived from nesting alone (inside a page,
 * outside any page, inside a section, through an intervening Composite or Card, which do not count);</li>
 * <li>AC2: the complete static markup, with the template's indentation removed, so an element, a class or an order that changes fails by showing the
 * whole output;</li>
 * <li>AC3: the heading ids are unique and every {@code aria-labelledby} names a heading of the same document;</li>
 * <li>AC8: wrapping a form in a section changes none of its UI context ids.</li>
 * </ul>
 *
 * @see org.omnaest.react4j.component.section.internal.renderer.SectionRenderer
 */
public class SectionRenderingTest
{
    private final ObjectMapper mapper = newMapper();

    /**
     * Writes an {@code Optional} as its content or null, as the production mapper does (the jdk8 module is not on this module's test classpath).
     */
    @SuppressWarnings("rawtypes")
    private static ObjectMapper newMapper()
    {
        com.fasterxml.jackson.databind.module.SimpleModule module = new com.fasterxml.jackson.databind.module.SimpleModule();
        module.addSerializer(java.util.Optional.class, new com.fasterxml.jackson.databind.JsonSerializer<java.util.Optional>() {
            @Override
            public void serialize(java.util.Optional value, com.fasterxml.jackson.core.JsonGenerator generator, com.fasterxml.jackson.databind.SerializerProvider serializers) throws java.io.IOException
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
        return new ObjectMapper().registerModule(module)
                                 .configure(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
    }

    private ReactUIServiceImpl newUiService()
    {
        return new ReactUIServiceImpl() {
            {
                this.eventHandlerRegistry = Mockito.mock(EventHandlerRegistry.class);
                this.nodeHierarchyStaticRenderer = new NodeHierarchyStaticRenderer();
                this.uiComponentFactoryService = new UIComponentFactoryServiceImpl() {
                    {
                        this.contextFactory = new org.omnaest.react4j.service.internal.service.internal.ContextFactoryImpl();
                        this.customUIComponentFactoryManager = new CustomUIComponentFactoryManager() {
                            {
                                this.uiComponentFactories = List.of(new FormFactory(), new TableFactory());
                            }
                        };
                        this.textResolver = (text, location) -> new I18nTextValue(MapUtils.builder()
                                                                                          .put(LocalizedTextResolverService.DEFAULT_LOCALE_KEY,
                                                                                               text == null ? "" : text.getDefaultText())
                                                                                          .build());
                    }
                };
            }
        };
    }

    private ReactUIServiceImpl serviceWith(UIComponentFactoryFunction root)
    {
        ReactUIServiceImpl uiService = this.newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(root));
        return uiService;
    }

    private String renderStatic(UIComponentFactoryFunction root)
    {
        return this.serviceWith(root)
                   .renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML)
                   .replaceAll(">\\s+<", "><");
    }

    private JsonNode renderJson(UIComponentFactoryFunction root)
    {
        return this.mapper.valueToTree(this.serviceWith(root)
                                           .resolveDefaultNodeHierarchy()
                                           .getRoot());
    }

    private static void collectSections(JsonNode node, List<JsonNode> sections)
    {
        if (node.isObject() && "SECTION".equals(node.path("type")
                                                    .asText()))
        {
            sections.add(node);
        }
        node.forEach(child -> collectSections(child, sections));
    }

    private List<JsonNode> sections(UIComponentFactoryFunction root)
    {
        List<JsonNode> sections = new ArrayList<>();
        collectSections(this.renderJson(root), sections);
        return sections;
    }

    private static String titleOf(JsonNode section)
    {
        return section.path("title")
                      .path("localeToText")
                      .path("DEFAULT")
                      .asText(section.path("title")
                                     .path("DEFAULT")
                                     .asText());
    }

    /**
     * level by section title, so a test names the sections it asks about
     */
    private java.util.Map<String, Integer> levels(UIComponentFactoryFunction root)
    {
        java.util.Map<String, Integer> levels = new java.util.LinkedHashMap<>();
        this.sections(root)
            .forEach(section -> levels.put(titleOf(section), section.path("level")
                                                                    .asInt()));
        return levels;
    }

    // ---- AC0 / AC1: the level derivation through the real pipeline

    @Test
    public void testASectionDirectlyInAPageIsLevelOne()
    {
        assertEquals(java.util.Map.of("A", 1), this.levels(f -> f.newPage()
                                                                 .addSection(s -> s.withTitle("A"))));
    }

    @Test
    public void testASectionOutsideAnyPageIsLevelOne()
    {
        assertEquals(java.util.Map.of("A", 1), this.levels(f -> f.newSection()
                                                                 .withTitle("A")));
    }

    @Test
    public void testASectionInsideASectionIsLevelTwoInsideAPage()
    {
        assertEquals(java.util.Map.of("outer", 1, "inner", 2), this.levels(f -> f.newPage()
                                                                                 .addSection(s -> s.withTitle("outer")
                                                                                                   .addContent(f.newSection()
                                                                                                                .withTitle("inner")))));
    }

    @Test
    public void testAnInterveningCompositeOrCardDoesNotCountOnlySectionsDo()
    {
        assertEquals(java.util.Map.of("outer", 1, "viaComposite", 2, "viaCard", 2, "viaBoth", 2),
                     this.levels(f -> f.newPage()
                                       .addSection(s -> s.withTitle("outer")
                                                         .addContent(f.newComposite()
                                                                      .addComponent(f.newSection()
                                                                                     .withTitle("viaComposite")))
                                                         .addContent(f.newCard()
                                                                      .withContent(f.newSection()
                                                                                    .withTitle("viaCard")))
                                                         .addContent(f.newCard()
                                                                      .withContent(f.newComposite()
                                                                                    .addComponent(f.newSection()
                                                                                                   .withTitle("viaBoth")))))));
    }

    @Test
    public void testACompositeAndACardAroundASingleSectionAddNoLevel()
    {
        assertEquals(java.util.Map.of("alone", 1), this.levels(f -> f.newPage()
                                                                     .addContent(f.newCard()
                                                                                  .withContent(f.newComposite()
                                                                                                .addComponent(f.newSection()
                                                                                                               .withTitle("alone"))))));
    }

    @Test
    public void testThreeNestedSectionsAreLevelsOneTwoThree()
    {
        assertEquals(java.util.Map.of("a", 1, "b", 2, "c", 3), this.levels(f -> f.newPage()
                                                                                 .addSection(a -> a.withTitle("a")
                                                                                                   .addContent(f.newSection()
                                                                                                                .withTitle("b")
                                                                                                                .addContent(f.newSection()
                                                                                                                             .withTitle("c"))))));
    }

    // ---- AC3: ids

    @Test
    public void testHeadingIdsAreUniquePerSectionAndEveryAriaLabelledByResolves()
    {
        String html = this.renderStatic(f -> f.newPage()
                                              .addSection(s -> s.withTitle("One")
                                                                .addContent(f.newSection()
                                                                             .withTitle("Nested")))
                                              .addSection(s -> s.withTitle("Two"))
                                              .addSection(s -> s.withTitle("Three")));

        org.jsoup.nodes.Document document = org.jsoup.Jsoup.parse(html);
        List<String> headingIds = document.select(".react4j-section-title")
                                          .eachAttr("id");
        List<String> labelledBy = document.select("section[aria-labelledby]")
                                          .eachAttr("aria-labelledby");
        assertEquals(4, headingIds.size(), html);
        assertEquals(headingIds.size(), new HashSet<>(headingIds).size(), "the heading ids are unique: " + headingIds);
        assertEquals(new HashSet<>(headingIds), new HashSet<>(labelledBy), "every section names a heading of its own");
        assertEquals(document.select("[id]")
                             .size(),
                     new HashSet<>(document.select("[id]")
                                           .eachAttr("id")).size(),
                     "no id of the document occurs twice");
    }

    @Test
    public void testAnUntitledSectionHasNoAriaLabelledByAndNoHeading()
    {
        String html = this.renderStatic(f -> f.newPage()
                                              .addSection(s -> s.addContent(f.newText()
                                                                             .addText("body"))));

        assertFalse(html.contains("aria-labelledby"), html);
        assertFalse(html.contains("<h2"), html);
    }

    // ---- AC2: the complete markup

    @Test
    public void testAFullSectionRendersTheContractedMarkup()
    {
        String output = this.renderStatic(f -> f.newSection()
                                                .withTitle("Master password")
                                                .withSubtitle("Choose it well.")
                                                .addAction(f.newText()
                                                            .addText("act"))
                                                .addContent(f.newText()
                                                             .addText("one"))
                                                .addContent(f.newText()
                                                             .addText("two")));

        assertEquals("<section class=\"react4j-section card\" data-level=\"1\" aria-labelledby=\"react4j-section-heading-section\">" //
                     + "<div class=\"react4j-section-body card-body p-3 p-md-4\">" //
                     + "<header class=\"react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 mb-3\">" //
                     + "<div class=\"react4j-section-heading\">" //
                     + "<h2 id=\"react4j-section-heading-section\" class=\"react4j-section-title fs-5 fw-semibold m-0 p-0\">Master password</h2>" //
                     + "<p class=\"react4j-section-subtitle text-body-secondary mt-1 mb-0\">Choose it well.</p>" //
                     + "</div>" //
                     + "<div class=\"react4j-section-actions d-flex flex-wrap gap-2\"><span>act</span></div>" //
                     + "</header>" //
                     + "<div class=\"react4j-section-content vstack gap-3\">" //
                     + "<div class=\"react4j-section-item\"><span>one</span></div><div class=\"react4j-section-item\"><span>two</span></div>" //
                     + "</div></div></section>", output);
    }

    @Test
    public void testAContentOnlySectionHasNoHeaderAndEachChildInItsOwnBlock()
    {
        String output = this.renderStatic(f -> f.newSection()
                                                .addContent(f.newText()
                                                             .addText("a"))
                                                .addContent(f.newText()
                                                             .addText("b")));

        assertEquals("<section class=\"react4j-section card\" data-level=\"1\"><div class=\"react4j-section-body card-body p-3 p-md-4\">" //
                     + "<div class=\"react4j-section-content vstack gap-3\"><div class=\"react4j-section-item\"><span>a</span></div>"
                     + "<div class=\"react4j-section-item\"><span>b</span></div></div></div></section>", output);
    }

    @Test
    public void testAnEmptySectionIsTheEmptyContentColumn()
    {
        assertEquals("<section class=\"react4j-section card\" data-level=\"1\"><div class=\"react4j-section-body card-body p-3 p-md-4\">"
                     + "<div class=\"react4j-section-content vstack gap-3\"></div></div></section>",
                     this.renderStatic(f -> f.newSection()));
    }

    @Test
    public void testAnActionWithoutTitleOpensTheHeaderWithAnEmptyHeading()
    {
        String output = this.renderStatic(f -> f.newSection()
                                                .addAction(f.newText()
                                                            .addText("act")));

        assertTrue(output.contains("<div class=\"react4j-section-heading\"></div><div class=\"react4j-section-actions d-flex flex-wrap gap-2\"><span>act</span></div>"),
                   output);
        assertFalse(output.contains("aria-labelledby"), output);
    }

    // ---- plan-372 K10b: the markup of levels 2, 3 and the clamp, and both ways to nest

    private static final String LEVEL_1_OPEN  = "<section class=\"react4j-section card\" data-level=\"1\"><div class=\"react4j-section-body card-body p-3 p-md-4\">"
                                                + "<div class=\"react4j-section-content vstack gap-3\"><div class=\"react4j-section-item\">";
    private static final String LEVEL_1_CLOSE = "</div></div></div></section>";
    private static final String LEVEL_2_OPEN  = "<section class=\"react4j-section bg-body-tertiary rounded\" data-level=\"2\"><div class=\"react4j-section-body p-3\">"
                                                + "<div class=\"react4j-section-content vstack gap-2\"><div class=\"react4j-section-item\">";
    private static final String LEVEL_2_CLOSE = "</div></div></div></section>";

    private static String idOf(String... segments)
    {
        return org.omnaest.react4j.component.section.internal.renderer.SectionRenderer.headingIdOf(org.omnaest.react4j.domain.Location.of(List.of(segments)));
    }

    @Test
    public void testALevelTwoSectionIsAnInsetPanelWithAnH3AndTheTighterGap()
    {
        String id = idOf("section", "content", "component0", "section");

        String output = this.renderStatic(f -> f.newSection()
                                                .addSection(panel -> panel.withTitle("Pump 3 history")
                                                                          .withSubtitle("Last 30 days")
                                                                          .addAction(f.newText()
                                                                                      .addText("act"))
                                                                          .addContent(f.newText()
                                                                                       .addText("one"))));

        assertEquals(LEVEL_1_OPEN //
                     + "<section class=\"react4j-section bg-body-tertiary rounded\" data-level=\"2\" aria-labelledby=\"" + id + "\">" //
                     + "<div class=\"react4j-section-body p-3\">" //
                     + "<header class=\"react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 mb-2\">" //
                     + "<div class=\"react4j-section-heading\">" //
                     + "<h3 id=\"" + id + "\" class=\"react4j-section-title react4j-section-title-level-2 fs-6 fw-semibold m-0 p-0\">Pump 3 history</h3>" //
                     + "<p class=\"react4j-section-subtitle text-body-secondary mt-1 mb-0\">Last 30 days</p>" //
                     + "</div>" //
                     + "<div class=\"react4j-section-actions d-flex flex-wrap gap-2\"><span>act</span></div>" //
                     + "</header>" //
                     + "<div class=\"react4j-section-content vstack gap-2\"><div class=\"react4j-section-item\"><span>one</span></div></div>" //
                     + "</div></section>" //
                     + LEVEL_1_CLOSE, output);
    }

    @Test
    public void testALevelThreeSectionIsAGroupDivWithAStartRuleAMutedH4AndTheTightestGap()
    {
        String id = idOf("section", "content", "component0", "section", "content", "component0", "section");

        String output = this.renderStatic(f -> f.newSection()
                                                .addSection(panel -> panel.addSection(group -> group.withTitle("Last service")
                                                                                                    .addContent(f.newText()
                                                                                                                 .addText("Key: value")))));

        assertEquals(LEVEL_1_OPEN + LEVEL_2_OPEN //
                     + "<div class=\"react4j-section border-start border-2 ps-3\" data-level=\"3\" role=\"group\" aria-labelledby=\"" + id + "\">" //
                     + "<div class=\"react4j-section-body\">" //
                     + "<header class=\"react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 mb-1\">" //
                     + "<div class=\"react4j-section-heading\">" //
                     + "<h4 id=\"" + id + "\" class=\"react4j-section-title react4j-section-title-level-3 fs-6 text-body-secondary m-0 p-0\">Last service</h4>" //
                     + "</div></header>" //
                     + "<div class=\"react4j-section-content vstack gap-1\"><div class=\"react4j-section-item\"><span>Key: value</span></div></div>" //
                     + "</div></div>" //
                     + LEVEL_2_CLOSE + LEVEL_1_CLOSE, output);
    }

    @Test
    public void testDepthFourAndFiveRenderTheLevelThreeLookWithAnH4ButKeepTheirTrueLevel()
    {
        String output = this.renderStatic(f -> f.newSection()
                                                .addSection(two -> two.addSection(three -> three.addSection(four -> four.withTitle("four")
                                                                                                                        .addSection(five -> five.withTitle("five"))))));

        org.jsoup.nodes.Document document = org.jsoup.Jsoup.parse(output);
        assertEquals(List.of("1", "2", "3", "4", "5"), document.select("[data-level]")
                                                               .eachAttr("data-level"));
        org.jsoup.select.Elements four = document.select("[data-level=4]");
        org.jsoup.select.Elements five = document.select("[data-level=5]");
        assertEquals("div", four.first()
                                .tagName());
        assertEquals("group", four.first()
                                  .attr("role"));
        assertEquals("border-start border-2 ps-3", four.first()
                                                       .className()
                                                       .replace("react4j-section ", ""));
        assertEquals("h4", four.select("> div > header h4, > div > header h3, > div > header h2")
                               .first()
                               .tagName(),
                     "the heading clamps to h4");
        assertEquals("div", five.first()
                                .tagName());
        assertEquals("h4", five.select("h1, h2, h3, h4, h5, h6")
                               .first()
                               .tagName());
        assertTrue(four.select("> div > .react4j-section-content")
                       .first()
                       .hasClass("gap-1"),
                   output);
        assertTrue(five.select("> div > .react4j-section-content")
                       .first()
                       .hasClass("gap-1"),
                   output);
    }

    /**
     * Plan-372 K10c, criterion 2a: pinned BEFORE roles existed. A section without a role renders as it always did at the clamp too: the complete markup of
     * depth four (the levels one to three are pinned above by their own complete-markup tests).
     */
    @Test
    public void testAGroupSectionAtDepthFourRendersTheCompleteLevelThreeLookAsBeforeRoles()
    {
        String id = idOf("section", "content", "component0", "section", "content", "component0", "section", "content", "component0", "section");

        String output = this.renderStatic(f -> f.newSection()
                                                .addSection(two -> two.addSection(three -> three.addSection(four -> four.withTitle("four")
                                                                                                                        .addContent(f.newText()
                                                                                                                                     .addText("x"))))));

        String expected = "<div class=\"react4j-section border-start border-2 ps-3\" data-level=\"4\" role=\"group\" aria-labelledby=\"" + id + "\">" //
                          + "<div class=\"react4j-section-body\">" //
                          + "<header class=\"react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 mb-1\">" //
                          + "<div class=\"react4j-section-heading\">" //
                          + "<h4 id=\"" + id + "\" class=\"react4j-section-title react4j-section-title-level-3 fs-6 text-body-secondary m-0 p-0\">four</h4>" //
                          + "</div></header>" //
                          + "<div class=\"react4j-section-content vstack gap-1\"><div class=\"react4j-section-item\"><span>x</span></div></div>" //
                          + "</div></div>";
        assertTrue(output.contains(expected), output);
    }

    // ---- plan-372 K10c: the roles, complete markup per role and level

    private static final String HEADER_OPEN = "<header class=\"react4j-section-header d-flex flex-wrap align-items-start justify-content-between gap-2 ";

    private static String headerOf(String spacing, String heading)
    {
        return HEADER_OPEN + spacing + "\"><div class=\"react4j-section-heading\">" + heading + "</div></header>";
    }

    private static final String ONE = "<div class=\"react4j-section-item\"><span>x</span></div>";

    @Test
    public void testASummarySectionAtLevelOneHasNoSurfaceNoBodyPaddingAndFlowsItsChildrenAsTiles()
    {
        String output = this.renderStatic(f -> f.newSection()
                                                .withRole(org.omnaest.react4j.component.section.Section.Role.SUMMARY)
                                                .addContent(f.newText()
                                                             .addText("a"))
                                                .addContent(f.newText()
                                                             .addText("b")));

        assertEquals("<section class=\"react4j-section\" data-level=\"1\" data-role=\"summary\"><div class=\"react4j-section-body\">" //
                     + "<div class=\"react4j-section-content row row-cols-2 row-cols-md-4 g-3\">" //
                     + "<div class=\"col react4j-section-item\"><span>a</span></div><div class=\"col react4j-section-item\"><span>b</span></div>" //
                     + "</div></div></section>", output);
    }

    @Test
    public void testASummarySectionAtLevelTwoAndThreeKeepsItsBoundaryAndFlowsItsChildrenAsTiles()
    {
        String output = this.renderStatic(f -> f.newSection()
                                                .addSection(two -> two.withRole(org.omnaest.react4j.component.section.Section.Role.SUMMARY)
                                                                      .addContent(f.newText()
                                                                                   .addText("x"))
                                                                      .addSection(three -> three.withRole(org.omnaest.react4j.component.section.Section.Role.SUMMARY)
                                                                                                .addContent(f.newText()
                                                                                                             .addText("x")))));

        String tiles = "<div class=\"react4j-section-content row row-cols-2 row-cols-md-4 g-3\">";
        assertTrue(output.contains("<section class=\"react4j-section bg-body-tertiary rounded\" data-level=\"2\" data-role=\"summary\"><div class=\"react4j-section-body p-3\">" + tiles
                                   + "<div class=\"col react4j-section-item\"><span>x</span></div>"),
                   output);
        assertTrue(output.contains("<div class=\"react4j-section border-start border-2 ps-3\" data-level=\"3\" data-role=\"summary\" role=\"group\"><div class=\"react4j-section-body\">"
                                   + tiles + "<div class=\"col react4j-section-item col-12\"><span>x</span></div>"),
                   output);
    }

    /**
     * plan-372 K9 fix round 3: an odd number of summary tiles leaves the last one alone in a half-width slot on a phone, so the last item is {@code col-12}; the same
     * rule as {@code lastSummaryItemClass} in Section.tsx. An even count, and every other role, render exactly as before.
     */
    @Test
    public void testAnOddNumberOfSummaryTilesMakesTheLastOneFullWidthAndAnEvenNumberChangesNothing()
    {
        String three = this.renderStatic(f -> this.summaryOf(f, 3));
        String four = this.renderStatic(f -> this.summaryOf(f, 4));
        String one = this.renderStatic(f -> this.summaryOf(f, 1));
        String five = this.renderStatic(f -> this.summaryOf(f, 5));

        assertTrue(three.contains("<div class=\"col react4j-section-item\"><span>t0</span></div><div class=\"col react4j-section-item\"><span>t1</span></div>"
                                  + "<div class=\"col react4j-section-item col-12\"><span>t2</span></div>"),
                   three);
        assertEquals(1, three.split("col-12", -1).length - 1, three);
        assertEquals(0, four.split("col-12", -1).length - 1, four);
        assertTrue(one.contains("<div class=\"col react4j-section-item col-12\"><span>t0</span></div>"), one);
        assertTrue(five.contains("<div class=\"col react4j-section-item col-12\"><span>t4</span></div>"), five);
        assertEquals(1, five.split("col-12", -1).length - 1, five);
    }

    @Test
    public void testOnlyTheSummaryRoleGetsTheFullWidthLastItem()
    {
        for (org.omnaest.react4j.component.section.Section.Role role : org.omnaest.react4j.component.section.Section.Role.values())
        {
            String output = this.renderStatic(f -> this.summaryOf(f, 3, role));

            assertEquals(role == org.omnaest.react4j.component.section.Section.Role.SUMMARY, output.contains("col-12"), role + ": " + output);
        }
    }

    private org.omnaest.react4j.component.section.Section summaryOf(org.omnaest.react4j.domain.UIComponentFactory f, int tiles)
    {
        return this.summaryOf(f, tiles, org.omnaest.react4j.component.section.Section.Role.SUMMARY);
    }

    private org.omnaest.react4j.component.section.Section summaryOf(org.omnaest.react4j.domain.UIComponentFactory f, int tiles, org.omnaest.react4j.component.section.Section.Role role)
    {
        org.omnaest.react4j.component.section.Section section = f.newSection()
                                                                 .withRole(role);
        for (int index = 0; index < tiles; index++)
        {
            section.addContent(f.newText()
                                .addText("t" + index));
        }
        return section;
    }
    @Test
    public void testADetailSectionIsTheLevelLookMarkedAsADetail()
    {
        String id = idOf("section");

        String output = this.renderStatic(f -> f.newSection()
                                                .withRole(org.omnaest.react4j.component.section.Section.Role.DETAIL)
                                                .withTitle("Pump 3")
                                                .addContent(f.newText()
                                                             .addText("x")));

        assertEquals("<section class=\"react4j-section card\" data-level=\"1\" data-role=\"detail\" aria-labelledby=\"" + id + "\">" //
                     + "<div class=\"react4j-section-body card-body p-3 p-md-4\">" //
                     + headerOf("mb-3", "<h2 id=\"" + id + "\" class=\"react4j-section-title fs-5 fw-semibold m-0 p-0\">Pump 3</h2>") //
                     + "<div class=\"react4j-section-content vstack gap-3\">" + ONE + "</div></div></section>", output);
    }

    @Test
    public void testAnAsideSectionIsTheLevelLookWithMutedSmallContentAndIsNoAsideElement()
    {
        String id = idOf("section");

        String output = this.renderStatic(f -> f.newSection()
                                                .withRole(org.omnaest.react4j.component.section.Section.Role.ASIDE)
                                                .withTitle("Notes")
                                                .addContent(f.newText()
                                                             .addText("x")));

        assertEquals("<section class=\"react4j-section card\" data-level=\"1\" data-role=\"aside\" aria-labelledby=\"" + id + "\">" //
                     + "<div class=\"react4j-section-body card-body p-3 p-md-4\">" //
                     + headerOf("mb-3", "<h2 id=\"" + id + "\" class=\"react4j-section-title fs-5 fw-semibold m-0 p-0\">Notes</h2>") //
                     + "<div class=\"react4j-section-content vstack gap-3 text-body-secondary small\">" + ONE + "</div></div></section>", output);
        assertFalse(output.contains("<aside"), output);
    }

    @Test
    public void testAWarningAndANoteAtLevelOneReplaceTheCardByAnAlertAndTheTitleByAOneBoldLeadParagraphThatLabelsTheRoot()
    {
        String id = idOf("section");

        for (String[] roleAndClass : new String[][] {{"WARNING", "alert-warning", "warning"}, {"NOTE", "alert-info", "note"}})
        {
            String output = this.renderStatic(f -> f.newSection()
                                                    .withRole(org.omnaest.react4j.component.section.Section.Role.valueOf(roleAndClass[0]))
                                                    .withTitle("2 pumps report low pressure.")
                                                    .addContent(f.newText()
                                                                 .addText("x")));

            assertEquals("<section class=\"react4j-section alert " + roleAndClass[1] + " mb-0\" data-level=\"1\" data-role=\"" + roleAndClass[2] + "\" aria-labelledby=\"" + id + "\">" //
                         + "<div class=\"react4j-section-body\">" //
                         + headerOf("mb-3", "<p id=\"" + id + "\" class=\"react4j-section-lead fw-bold m-0\">2 pumps report low pressure.</p>") //
                         + "<div class=\"react4j-section-content vstack gap-3\">" + ONE + "</div></div></section>", output);
            assertFalse(output.contains("role=\"alert\""), "a static callout is not a live region: " + output);
            assertFalse(output.contains("react4j-section-title"), "the lead must not carry the heading hook: " + output);
            assertFalse(output.contains("<h2"), output);
        }
    }

    @Test
    public void testAWarningAtLevelTwoAndThreeKeepsTheElementOfItsLevelAndReplacesTheBoundary()
    {
        String idTwo = idOf("section", "content", "component0", "section");
        String idThree = idOf("section", "content", "component0", "section", "content", "component0", "section");

        String output = this.renderStatic(f -> f.newSection()
                                                .addSection(two -> two.withRole(org.omnaest.react4j.component.section.Section.Role.WARNING)
                                                                      .withTitle("two")
                                                                      .addSection(three -> three.withRole(org.omnaest.react4j.component.section.Section.Role.NOTE)
                                                                                                .withTitle("three")
                                                                                                .addContent(f.newText()
                                                                                                             .addText("x")))));

        assertTrue(output.contains("<section class=\"react4j-section alert alert-warning mb-0\" data-level=\"2\" data-role=\"warning\" aria-labelledby=\"" + idTwo + "\">"
                                   + "<div class=\"react4j-section-body\">" //
                                   + headerOf("mb-2", "<p id=\"" + idTwo + "\" class=\"react4j-section-lead fw-bold m-0\">two</p>") //
                                   + "<div class=\"react4j-section-content vstack gap-2\">"),
                   output);
        assertTrue(output.contains("<div class=\"react4j-section alert alert-info mb-0\" data-level=\"3\" data-role=\"note\" role=\"group\" aria-labelledby=\"" + idThree + "\">"
                                   + "<div class=\"react4j-section-body\">" //
                                   + headerOf("mb-1", "<p id=\"" + idThree + "\" class=\"react4j-section-lead fw-bold m-0\">three</p>") //
                                   + "<div class=\"react4j-section-content vstack gap-1\">" + ONE + "</div></div></div>"),
                   output);
    }

    @Test
    public void testASectionWithTheRoleGroupOrNoRoleRendersTheSameMarkup()
    {
        String none = this.renderStatic(f -> f.newSection()
                                              .withTitle("t")
                                              .addContent(f.newText()
                                                           .addText("x")));
        String group = this.renderStatic(f -> f.newSection()
                                               .withRole(org.omnaest.react4j.component.section.Section.Role.GROUP)
                                               .withTitle("t")
                                               .addContent(f.newText()
                                                            .addText("x")));

        assertEquals(none, group);
        assertFalse(none.contains("data-role"), none);
    }

    @Test
    public void testIdsStayUniqueAndEveryLabelResolvesAtEveryLevelAndRole()
    {
        String html = this.renderStatic(f -> f.newPage()
                                              .addSection(s -> s.withRole(org.omnaest.react4j.component.section.Section.Role.WARNING)
                                                                .withTitle("w")
                                                                .addSection(p -> p.withRole(org.omnaest.react4j.component.section.Section.Role.NOTE)
                                                                                  .withTitle("n")
                                                                                  .addSection(g -> g.withRole(org.omnaest.react4j.component.section.Section.Role.WARNING)
                                                                                                    .withTitle("w3"))))
                                              .addSection(s -> s.withRole(org.omnaest.react4j.component.section.Section.Role.ASIDE)
                                                                .withTitle("a"))
                                              .addSection(s -> s.withRole(org.omnaest.react4j.component.section.Section.Role.DETAIL)
                                                                .withTitle("d")));

        org.jsoup.nodes.Document document = org.jsoup.Jsoup.parse(html);
        List<String> labelledBy = document.select("[data-level][aria-labelledby]")
                                          .eachAttr("aria-labelledby");
        List<String> headingIds = document.select(".react4j-section-title, .react4j-section-lead")
                                          .eachAttr("id");
        assertEquals(5, headingIds.size(), html);
        assertEquals(5, new HashSet<>(headingIds).size(), "unique: " + headingIds);
        assertEquals(new HashSet<>(headingIds), new HashSet<>(labelledBy));
        assertEquals(document.select("[id]")
                             .size(),
                     new HashSet<>(document.select("[id]")
                                           .eachAttr("id")).size());
    }

    @Test
    public void testNestingThroughAddSectionAndThroughAddContentGivesTheSameMarkup()
    {
        String viaAddSection = this.renderStatic(f -> f.newPage()
                                                       .addSection(one -> one.withTitle("one")
                                                                             .addSection(two -> two.withTitle("two")
                                                                                                   .addSection(three -> three.withTitle("three")
                                                                                                                             .addSection(four -> four.withTitle("four"))))));
        String viaAddContent = this.renderStatic(f -> f.newPage()
                                                       .addSection(one -> one.withTitle("one")
                                                                             .addContent(f.newSection()
                                                                                          .withTitle("two")
                                                                                          .addContent(f.newSection()
                                                                                                       .withTitle("three")
                                                                                                       .addContent(f.newSection()
                                                                                                                    .withTitle("four"))))));

        assertEquals(viaAddContent, viaAddSection);
        assertTrue(viaAddSection.contains("data-level=\"4\""), viaAddSection);
    }

    @Test
    public void testHeadingIdsAreUniqueAndEveryLabelResolvesAtEveryLevelIncludingTheGroups()
    {
        String html = this.renderStatic(f -> f.newPage()
                                              .addSection(one -> one.withTitle("one")
                                                                    .addSection(two -> two.withTitle("two")
                                                                                          .addSection(three -> three.withTitle("three")
                                                                                                                    .addSection(four -> four.withTitle("four"))))
                                                                    .addSection(second -> second.withTitle("second panel"))));

        org.jsoup.nodes.Document document = org.jsoup.Jsoup.parse(html);
        List<String> headingIds = document.select(".react4j-section-title")
                                          .eachAttr("id");
        List<String> labelledBy = document.select("[data-level][aria-labelledby]")
                                          .eachAttr("aria-labelledby");
        assertEquals(5, headingIds.size(), html);
        assertEquals(5, new HashSet<>(headingIds).size(), "unique at every level: " + headingIds);
        assertEquals(new HashSet<>(headingIds), new HashSet<>(labelledBy), "every section and group is labelled by the heading of its own header");
        assertEquals(List.of("h2", "h3", "h4", "h4", "h3"), document.select(".react4j-section-title")
                                                                    .stream()
                                                                    .map(org.jsoup.nodes.Element::tagName)
                                                                    .toList(),
                     "the outline is h2 > h3 > h4, clamped at h4");
    }

    @Test
    public void testTitleAndSubtitleAreHtmlEscaped()
    {
        String output = this.renderStatic(f -> f.newSection()
                                                .withTitle("<script>alert(1)</script> & \"q\"")
                                                .withSubtitle("<b>sub</b>"));

        assertFalse(output.contains("<script>"), output);
        assertFalse(output.contains("<b>"), output);
        assertTrue(output.contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp;"), output);
    }

    // ---- AC2 admissibility: Page without addSection is what it was

    @Test
    public void testAPageThatNeverCallsAddSectionRendersExactlyAsBefore()
    {
        String output = this.renderStatic(f -> f.newPage()
                                                .addContent(f.newText()
                                                             .addText("body")));

        assertEquals("<div class=\"react4j-page react4j-page-width-default w-100 mx-auto px-3 px-md-4 py-4\">"
                     + "<div class=\"react4j-page-content vstack gap-4\"><span>body</span></div></div>", output);
        assertFalse(output.contains("section"), output);
    }

    @Test
    public void testAPageSectionIsAnOrdinaryContentBlockOfThePage()
    {
        String output = this.renderStatic(f -> f.newPage()
                                                .addSection(s -> s.addContent(f.newText()
                                                                               .addText("in section")))
                                                .addContent(f.newText()
                                                             .addText("after")));

        assertTrue(output.contains("<div class=\"react4j-page-content vstack gap-4\"><section class=\"react4j-section card\""), output);
        assertTrue(output.endsWith("</section><span>after</span></div></div>"), output);
    }

    // ---- AC8: UI context ids

    private static List<String> contextIdsOf(JsonNode root)
    {
        List<String> ids = new ArrayList<>();
        collectContextIds(root, ids);
        return ids;
    }

    private static void collectContextIds(JsonNode node, List<String> ids)
    {
        if (node.isObject() && node.hasNonNull("uiContextData"))
        {
            ids.add(node.get("uiContextData")
                        .path("contextId")
                        .asText());
        }
        node.forEach(child -> collectContextIds(child, ids));
    }

    private static Form formWithContext(org.omnaest.react4j.domain.UIComponentFactory f)
    {
        return f.newForm()
                .withUIContext((form, uiContext, data) -> form.addInputField(input -> input.withLabel("Password")
                                                                                           .attachToField(uiContext.getFirstDocument()
                                                                                                                   .getField("pw"))));
    }

    @Test
    public void testWrappingAFormInASectionChangesNoUiContextId()
    {
        List<String> direct = contextIdsOf(this.renderJson(f -> f.newPage()
                                                                 .addContent(formWithContext(f))));
        List<String> inSection = contextIdsOf(this.renderJson(f -> f.newPage()
                                                                    .addSection(s -> s.withTitle("x")
                                                                                      .addContent(formWithContext(f)))));
        List<String> inNestedSections = contextIdsOf(this.renderJson(f -> f.newPage()
                                                                           .addSection(s -> s.addContent(f.newSection()
                                                                                                          .addContent(formWithContext(f))))));

        assertFalse(direct.isEmpty(), "the control: the form really carries a context id");
        assertEquals(direct, inSection, "a section around the form changes no context id");
        assertEquals(direct, inNestedSections, "nor do two nested sections");
        assertFalse(direct.get(0).isEmpty(), "the control carries a real context id, not an empty one: " + direct);
    }
}
