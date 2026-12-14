package org.omnaest.react4j.emptystateeventseam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.Iterator;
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
 * Plan-372 K5, acceptance criterion 3: the event round trip of the action of an {@code EmptyState} through the real {@code GET /ui} and
 * {@code POST /ui/event} (MockMvc over the real Spring service graph). The empty state sits inside a section next to a DIFFERENT button that is also at child
 * index 0 of its own list, and the click of each must fire ITS OWN handler: the action is located under {@code action/component0}, a segment of its own.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (see {@code PageEventSeamEndToEndTest}).
 */
@SpringBootTest(classes = EmptyStateEventSeamEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class EmptyStateEventSeamEndToEndTest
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
    public void testAClickOnTheActionOfAnEmptyStateReachesItsOwnHandlerAndNotTheSiblingButtons() throws Exception
    {
        AtomicInteger actionClicks = new AtomicInteger();
        AtomicInteger siblingClicks = new AtomicInteger();
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPage()
                                                                                                   .withTitle("Empty state seam")
                                                                                                   .addSection(section -> section.withTitle("Pumps")
                                                                                                                                 .addContent(factory.newButton()
                                                                                                                                                    .withName("Sibling")
                                                                                                                                                    .onClick(siblingClicks::incrementAndGet))
                                                                                                                                 .addContent(factory.newEmptyState()
                                                                                                                                                    .withTitle("No pumps yet")
                                                                                                                                                    .withAction(factory.newButton()
                                                                                                                                                                       .withName("Add pump")
                                                                                                                                                                       .onClick(actionClicks::incrementAndGet))))));

        JsonNode emptyState = this.findByType(OBJECT_MAPPER.readTree(this.renderUI()), "EMPTYSTATE");
        assertNotNull(emptyState, "the rendered UI must hold the EMPTYSTATE node");
        JsonNode sibling = this.findByType(OBJECT_MAPPER.readTree(this.renderUI()), "BUTTON");
        Target actionTarget = this.onClickTargetOf(emptyState.get("action"));
        Target siblingTarget = this.onClickTargetOf(sibling);
        assertFalse(actionTarget.isEmpty(), "the action emits a routable target");

        JsonNode response = this.click(actionTarget);
        assertFalse(response.isNull(), "a click on the action must not return a bare null response body");
        assertEquals(1, actionClicks.get(), "the action's own handler fires");
        assertEquals(0, siblingClicks.get(), "and not the sibling button's");

        this.click(siblingTarget);
        assertEquals(1, actionClicks.get(), "the action handler is not fired again");
        assertEquals(1, siblingClicks.get(), "the sibling's own handler fires");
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
        assertEquals("BUTTON", buttonNode.get("type")
                                         .asText());
        return OBJECT_MAPPER.treeToValue(buttonNode.get("onClick")
                                                   .get("target"),
                                         Target.class);
    }

    private JsonNode findByType(JsonNode node, String type)
    {
        if (node.isObject() && node.has("type") && type.equals(node.get("type")
                                                                   .asText()))
        {
            return node;
        }
        Iterator<JsonNode> children = node.elements();
        while (children.hasNext())
        {
            JsonNode found = this.findByType(children.next(), type);
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }
}
