package org.omnaest.react4j.tablerowactionseam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
 * Plan-372 K2: the event round trip of the action menus of two table rows through the real {@code GET /ui} and {@code POST /ui/event} (MockMvc over the real
 * Spring service graph). Both rows have a menu item "Edit" at index 0 of its own menu; the click of each must fire ITS OWN handler: the menu of a row is
 * located under {@code row<N>/actions}, so two rows never share a {@code Target}.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (see {@code PageEventSeamEndToEndTest}).
 */
@SpringBootTest(classes = TableRowActionsEventSeamEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class TableRowActionsEventSeamEndToEndTest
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
    public void testAClickOnTheMenuItemOfARowReachesThatRowsHandlerOnly() throws Exception
    {
        AtomicInteger firstRowClicks = new AtomicInteger();
        AtomicInteger secondRowClicks = new AtomicInteger();
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPage()
                                                                                                   .withTitle("Row actions seam")
                                                                                                   .addSection(section -> section.withTitle("Pumps")
                                                                                                                                 .addContent(factory.newTable()
                                                                                                                                                    .withColumnTitles("Pump")
                                                                                                                                                    .addRow(row -> row.addCellContent(f -> f.newText()
                                                                                                                                                                                            .addText("Pump 1"))
                                                                                                                                                                      .withActions("Actions for pump 1",
                                                                                                                                                                                   menu -> menu.addItem(item -> item.withText("Edit")
                                                                                                                                                                                                                    .onClick(firstRowClicks::incrementAndGet))))
                                                                                                                                                    .addRow(row -> row.addCellContent(f -> f.newText()
                                                                                                                                                                                            .addText("Pump 2"))
                                                                                                                                                                      .withActions("Actions for pump 2",
                                                                                                                                                                                   menu -> menu.addItem(item -> item.withText("Edit")
                                                                                                                                                                                                                    .onClick(secondRowClicks::incrementAndGet))))))));

        JsonNode table = this.findByType(OBJECT_MAPPER.readTree(this.renderUI()), "TABLE");
        assertNotNull(table, "the rendered UI must hold the TABLE node");
        Target first = this.editTargetOfRow(table, 0);
        Target second = this.editTargetOfRow(table, 1);
        assertFalse(first.isEmpty(), "the menu item emits a routable target");
        assertNotEquals(first, second, "two rows never share a target");

        JsonNode response = this.click(first);
        assertFalse(response.isNull(), "a click on a row menu item must not return a bare null response body");
        assertEquals(1, firstRowClicks.get(), "the first row's own handler fires");
        assertEquals(0, secondRowClicks.get(), "and not the second row's");

        this.click(second);
        assertEquals(1, firstRowClicks.get(), "the first row's handler is not fired again");
        assertEquals(1, secondRowClicks.get(), "the second row's own handler fires");
    }

    private Target editTargetOfRow(JsonNode table, int rowIndex) throws Exception
    {
        JsonNode item = table.get("rows")
                             .get(rowIndex)
                             .get("actions")
                             .get("items")
                             .get(0);
        return OBJECT_MAPPER.treeToValue(item.get("onClick")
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
