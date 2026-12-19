package org.omnaest.react4j.cellidentityeventseam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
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
 * Plan-422 S1 (AC1.3), the event seam of a grid cell's identity: the real {@code GET /ui} and {@code POST /ui/event} (MockMvc over the real Spring service
 * graph). A row holds two identified cells, a button in each. An event removes the FIRST cell; the button of the second cell must then carry exactly the
 * Target it carried before (its Location segment is derived from the identity, not from the position), and a click with that PRE-removal Target must still
 * reach its handler. With a positional Location the kept button would move from {@code cell1} to {@code cell0} and the pre-removal Target would address
 * nothing.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (see {@code PageEventSeamEndToEndTest}).
 */
@SpringBootTest(classes = CellIdentityEventSeamEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class CellIdentityEventSeamEndToEndTest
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
    public void testTheKeptCellsButtonKeepsItsTargetWhenTheFirstCellIsRemovedAndAClickWithTheOldTargetStillFiresItsHandler() throws Exception
    {
        AtomicBoolean firstCellRemoved = new AtomicBoolean(false);
        AtomicInteger keptClicks = new AtomicInteger();
        // the grid sits in a RerenderingContainer: its content is built again from the server state on every re-render, which is how a handler's state change
        // reaches the screen in a real application (the response of the event carries the re-rendered container as targetNode)
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newRerenderingContainer()
                                                                                                   .withContent(f -> f.newGridContainer()
                                                                                                                      .addRow(row ->
                                                                                                                      {
                                                                                                                          if (!firstCellRemoved.get())
                                                                                                                          {
                                                                                                                              row.addCell(cell -> cell.withIdentity("first")
                                                                                                                                                      .withContent(f.newButton()
                                                                                                                                                                    .withName("Remove first")
                                                                                                                                                                    .onClick(() -> firstCellRemoved.set(true))));
                                                                                                                          }
                                                                                                                          row.addCell(cell -> cell.withIdentity("second")
                                                                                                                                                  .withContent(f.newButton()
                                                                                                                                                                .withName("Kept")
                                                                                                                                                                .onClick(keptClicks::incrementAndGet)));
                                                                                                                      }))));

        List<JsonNode> buttonsBefore = this.findAllByType(OBJECT_MAPPER.readTree(this.renderUI()), "BUTTON");
        assertEquals(2, buttonsBefore.size(), "two cells, a button each");
        Target removeTarget = this.onClickTargetOf(buttonsBefore.get(0));
        Target keptTargetBefore = this.onClickTargetOf(buttonsBefore.get(1));

        JsonNode removeResponse = this.click(removeTarget);
        assertFalse(removeResponse.isNull(), "the removing click is served");
        assertEquals(true, firstCellRemoved.get(), "the removing handler fired");

        List<JsonNode> buttonsAfter = this.findAllByType(removeResponse.get("targetNode"), "BUTTON");
        assertEquals(1, buttonsAfter.size(), "the first cell is gone from the re-rendered container");
        Target keptTargetAfter = this.onClickTargetOf(buttonsAfter.get(0));
        assertEquals(keptTargetBefore, keptTargetAfter, "the kept cell's button keeps its Target although its position changed");
        assertEquals(keptTargetBefore, this.onClickTargetOf(this.findAllByType(OBJECT_MAPPER.readTree(this.renderUI()), "BUTTON")
                                                                .get(0)),
                     "and so does a fresh GET /ui");
        JsonNode keptResponse = this.click(keptTargetBefore);
        assertNotNull(keptResponse);
        assertFalse(keptResponse.isNull(), "a click with the pre-removal Target is served and not answered with a bare null");
        assertEquals(1, keptClicks.get(), "the kept button's own handler fires for the pre-removal Target");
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

    private List<JsonNode> findAllByType(JsonNode node, String type)
    {
        List<JsonNode> found = new ArrayList<>();
        if (node.isObject() && node.has("type") && type.equals(node.get("type")
                                                                   .asText()))
        {
            found.add(node);
        }
        Iterator<JsonNode> children = node.elements();
        while (children.hasNext())
        {
            found.addAll(this.findAllByType(children.next(), type));
        }
        return found;
    }
}
