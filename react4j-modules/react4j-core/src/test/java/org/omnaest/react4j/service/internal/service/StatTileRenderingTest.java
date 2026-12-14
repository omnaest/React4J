package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.component.form.internal.factory.FormFactory;
import org.omnaest.react4j.component.stattile.StatTile;
import org.omnaest.react4j.component.stattile.internal.renderer.StatTileRenderer;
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
 * Plan-372 K1 through the REAL pipeline ({@code RenderingProcessorImpl} for the node, {@link NodeHierarchyStaticRenderer} for the markup):
 * <ul>
 * <li>AC1: the node carries each field only when it was set, and no tone for NEUTRAL;</li>
 * <li>AC2: the complete static markup of a full tile, of a tile with only a value and of a tile with an icon only, with escaping;</li>
 * <li>AC3: the tone mapping is total over {@link StatTile.Tone} and each member reaches the caption and the icon.</li>
 * </ul>
 */
public class StatTileRenderingTest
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

    private JsonNode tileNode(UIComponentFactoryFunction root)
    {
        List<JsonNode> tiles = new ArrayList<>();
        collect(this.mapper.valueToTree(this.serviceWith(root)
                                            .resolveDefaultNodeHierarchy()
                                            .getRoot()),
                tiles);
        assertEquals(1, tiles.size());
        return tiles.get(0);
    }

    private static void collect(JsonNode node, List<JsonNode> tiles)
    {
        if (node.isObject() && "STATTILE".equals(node.path("type")
                                                     .asText()))
        {
            tiles.add(node);
        }
        node.forEach(child -> collect(child, tiles));
    }

    private static UIComponentFactoryFunction tile(java.util.function.Consumer<StatTile> filler)
    {
        return factory -> {
            StatTile tile = factory.newStatTile();
            filler.accept(tile);
            return tile;
        };
    }

    @Test
    public void testAFullTileCarriesEveryFieldAndTheToneName()
    {
        JsonNode node = this.tileNode(tile(statTile -> statTile.withLabel("Online")
                                                 .withValue("8")
                                                 .withCaption("+1 since yesterday")
                                                 .withIcon(StandardIcon.TREND_UP)
                                                 .withTone(StatTile.Tone.SUCCESS)));

        assertTrue(node.has("label"));
        assertTrue(node.has("value"));
        assertTrue(node.has("caption"));
        assertEquals("arrow-up", node.get("icon")
                                     .asText());
        assertEquals("SUCCESS", node.get("tone")
                                    .asText());
    }

    @Test
    public void testAnEmptyTileAndANeutralOrNullToneCarryNoFieldAtAll()
    {
        for (StatTile.Tone tone : new StatTile.Tone[] { null, StatTile.Tone.NEUTRAL })
        {
            JsonNode node = this.tileNode(tile(statTile -> statTile.withTone(tone)));

            assertEquals(List.of("type"), fieldNames(node), "tone " + tone);
        }
    }

    @Test
    public void testEachFieldAloneIsPresentAndNullUnsetsIt()
    {
        assertEquals(List.of("type", "label"), fieldNames(this.tileNode(tile(statTile -> statTile.withLabel("L")))));
        assertEquals(List.of("type", "value"), fieldNames(this.tileNode(tile(statTile -> statTile.withValue("V")))));
        assertEquals(List.of("type", "caption"), fieldNames(this.tileNode(tile(statTile -> statTile.withCaption("C")))));
        assertEquals(List.of("type", "icon"), fieldNames(this.tileNode(tile(statTile -> statTile.withIcon(StandardIcon.WARNING)))));
        assertEquals(List.of("type", "tone"), fieldNames(this.tileNode(tile(statTile -> statTile.withTone(StatTile.Tone.DANGER)))));

        assertEquals(List.of("type"),
                     fieldNames(this.tileNode(tile(statTile -> statTile.withLabel("L")
                                                         .withValue("V")
                                                         .withCaption("C")
                                                         .withIcon(StandardIcon.WARNING)
                                                         .withLabel(null)
                                                         .withValue(null)
                                                         .withCaption(null)
                                                         .withIcon(null)))));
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
    public void testTheStaticMarkupOfAFullTileIsComplete()
    {
        String html = this.renderStatic(tile(statTile -> statTile.withLabel("Online")
                                                   .withValue("8")
                                                   .withCaption("+1 since yesterday")
                                                   .withIcon(StandardIcon.TREND_UP)
                                                   .withTone(StatTile.Tone.SUCCESS)));

        assertTrue(html.contains("<div class=\"react4j-stat-tile card h-100\"><div class=\"card-body p-3 vstack gap-1\">"
                                 + "<div class=\"react4j-stat-tile-top d-flex justify-content-between align-items-start gap-2\">"
                                 + "<p class=\"react4j-stat-tile-label text-body-secondary small m-0\">Online</p>"
                                 + "<i class=\"fas fa-arrow-up text-success-emphasis\" aria-hidden=\"true\"></i></div>"
                                 + "<p class=\"react4j-stat-tile-value fs-3 fw-semibold lh-sm m-0\">8</p>"
                                 + "<p class=\"react4j-stat-tile-caption small m-0 text-success-emphasis\">+1 since yesterday</p></div></div>"),
                   html);
    }

    @Test
    public void testAValueOnlyTileRendersOnlyTheValueAndAnIconOnlyTileOnlyTheTopRow()
    {
        String valueOnly = this.renderStatic(tile(statTile -> statTile.withValue("99.8 %")));
        String iconOnly = this.renderStatic(tile(statTile -> statTile.withIcon(StandardIcon.WARNING)));

        assertTrue(valueOnly.contains("<div class=\"card-body p-3 vstack gap-1\"><p class=\"react4j-stat-tile-value fs-3 fw-semibold lh-sm m-0\">99.8 %</p></div></div>"),
                   valueOnly);
        assertFalse(valueOnly.contains("react4j-stat-tile-top"));
        assertFalse(valueOnly.contains("react4j-stat-tile-caption"));
        assertTrue(iconOnly.contains("<div class=\"card-body p-3 vstack gap-1\"><div class=\"react4j-stat-tile-top d-flex justify-content-between align-items-start gap-2\">"
                                     + "<i class=\"fas fa-exclamation-triangle text-body-secondary\" aria-hidden=\"true\"></i></div></div></div>"),
                   iconOnly);
        assertFalse(iconOnly.contains("react4j-stat-tile-value"));
    }

    @Test
    public void testTextsAreEscaped()
    {
        String html = this.renderStatic(tile(statTile -> statTile.withLabel("<b>L</b>")
                                                   .withValue("a & b")));

        assertFalse(html.contains("<b>L</b>"));
        assertTrue(html.contains("&lt;b&gt;L&lt;/b&gt;"), html);
        assertTrue(html.contains(">a &amp; b<"), html);
    }

    @Test
    public void testTheToneMappingIsTotalAndEveryToneReachesTheCaptionAndTheIcon()
    {
        for (StatTile.Tone tone : StatTile.Tone.values())
        {
            String expected = StatTileRenderer.toneClass(tone);
            String html = this.renderStatic(tile(statTile -> statTile.withCaption("c")
                                                       .withIcon(StandardIcon.CHECK)
                                                       .withTone(tone)));

            assertTrue(html.contains("small m-0 " + expected + "\">c</p>"), tone + " caption: " + html);
            assertTrue(html.contains("fa-check " + expected + "\""), tone + " icon: " + html);
        }
        assertEquals("text-body-secondary", StatTileRenderer.toneClass(null));
        assertEquals("text-body-secondary", StatTileRenderer.toneClass(StatTile.Tone.NEUTRAL));
        assertEquals("text-success-emphasis", StatTileRenderer.toneClass(StatTile.Tone.SUCCESS));
        assertEquals("text-warning-emphasis", StatTileRenderer.toneClass(StatTile.Tone.WARNING));
        assertEquals("text-danger-emphasis", StatTileRenderer.toneClass(StatTile.Tone.DANGER));
        assertEquals("text-info-emphasis", StatTileRenderer.toneClass(StatTile.Tone.INFO));
    }

    @Test
    public void testAStaticTileWithAnUnsetToneUsesTheNeutralColour()
    {
        String html = this.renderStatic(tile(statTile -> statTile.withCaption("c")));

        assertTrue(html.contains("small m-0 text-body-secondary\">c</p>"), html);
    }
}
