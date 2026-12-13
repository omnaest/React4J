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
        List<String> headingIds = document.select("h2.react4j-section-title")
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

    @Test
    public void testASectionNestedInASectionCarriesLevelTwoAndTheLevelOneLook()
    {
        String output = this.renderStatic(f -> f.newSection()
                                                .addContent(f.newSection()));

        assertTrue(output.contains("<section class=\"react4j-section card\" data-level=\"2\">"), output);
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
