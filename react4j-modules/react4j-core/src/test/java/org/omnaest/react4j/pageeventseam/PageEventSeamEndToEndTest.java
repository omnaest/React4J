package org.omnaest.react4j.pageeventseam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.domain.DropTarget.DropEvent;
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
 * Plan-372 B1, acceptance criterion 7: the event round trip of a {@code Page} through the real {@code GET /ui} and {@code POST /ui/event} (MockMvc over the
 * real Spring service graph). A page holds a button in its {@code actions} and a DIFFERENT button in its {@code content}, each first in its own list, so both
 * sit at child index 0. Each click must resolve to and fire ITS OWN handler: the page has two child lists, and a location derived from the index alone would
 * give the two buttons the same {@link Target}.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (it scans {@code org.omnaest.react4j.service} and
 * {@code .component}): a nested {@code @SpringBootApplication} beneath those would be registered into every test context of this module.
 */
@SpringBootTest(classes = PageEventSeamEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class PageEventSeamEndToEndTest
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
    public void testEachButtonOfTheActionsAndOfTheContentFiresItsOwnHandler() throws Exception
    {
        AtomicInteger actionClicks = new AtomicInteger();
        AtomicInteger contentClicks = new AtomicInteger();
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPage()
                                                                                                   .withTitle("Event seam")
                                                                                                   .addAction(factory.newButton()
                                                                                                                     .withName("In the actions")
                                                                                                                     .onClick(actionClicks::incrementAndGet))
                                                                                                   .addContent(factory.newButton()
                                                                                                                      .withName("In the content")
                                                                                                                      .onClick(contentClicks::incrementAndGet))));

        JsonNode page = this.findPageNode(OBJECT_MAPPER.readTree(this.renderUI()));
        assertNotNull(page, "the rendered UI must hold the PAGE node");
        Target actionTarget = this.onClickTargetOf(page.get("actions")
                                                       .get(0));
        Target contentTarget = this.onClickTargetOf(page.get("content")
                                                        .get(0));
        assertNotNull(actionTarget);
        assertNotNull(contentTarget);
        assertNotEquals(actionTarget, contentTarget, "the first button of each list must not share a target");

        JsonNode actionResponse = this.click(actionTarget);
        assertFalse(actionResponse.isNull(), "a click on the action button must not return a bare null response body");
        assertEquals(1, actionClicks.get(), "the action button's own handler fires");
        assertEquals(0, contentClicks.get(), "and not the content button's");

        JsonNode contentResponse = this.click(contentTarget);
        assertFalse(contentResponse.isNull(), "a click on the content button must not return a bare null response body");
        assertEquals(1, actionClicks.get(), "the action handler is not fired again");
        assertEquals(1, contentClicks.get(), "the content button's own handler fires");
    }

    /**
     * The same two-list property for a child whose handler is registered ONLY by the registration walk ({@code manageEventHandler} reached through the page's
     * {@code getSubComponents}): a {@code DropTarget} emits its target at render time but registers no handler there. A {@code Button} registers its handler
     * when it renders, so it does not depend on the page enumerating it; this child does, so omitting either list from the page's sub components makes the
     * drop not reach its handler.
     */
    @Test
    public void testADropTargetOfTheActionsAndOneOfTheContentEachReachTheirOwnHandler() throws Exception
    {
        AtomicReference<DropEvent> actionDrop = new AtomicReference<>();
        AtomicReference<DropEvent> contentDrop = new AtomicReference<>();
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPage()
                                                                                                   .addAction(factory.newDropTarget()
                                                                                                                     .withContent(factory.newParagraph()
                                                                                                                                         .addText("actions"))
                                                                                                                     .onDrop(actionDrop::set))
                                                                                                   .addContent(factory.newDropTarget()
                                                                                                                      .withContent(factory.newParagraph()
                                                                                                                                          .addText("content"))
                                                                                                                      .onDrop(contentDrop::set))));

        JsonNode page = this.findPageNode(OBJECT_MAPPER.readTree(this.renderUI()));
        JsonNode actionNode = page.get("actions")
                                  .get(0);
        JsonNode contentNode = page.get("content")
                                   .get(0);

        this.drop(actionNode, "from-actions");
        assertNotNull(actionDrop.get(), "the drop on the action's drop target must reach a handler");
        assertEquals("from-actions", actionDrop.get()
                                               .getDragId(),
                     "the drop on the action's drop target reaches its own handler");
        assertNull(contentDrop.get(), "and not the content's");

        this.drop(contentNode, "from-content");
        assertNotNull(contentDrop.get(), "the drop on the content's drop target must reach a handler");
        assertEquals("from-content", contentDrop.get()
                                                .getDragId(),
                     "the drop on the content's drop target reaches its own handler");
        assertEquals("from-actions", actionDrop.get()
                                               .getDragId(),
                     "the action's handler is not fired again");
    }

    private void drop(JsonNode dropTargetNode, String dragId) throws Exception
    {
        assertEquals("DROPTARGET", dropTargetNode.get("type")
                                                 .asText());
        Target target = OBJECT_MAPPER.treeToValue(dropTargetNode.get("dropTarget"), Target.class);
        assertFalse(target.isEmpty(), "a drop target with onDrop configured must emit a routable target");
        Map<String, Object> data = new HashMap<>();
        data.put(dropTargetNode.get("dragIdFieldKey")
                               .asText(),
                 dragId);
        data.put(dropTargetNode.get("relationFieldKey")
                               .asText(),
                 "AFTER");
        EventBody eventBody = new EventBody(target, new DataWithContext("test-context", data, Collections.emptyMap()));
        this.mockMvc.perform(post("/ui/event").contentType(MediaType.APPLICATION_JSON)
                                              .content(OBJECT_MAPPER.writeValueAsString(eventBody)))
                    .andExpect(status().isOk());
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

    private JsonNode findPageNode(JsonNode node)
    {
        if (node.isObject() && node.has("type") && "PAGE".equals(node.get("type")
                                                                     .asText()))
        {
            return node;
        }
        Iterator<JsonNode> children = node.elements();
        while (children.hasNext())
        {
            JsonNode found = this.findPageNode(children.next());
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }
}
