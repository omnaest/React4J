package org.omnaest.react4j.service.internal.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.Stack.Direction;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.service.internal.nodes.StackNode;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;

/**
 * @see StackImpl
 * @author omnaest
 */
public class StackImplTest
{
    private ComponentContext newContext()
    {
        ComponentContext context = mock(ComponentContext.class);
        when(context.getTextResolver()).thenReturn(mock(LocalizedTextResolverService.class));
        return context;
    }

    @Test
    public void testDefaults()
    {
        ComponentContext context = this.newContext();
        StackImpl stack = new StackImpl(context);

        UIComponentRenderer renderer = stack.asRenderer();
        RenderingProcessor renderingProcessor = mock(RenderingProcessor.class);
        Location location = mock(Location.class);

        Node node = renderer.render(renderingProcessor, location, Optional.empty());

        assertEquals("vertical", ((StackNode) node).getDirection());
        assertEquals(0, ((StackNode) node).getGap());
    }

    @Test
    public void testSettersUpdateRenderedNode()
    {
        ComponentContext context = this.newContext();
        StackImpl stack = new StackImpl(context);

        stack.withDirection(Direction.HORIZONTAL);
        stack.withGap(3);

        UIComponentRenderer renderer = stack.asRenderer();
        RenderingProcessor renderingProcessor = mock(RenderingProcessor.class);
        Location location = mock(Location.class);

        Node node = renderer.render(renderingProcessor, location, Optional.empty());

        assertEquals("horizontal", ((StackNode) node).getDirection());
        assertEquals(3, ((StackNode) node).getGap());
    }

    @Test
    public void testFieldsSurviveTemplating()
    {
        ComponentContext context = this.newContext();
        StackImpl stack = new StackImpl(context);
        stack.withDirection(Direction.HORIZONTAL);
        stack.withGap(5);

        StackImpl templated = (StackImpl) stack.asTemplateProvider()
                                               .get();

        UIComponentRenderer renderer = templated.asRenderer();
        RenderingProcessor renderingProcessor = mock(RenderingProcessor.class);
        Location location = mock(Location.class);

        Node node = renderer.render(renderingProcessor, location, Optional.empty());

        assertEquals("horizontal", ((StackNode) node).getDirection());
        assertEquals(5, ((StackNode) node).getGap());
    }

    private StackNode render(StackImpl stack)
    {
        return (StackNode) stack.asRenderer()
                                .render(mock(RenderingProcessor.class), mock(Location.class), Optional.empty());
    }

    /**
     * plan-410 L1, criterion D: a stack that never asked, or asked for {@code false}, has no wrap on the node and no key in the JSON.
     */
    @Test
    public void testWrapIsAbsentFromTheNodeAndTheJsonUnlessAsked() throws Exception
    {
        com.fasterxml.jackson.databind.ObjectMapper mapper = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                                                                                                           .disable(com.fasterxml.jackson.databind.MapperFeature.REQUIRE_HANDLERS_FOR_JAVA8_OPTIONALS)
                                                                                                           .build();
        StackImpl untouched = new StackImpl(this.newContext());
        StackImpl explicitlyFalse = new StackImpl(this.newContext());
        explicitlyFalse.withWrap(true);
        explicitlyFalse.withWrap(false);

        assertEquals(null, this.render(untouched).getWrap());
        assertEquals(null, this.render(explicitlyFalse).getWrap());
        assertEquals(false, mapper.valueToTree(this.render(untouched))
                                  .has("wrap"));
        assertEquals(false, mapper.valueToTree(this.render(explicitlyFalse))
                                  .has("wrap"));
    }

    /**
     * plan-410 L1, criterion R: the value reaches the node (and the JSON the client reads), and survives templating.
     */
    @Test
    public void testWrapReachesTheNodeAndSurvivesTemplating() throws Exception
    {
        StackImpl stack = new StackImpl(this.newContext());
        stack.withDirection(Direction.HORIZONTAL);
        stack.withWrap(true);

        assertEquals(Boolean.TRUE, this.render(stack).getWrap());
        assertEquals(true,
                     com.fasterxml.jackson.databind.json.JsonMapper.builder().disable(com.fasterxml.jackson.databind.MapperFeature.REQUIRE_HANDLERS_FOR_JAVA8_OPTIONALS).build()
                                                                   .valueToTree(this.render(stack))
                                                                   .get("wrap")
                                                                   .asBoolean());
        StackImpl templated = (StackImpl) stack.asTemplateProvider()
                                               .get();
        assertEquals(Boolean.TRUE, this.render(templated).getWrap());
    }

    @Test
    public void testDirectionOfRoundTrip()
    {
        assertEquals(Direction.HORIZONTAL, Direction.of("HORIZONTAL")
                                                    .get());
        assertEquals(Optional.empty(), Direction.of("bogus"));
    }
}
