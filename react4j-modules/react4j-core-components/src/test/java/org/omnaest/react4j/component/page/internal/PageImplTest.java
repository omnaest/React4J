package org.omnaest.react4j.component.page.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.page.internal.renderer.node.PageNode;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.i18n.UILocale;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.service.internal.component.ComponentContext;
import org.omnaest.react4j.service.internal.component.CompositeImpl;
import org.omnaest.react4j.service.internal.nodes.TextNode;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Algorithmic test of {@link PageImpl} (plan-372 B1, acceptance criteria 1 and 2): the builder API and the node it produces, as the JSON the client reads. No
 * Spring, no mock of an internal collaborator: a real {@link ComponentContext} with a resolver lambda, real child components and a recording
 * {@link RenderingProcessor} lambda that answers a recognisable node per child.
 *
 * @see PageImpl
 */
public class PageImplTest
{
    private static final Location             LOCATION = Location.of("root");

    private final UIComponentFactory          factory  = mock(UIComponentFactory.class);
    private final ComponentContext            context  = new ComponentContext(UILocale.of(java.util.Locale.ENGLISH),
                                                                              (text, location) -> new I18nTextValue(Map.of("DEFAULT", text.getDefaultText())), null,
                                                                              null, () -> this.factory, null);

    private final Map<UIComponent<?>, String> labels   = new IdentityHashMap<>();
    private final List<RenderedChild>         rendered = new ArrayList<>();

    private static class RenderedChild
    {
        private final String   label;
        private final Location location;

        RenderedChild(String label, Location location)
        {
            this.label = label;
            this.location = location;
        }
    }

    private UIComponent<?> child(String label)
    {
        UIComponent<?> child = new CompositeImpl(this.context);
        this.labels.put(child, label);
        return child;
    }

    /**
     * Answers a text node carrying the label of the child it was asked for, and records where it was asked for it.
     */
    private RenderingProcessor processor()
    {
        return (component, parentLocation, data) ->
        {
            String label = this.labels.get(component);
            this.rendered.add(new RenderedChild(label, parentLocation));
            return new TextNode().setTexts(List.of(new I18nTextValue(Map.of("DEFAULT", label))));
        };
    }

    private PageNode render(PageImpl page)
    {
        return (PageNode) page.asRenderer()
                              .render(this.processor(), LOCATION, Optional.empty());
    }

    private static JsonNode textNodeJson(String label)
    {
        return withoutUniversalProperties(toJson(new TextNode().setTexts(List.of(new I18nTextValue(Map.of("DEFAULT", label))))));
    }

    /**
     * The node as the client reads it, without the properties every node has ({@code target}, {@code uiContextIds}, {@code uiContextData}), which are
     * not part of the page contract.
     */
    private static ObjectNode pageContractJson(PageNode node)
    {
        ObjectNode json = (ObjectNode) toJson(node);
        json.remove("target");
        json.remove("uiContextIds");
        json.remove("uiContextData");
        return json;
    }

    private static JsonNode withoutUniversalProperties(JsonNode json)
    {
        if (json instanceof ObjectNode)
        {
            ((ObjectNode) json).remove("target");
            ((ObjectNode) json).remove("uiContextIds");
            ((ObjectNode) json).remove("uiContextData");
        }
        return json;
    }

    @Test
    public void testAMinimalPageHasContentOnlyAndTheDefaultWidth()
    {
        PageImpl page = new PageImpl(this.context);
        page.addContent(this.child("body"));

        ObjectNode json = pageContractJson(this.render(page));

        ObjectNode expected = new ObjectMapper().createObjectNode();
        expected.put("type", "PAGE");
        expected.putNull("title");
        expected.putNull("subtitle");
        expected.put("width", "DEFAULT");
        expected.putNull("actions");
        expected.putArray("content")
                .add(textNodeJson("body"));
        assertEquals(expected, withChildrenWithoutUniversalProperties(json));
    }

    @Test
    public void testAFullPageCarriesTitleSubtitleWidthActionsAndContentInOrder()
    {
        PageImpl page = new PageImpl(this.context);
        page.withTitle("Set up")
            .withSubtitle("Choose a password")
            .withWidth(Page.Width.NARROW)
            .addAction(this.child("action-a"))
            .addAction(this.child("action-b"))
            .addContent(this.child("content-a"))
            .addContent(this.child("content-b"));

        ObjectNode json = pageContractJson(this.render(page));

        ObjectNode expected = new ObjectMapper().createObjectNode();
        expected.put("type", "PAGE");
        expected.set("title", new ObjectMapper().createObjectNode()
                                                .put("DEFAULT", "Set up"));
        expected.set("subtitle", new ObjectMapper().createObjectNode()
                                                   .put("DEFAULT", "Choose a password"));
        expected.put("width", "NARROW");
        expected.putArray("actions")
                .add(textNodeJson("action-a"))
                .add(textNodeJson("action-b"));
        expected.putArray("content")
                .add(textNodeJson("content-a"))
                .add(textNodeJson("content-b"));
        assertEquals(expected, withChildrenWithoutUniversalProperties(json));
    }

    @Test
    public void testContentIsAnEmptyArrayAndActionsAreNullWhenNothingWasAdded()
    {
        ObjectNode json = pageContractJson(this.render(new PageImpl(this.context)));

        assertTrue(json.get("content")
                       .isArray());
        assertEquals(0, json.get("content")
                            .size());
        assertTrue(json.get("actions")
                       .isNull());
        assertTrue(json.get("title")
                       .isNull());
        assertTrue(json.get("subtitle")
                       .isNull());
        assertEquals("DEFAULT", json.get("width")
                                    .asText());
    }

    @Test
    public void testEveryWidthReachesTheNodeUnderItsOwnName()
    {
        for (Page.Width width : Page.Width.values())
        {
            PageImpl page = new PageImpl(this.context);
            page.withWidth(width);

            assertEquals(width.name(), pageContractJson(this.render(page)).get("width")
                                                                          .asText());
        }
    }

    /**
     * Null conventions follow the closest siblings: a null text unsets (like {@code Text#withStyle(null)}), a null component is ignored (like
     * {@code Anker#addComponent(null)}), and a null width is the default.
     */
    @Test
    public void testNullTextsUnsetNullComponentsAreIgnoredAndANullWidthIsTheDefault()
    {
        PageImpl page = new PageImpl(this.context);
        page.withTitle("x")
            .withSubtitle("y")
            .withWidth(Page.Width.WIDE);

        page.withTitle(null)
            .withSubtitle(null)
            .withWidth(null)
            .addAction((UIComponent<?>) null)
            .addContent((UIComponent<?>) null);
        PageNode node = this.render(page);

        assertNull(node.getTitle());
        assertNull(node.getSubtitle());
        assertEquals(Page.Width.DEFAULT, node.getWidth());
        assertNull(node.getActions());
        assertTrue(node.getContent()
                       .isEmpty());
    }

    @Test
    public void testTheFactoryFunctionsReceiveTheFactoryAndTheirComponentIsAddedToTheRightList()
    {
        PageImpl page = new PageImpl(this.context);
        UIComponent<?> action = this.child("action");
        UIComponent<?> content = this.child("content");
        List<UIComponentFactory> received = new ArrayList<>();

        page.addAction(factory ->
        {
            received.add(factory);
            return action;
        })
            .addContent(factory ->
            {
                received.add(factory);
                return content;
            });
        PageNode node = this.render(page);

        assertEquals(List.of(this.factory, this.factory), received);
        assertSame(this.factory, received.get(0));
        assertEquals(1, node.getActions()
                            .size());
        assertEquals(1, node.getContent()
                            .size());
        assertEquals(List.of("action", "content"), this.rendered.stream()
                                                                .map(child -> child.label)
                                                                .collect(Collectors.toList()));
    }

    /**
     * Two child lists, one parent: a child of {@code actions} and a child of {@code content} at the same index must not share a location, or the second
     * would route the first one's events (and, on re-registration, replace its handler). The render walk and the registration walk
     * ({@code getSubComponents}) must agree on every child's location.
     */
    @Test
    public void testActionsAndContentChildrenAtTheSameIndexHaveDistinctLocationsAndBothWalksAgree()
    {
        PageImpl page = new PageImpl(this.context);
        UIComponent<?> action = this.child("action");
        UIComponent<?> content = this.child("content");
        page.addAction(action)
            .addContent(content);

        this.render(page);
        Map<String, List<String>> renderLocations = new java.util.LinkedHashMap<>();
        this.rendered.forEach(child -> renderLocations.put(child.label, child.location.get()));
        Map<String, List<String>> registrationLocations = new java.util.LinkedHashMap<>();
        page.asRenderer()
            .getSubComponents(LOCATION)
            .forEach(subComponent -> registrationLocations.put(this.labels.get(subComponent.getComponent()), subComponent.getParentLocation()
                                                                                                                         .get()));

        assertTrue(!renderLocations.get("action")
                                   .equals(renderLocations.get("content")),
                   renderLocations.toString());
        assertEquals(renderLocations, registrationLocations);
        assertEquals(List.of("root", "actions", "component0"), renderLocations.get("action"));
        assertEquals(List.of("root", "content", "component0"), renderLocations.get("content"));
    }

    @Test
    public void testEverySubComponentIsReachableInRenderOrderActionsFirst()
    {
        PageImpl page = new PageImpl(this.context);
        UIComponent<?> a1 = this.child("a1");
        UIComponent<?> a2 = this.child("a2");
        UIComponent<?> c1 = this.child("c1");
        page.addContent(c1)
            .addAction(a1)
            .addAction(a2);

        List<UIComponent<?>> subComponents = page.asRenderer()
                                                 .getSubComponents(LOCATION)
                                                 .map(UIComponentRenderer.ParentLocationAndComponent::getComponent)
                                                 .collect(Collectors.toList());

        assertEquals(List.of(a1, a2, c1), subComponents);
    }

    @Test
    public void testTheTemplateKeepsEverythingAndSharesNoChildListWithThePage()
    {
        PageImpl page = new PageImpl(this.context);
        page.withTitle("Title")
            .withSubtitle("Sub")
            .withWidth(Page.Width.WIDE)
            .addAction(this.child("action"))
            .addContent(this.child("content"));

        PageImpl templated = (PageImpl) page.asTemplateProvider()
                                            .get();
        templated.addAction(this.child("extra-action"))
                 .addContent(this.child("extra-content"));
        PageNode templatedNode = this.render(templated);
        PageNode originalNode = this.render(page);

        assertEquals("Title", templatedNode.getTitle()
                                           .getLocaleToText()
                                           .get("DEFAULT"));
        assertEquals("Sub", templatedNode.getSubtitle()
                                         .getLocaleToText()
                                         .get("DEFAULT"));
        assertEquals(Page.Width.WIDE, templatedNode.getWidth());
        assertEquals(2, templatedNode.getActions()
                                     .size());
        assertEquals(2, templatedNode.getContent()
                                     .size());
        assertEquals(1, originalNode.getActions()
                                    .size());
        assertEquals(1, originalNode.getContent()
                                    .size());
    }

    private static JsonNode withChildrenWithoutUniversalProperties(ObjectNode json)
    {
        for (String list : List.of("actions", "content"))
        {
            JsonNode children = json.get(list);
            if (children != null && children.isArray())
            {
                children.forEach(PageImplTest::withoutUniversalProperties);
            }
        }
        return json;
    }

    /**
     * The JSON a node is serialised to, field by field as Spring's mapper does. The base node holds an {@code Optional}, which a plain mapper cannot write,
     * so a minimal serializer writes it as its content.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static JsonNode toJson(Node node)
    {
        SimpleModule module = new SimpleModule();
        module.addSerializer(Optional.class, new JsonSerializer<Optional>() {
            @Override
            public void serialize(Optional value, JsonGenerator generator, SerializerProvider provider) throws java.io.IOException
            {
                if (value.isPresent())
                {
                    provider.defaultSerializeValue(value.get(), generator);
                }
                else
                {
                    generator.writeNull();
                }
            }
        });
        return new ObjectMapper().registerModule(module)
                                 .valueToTree(node);
    }
}
