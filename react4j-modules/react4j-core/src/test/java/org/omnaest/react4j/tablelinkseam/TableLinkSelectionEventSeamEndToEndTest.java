package org.omnaest.react4j.tablelinkseam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
 * Plan-372 K2b: the event round trip of the name links of two table rows through the real {@code GET /ui} and {@code POST /ui/event} (MockMvc over the real
 * Spring service graph). Each link marks ITS row as selected in server state; the click must reach that link's own handler (two rows never share a
 * {@code Target}, the link being located under {@code row<N>/cell0}) and the re-rendered table in the response must show that row, and only that row, as
 * selected.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (see {@code PageEventSeamEndToEndTest}).
 */
@SpringBootTest(classes = TableLinkSelectionEventSeamEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class TableLinkSelectionEventSeamEndToEndTest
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
    public void testAClickOnTheNameLinkOfARowReachesThatRowsHandlerAndTheReRenderedRowIsTheSelectedOne() throws Exception
    {
        AtomicInteger selected = new AtomicInteger(1);
        AtomicInteger clicksOnSecond = new AtomicInteger();
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newRerenderingContainer()
                                                                                                   .enableStaticNodeRerendering()
                                                                                                   .withContent(f ->
                                                                                                   {
                                                                                                       var table = f.newTable()
                                                                                                                    .withColumnTitles("Pump");
                                                                                                       for (int number = 1; number <= 3; number++)
                                                                                                       {
                                                                                                           int pump = number;
                                                                                                           table.addRow(row -> row.withSelected(selected.get() == pump)
                                                                                                                                  .addCell(cell -> cell.withLink("Pump " + pump,
                                                                                                                                                                 () ->
                                                                                                                                                                 {
                                                                                                                                                                     selected.set(pump);
                                                                                                                                                                     if (pump == 2)
                                                                                                                                                                     {
                                                                                                                                                                         clicksOnSecond.incrementAndGet();
                                                                                                                                                                     }
                                                                                                                                                                 })));
                                                                                                       }
                                                                                                       return table;
                                                                                                   })));

        JsonNode table = this.findByType(OBJECT_MAPPER.readTree(this.renderUI()), "TABLE");
        assertNotNull(table, "the rendered UI must hold the TABLE node");
        assertEquals(1, this.selectedRows(table)
                            .size(),
                     "the initial server state selects one row");
        assertEquals("[0]", this.selectedRows(table)
                                .toString());
        assertEquals("true", table.get("rows")
                                  .get(0)
                                  .get("cells")
                                  .get(0)
                                  .get("content")
                                  .get("inlineLink")
                                  .asText());

        Target first = this.linkTargetOfRow(table, 0);
        Target second = this.linkTargetOfRow(table, 1);
        assertFalse(first.isEmpty(), "the link emits a routable target");
        assertNotEquals(first, second, "two rows never share a target");

        JsonNode response = this.click(second);

        assertFalse(response.isNull(), "a click on a name link must not return a bare null response body");
        assertEquals(1, clicksOnSecond.get(), "the clicked row's own handler fires");
        assertEquals(2, selected.get());
        JsonNode reRendered = this.findByType(response.get("targetNode"), "TABLE");
        assertNotNull(reRendered, "the response carries the re-rendered table: " + response);
        assertEquals("[1]", this.selectedRows(reRendered)
                                .toString(),
                     "the re-rendered table selects the clicked row and only that row");
        assertTrue(this.mockMvc.perform(get("/ui"))
                               .andReturn()
                               .getResponse()
                               .getContentAsString()
                               .contains("\"selected\":true"),
                   "a fresh GET /ui shows the new selection too");
    }

    private java.util.List<Integer> selectedRows(JsonNode table)
    {
        java.util.List<Integer> selectedRows = new java.util.ArrayList<>();
        for (int index = 0; index < table.get("rows")
                                         .size(); index++)
        {
            JsonNode selected = table.get("rows")
                                     .get(index)
                                     .get("selected");
            if (selected != null && selected.asBoolean())
            {
                selectedRows.add(index);
            }
        }
        return selectedRows;
    }

    private Target linkTargetOfRow(JsonNode table, int rowIndex) throws Exception
    {
        JsonNode link = table.get("rows")
                             .get(rowIndex)
                             .get("cells")
                             .get(0)
                             .get("content");
        return OBJECT_MAPPER.treeToValue(link.get("onClick")
                                             .get("target"),
                                         Target.class);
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

    private JsonNode findByType(JsonNode node, String type)
    {
        if (node == null)
        {
            return null;
        }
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
