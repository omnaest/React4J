package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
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
 * Plan-372 K3b through the REAL pipeline ({@code RenderingProcessorImpl} for the node, {@link NodeHierarchyStaticRenderer} for the markup):
 * <ul>
 * <li>AC1: the node carries each item's term and either its text or its component, and nothing else; a list without items has an empty {@code items};</li>
 * <li>AC2: the complete static markup of a list with text and component descriptions, of an item without a description and of an empty list, with escaping;</li>
 * <li>the validation: a null or blank term throws, naming the method.</li>
 * </ul>
 */
public class DescriptionListRenderingTest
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

    private JsonNode listNode(UIComponentFactoryFunction root)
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
        if (node.isObject() && "DESCRIPTIONLIST".equals(node.path("type")
                                                            .asText()))
        {
            found.add(node);
        }
        node.forEach(child -> collect(child, found));
    }

    private static List<String> fieldNames(JsonNode node)
    {
        List<String> names = new ArrayList<>();
        node.fieldNames()
            .forEachRemaining(names::add);
        return names;
    }

    @Test
    public void testTheNodeCarriesTheTermAndEitherTheTextOrTheComponentOfEachItemInOrder()
    {
        JsonNode node = this.listNode(factory -> factory.newDescriptionList()
                                                        .addItem("Name", "Pumpwerk GmbH")
                                                        .addItem("Status", factory.newText()
                                                                                  .addText("active"))
                                                        .addItem("Fax", (String) null));

        JsonNode items = node.get("items");
        assertEquals(3, items.size());
        assertEquals(List.of("term", "description"), fieldNames(items.get(0)));
        assertEquals(List.of("term", "content"), fieldNames(items.get(1)));
        assertEquals("TEXT", items.get(1)
                                  .get("content")
                                  .get("type")
                                  .asText());
        assertEquals(List.of("term"), fieldNames(items.get(2)), "an item without a description carries neither field");
    }

    @Test
    public void testAListWithoutItemsHasAnEmptyItemsArray()
    {
        JsonNode node = this.listNode(factory -> factory.newDescriptionList());

        assertTrue(node.get("items")
                       .isArray());
        assertEquals(0, node.get("items")
                            .size());
    }

    @Test
    public void testTheStaticMarkupIsComplete()
    {
        String html = this.renderStatic(factory -> factory.newDescriptionList()
                                                          .addItem("Name", "Pumpwerk GmbH")
                                                          .addItem("Status", factory.newText()
                                                                                    .addText("active"))
                                                          .addItem("Fax", (String) null));

        assertTrue(html.contains("<dl class=\"react4j-description-list row gx-0 mb-0\">"
                                 + "<dt class=\"col-sm-4 pe-sm-3 text-break text-body-secondary fw-normal\">Name</dt><dd class=\"col-sm-8 mb-2 text-break\">Pumpwerk GmbH</dd>"
                                 + "<dt class=\"col-sm-4 pe-sm-3 text-break text-body-secondary fw-normal\">Status</dt><dd class=\"col-sm-8 mb-2 text-break\"><span>active</span></dd>"
                                 + "<dt class=\"col-sm-4 pe-sm-3 text-break text-body-secondary fw-normal\">Fax</dt><dd class=\"col-sm-8 mb-2 text-break\"></dd></dl>"),
                   html);
    }

    @Test
    public void testAnEmptyListRendersAnEmptyDl()
    {
        String html = this.renderStatic(factory -> factory.newDescriptionList());

        assertTrue(html.contains("<dl class=\"react4j-description-list row gx-0 mb-0\"></dl>"), html);
    }

    @Test
    public void testTextsAreEscaped()
    {
        String html = this.renderStatic(factory -> factory.newDescriptionList()
                                                          .addItem("<b>T</b>", "a & b"));

        assertFalse(html.contains("<b>T</b>"));
        assertTrue(html.contains("&lt;b&gt;T&lt;/b&gt;"), html);
        assertTrue(html.contains(">a &amp; b<"), html);
    }

    @Test
    public void testANullOrBlankTermThrowsNamingTheMethodForBothOverloads()
    {
        for (String term : new String[] {null, "", "   "})
        {
            assertThrows(IllegalArgumentException.class, () -> this.serviceWith(factory -> factory.newDescriptionList()
                                                                                                  .addItem(term, "x")));
            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> this.serviceWith(factory -> factory.newDescriptionList()
                                                                                                                                       .addItem(term,
                                                                                                                                                factory.newText())));
            assertTrue(exception.getMessage()
                                .contains("DescriptionList.addItem"),
                       exception.getMessage());
        }
    }
}
