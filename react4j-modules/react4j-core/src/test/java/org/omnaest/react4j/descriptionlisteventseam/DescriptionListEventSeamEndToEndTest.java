package org.omnaest.react4j.descriptionlisteventseam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.domain.raw.DataWithContext;
import org.omnaest.react4j.domain.raw.EventBody;
import org.omnaest.react4j.domain.raw.Target;
import org.omnaest.react4j.service.ReactUIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Plan-372 K3b: the event round trip of components held in the descriptions of a {@code DescriptionList}, through the real {@code GET /ui} and
 * {@code POST /ui/event}. Two items each hold a button, both at child index 0 of their own item; the click of each must fire ITS OWN handler, which is what
 * the segment per item ({@code item<N>/component0}) is for.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (see {@code PageEventSeamEndToEndTest}).
 */
@SpringBootTest(classes = DescriptionListEventSeamEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class DescriptionListEventSeamEndToEndTest
{
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Autowired
    private MockMvc                   mockMvc;

    @Autowired
    private ReactUIService            reactUIService;

    @SpringBootApplication
    @EnableReactUI
    public static class TestApplication
    {
    }

    @Test
    public void testAClickOnTheButtonOfEachItemReachesItsOwnHandlerOnly() throws Exception
    {
        AtomicInteger firstClicks = new AtomicInteger();
        AtomicInteger secondClicks = new AtomicInteger();
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPage()
                                                                                                   .withTitle("Description list seam")
                                                                                                   .addSection(section -> section.withTitle("Partner")
                                                                                                                                 .addContent(factory.newDescriptionList()
                                                                                                                                                    .addItem("Name", "Pumpwerk")
                                                                                                                                                    .addItem("First", factory.newButton()
                                                                                                                                                                             .withName("One")
                                                                                                                                                                             .onClick(firstClicks::incrementAndGet))
                                                                                                                                                    .addItem("Second", factory.newButton()
                                                                                                                                                                              .withName("Two")
                                                                                                                                                                              .onClick(secondClicks::incrementAndGet))))));

        List<JsonNode> buttons = new ArrayList<>();
        this.collect(OBJECT_MAPPER.readTree(this.renderUI()), "BUTTON", buttons);
        assertEquals(2, buttons.size());
        Target first = this.onClickTargetOf(buttons.get(0));
        Target second = this.onClickTargetOf(buttons.get(1));
        assertFalse(first.isEmpty(), "the description button emits a routable target");
        assertFalse(first.equals(second), "the two buttons have targets of their own");

        assertFalse(this.click(first)
                        .isNull(),
                    "a click must not return a bare null response body");
        assertEquals(1, firstClicks.get());
        assertEquals(0, secondClicks.get());

        this.click(second);
        assertEquals(1, firstClicks.get(), "the first handler is not fired again");
        assertEquals(1, secondClicks.get());
    }

    private String renderUI() throws Exception
    {
        return this.mockMvc.perform(get("/ui"))
                           .andExpect(status().isOk())
                           .andReturn()
                           .getResponse()
                           .getContentAsString();
    }

    private JsonNode click(Target target) throws Exception
    {
        EventBody eventBody = new EventBody(target, new DataWithContext("test-context", Collections.emptyMap(), Collections.emptyMap()));
        String responseJson = this.mockMvc.perform(post("/ui/event").contentType(MediaType.APPLICATION_JSON)
                                                                    .content(OBJECT_MAPPER.writeValueAsString(eventBody)))
                                          .andExpect(status().isOk())
                                          .andReturn()
                                          .getResponse()
                                          .getContentAsString();
        return OBJECT_MAPPER.readTree(responseJson);
    }

    private Target onClickTargetOf(JsonNode buttonNode) throws Exception
    {
        return OBJECT_MAPPER.treeToValue(buttonNode.get("onClick")
                                                   .get("target"),
                                         Target.class);
    }

    private void collect(JsonNode node, String type, List<JsonNode> found)
    {
        if (node.isObject() && node.has("type") && type.equals(node.get("type")
                                                                   .asText()))
        {
            found.add(node);
        }
        node.elements()
            .forEachRemaining(child -> this.collect(child, type, found));
    }
}
