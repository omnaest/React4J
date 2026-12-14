package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.component.emptystate.EmptyState;
import org.omnaest.react4j.component.form.internal.factory.FormFactory;
import org.omnaest.react4j.component.table.internal.factory.TableFactory;
import org.omnaest.react4j.domain.Icon.StandardIcon;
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
 * Plan-372 K5 through the REAL pipeline ({@code RenderingProcessorImpl} for the node, {@link NodeHierarchyStaticRenderer} for the markup):
 * <ul>
 * <li>AC1: the node carries each field only when it was set; a null text or icon unsets it; a null action is ignored and a second action replaces the first;</li>
 * <li>AC2: the complete static markup of a full empty state, of a title-only one and of an empty one, with escaping.</li>
 * </ul>
 */
public class EmptyStateRenderingTest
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
                generator.writeObject(value.isPresent() ? value.get() : null);
            }
        });
        return new ObjectMapper().registerModule(module)
                                 .configure(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
    }

    private ReactUIServiceImpl serviceWith(UIComponentFactoryFunction root)
    {
        ReactUIServiceImpl uiService = new ReactUIServiceImpl() {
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
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(root));
        return uiService;
    }

    private String renderStatic(UIComponentFactoryFunction root)
    {
        return this.serviceWith(root)
                   .renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML)
                   .replaceAll(">\\s+<", "><");
    }

    private JsonNode emptyStateNode(UIComponentFactoryFunction root)
    {
        List<JsonNode> found = new ArrayList<>();
        collect(this.mapper.valueToTree(this.serviceWith(root)
                                            .resolveDefaultNodeHierarchy()
                                            .getRoot()),
                found);
        assertEquals(1, found.size());
        return found.get(0);
    }

    private static void collect(JsonNode node, List<JsonNode> found)
    {
        if (node.isObject() && "EMPTYSTATE".equals(node.path("type")
                                                       .asText()))
        {
            found.add(node);
        }
        node.forEach(child -> collect(child, found));
    }

    private static UIComponentFactoryFunction emptyState(java.util.function.Consumer<EmptyState> filler)
    {
        return factory ->
        {
            EmptyState emptyState = factory.newEmptyState();
            filler.accept(emptyState);
            return emptyState;
        };
    }

    private static List<String> fieldNames(JsonNode node)
    {
        List<String> names = new ArrayList<>();
        node.fieldNames()
            .forEachRemaining(names::add);
        names.removeIf(name -> List.of("target", "location", "id", "uiContextIds", "uiContextData").contains(name));
        return names;
    }

    @Test
    public void testAFullEmptyStateCarriesEveryField()
    {
        JsonNode node = this.emptyStateNode(factory -> factory.newEmptyState()
                                                              .withIcon(StandardIcon.ADD)
                                                              .withTitle("No pumps yet")
                                                              .withText("Add a pump to start monitoring it.")
                                                              .withAction(factory.newText()
                                                                                 .addText("Add pump")));

        assertEquals("plus", node.get("icon")
                                 .asText());
        assertTrue(node.has("title"));
        assertTrue(node.has("text"));
        assertEquals("TEXT", node.get("action")
                                 .get("type")
                                 .asText());
    }

    @Test
    public void testAnEmptyEmptyStateCarriesNoFieldAtAll()
    {
        assertEquals(List.of("type"), fieldNames(this.emptyStateNode(emptyState(emptyState ->
        {
        }))));
    }

    @Test
    public void testEachFieldAloneIsPresentAndNullUnsetsIt()
    {
        assertEquals(List.of("type", "icon"), fieldNames(this.emptyStateNode(emptyState(emptyState -> emptyState.withIcon(StandardIcon.ADD)))));
        assertEquals(List.of("type", "title"), fieldNames(this.emptyStateNode(emptyState(emptyState -> emptyState.withTitle("T")))));
        assertEquals(List.of("type", "text"), fieldNames(this.emptyStateNode(emptyState(emptyState -> emptyState.withText("X")))));
        assertEquals(List.of("type", "action"), fieldNames(this.emptyStateNode(factory -> factory.newEmptyState()
                                                                                                 .withAction(factory.newText()
                                                                                                                    .addText("A")))));

        assertEquals(List.of("type"), fieldNames(this.emptyStateNode(emptyState(emptyState -> emptyState.withIcon(StandardIcon.ADD)
                                                                                                        .withTitle("T")
                                                                                                        .withText("X")
                                                                                                        .withIcon(null)
                                                                                                        .withTitle(null)
                                                                                                        .withText(null)))));
    }

    @Test
    public void testANullActionIsIgnoredAndASecondActionReplacesTheFirst()
    {
        JsonNode kept = this.emptyStateNode(factory -> factory.newEmptyState()
                                                              .withAction(factory.newText()
                                                                                 .addText("first"))
                                                              .withAction(null));
        JsonNode replaced = this.emptyStateNode(factory -> factory.newEmptyState()
                                                                  .withAction(factory.newText()
                                                                                     .addText("first"))
                                                                  .withAction(factory.newParagraph()
                                                                                     .addText("second")));

        assertEquals("TEXT", kept.get("action")
                                 .get("type")
                                 .asText());
        assertEquals("PARAGRAPH", replaced.get("action")
                                          .get("type")
                                          .asText());
    }

    @Test
    public void testTheStaticMarkupOfAFullEmptyStateIsComplete()
    {
        String html = this.renderStatic(factory -> factory.newEmptyState()
                                                          .withIcon(StandardIcon.ADD)
                                                          .withTitle("No pumps yet")
                                                          .withText("Add a pump to start monitoring it.")
                                                          .withAction(factory.newText()
                                                                             .addText("Add pump")));

        assertTrue(html.contains("<div class=\"react4j-empty-state d-flex flex-column align-items-center text-center gap-2 py-4 px-3\">"
                                 + "<span class=\"react4j-empty-state-icon text-body-secondary fs-2\"><i class=\"fas fa-plus react4j-empty-state-glyph\" aria-hidden=\"true\"></i></span>"
                                 + "<p class=\"react4j-empty-state-title fs-5 fw-semibold m-0\">No pumps yet</p>"
                                 + "<p class=\"react4j-empty-state-text text-body-secondary m-0\">Add a pump to start monitoring it.</p>"
                                 + "<div class=\"react4j-empty-state-action mt-2\"><span>Add pump</span></div></div>"),
                   html);
    }

    @Test
    public void testATitleOnlyAndAnEmptyEmptyStateRenderOnlyWhatWasSet()
    {
        String titleOnly = this.renderStatic(emptyState(emptyState -> emptyState.withTitle("Nothing here")));
        String empty = this.renderStatic(emptyState(emptyState ->
        {
        }));

        assertTrue(titleOnly.contains("py-4 px-3\"><p class=\"react4j-empty-state-title fs-5 fw-semibold m-0\">Nothing here</p></div>"), titleOnly);
        for (String absent : List.of("empty-state-icon", "empty-state-text", "empty-state-action"))
        {
            assertFalse(titleOnly.contains(absent), absent + ": " + titleOnly);
        }
        assertTrue(empty.contains("py-4 px-3\"></div>"), empty);
    }

    @Test
    public void testTextsAreEscaped()
    {
        String html = this.renderStatic(emptyState(emptyState -> emptyState.withTitle("<b>T</b>")
                                                                           .withText("a & b")));

        assertFalse(html.contains("<b>T</b>"));
        assertTrue(html.contains("&lt;b&gt;T&lt;/b&gt;"), html);
        assertTrue(html.contains(">a &amp; b<"), html);
    }
}
