package org.omnaest.react4j.masterdetailsseam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.component.master.MasterDetails;
import org.omnaest.react4j.domain.UIComponentFactory;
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
 * Plan-372 K3c: {@code MasterDetails#withActivePane} and {@code #withBackAction} through the real {@code GET /ui} and {@code POST /ui/event}. A
 * {@code MasterDetails} is a facade over a {@code GridContainer} of one row and two cells, so the node contract under test is that of those cells
 * ({@code hiddenBelow}) and of the back button ({@code hiddenFrom} on its cell, {@code returnFocusToSelection} on the button), each ABSENT unless asked.
 * <p>
 * The test application lives in a package of its own that {@code @EnableReactUI} does not scan (see {@code PageEventSeamEndToEndTest}).
 */
@SpringBootTest(classes = MasterDetailsEndToEndTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK)
@AutoConfigureMockMvc
public class MasterDetailsEndToEndTest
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

    private JsonNode screen(Consumer<MasterDetails> configure) throws Exception
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory ->
        {
            MasterDetails masterDetails = this.newMasterDetails(factory);
            configure.accept(masterDetails);
            return factory.newPage()
                          .withTitle("Master details seam")
                          .addContent(masterDetails);
        }));
        return OBJECT_MAPPER.readTree(this.renderUI());
    }

    private MasterDetails newMasterDetails(UIComponentFactory factory)
    {
        return factory.newMasterDetails()
                      .withMasterContainer((master, uiContext) -> master.withColumnSpan(7)
                                                                        .withContent(factory.newParagraph()
                                                                                            .addNonTranslatedText("master text")))
                      .withDetailsContainer((details, uiContext) -> details.withColumnSpan(5)
                                                                           .withContent(factory.newParagraph()
                                                                                               .addNonTranslatedText("details text")));
    }

    @Test
    public void testNeverCallingTheNewMethodsLeavesTheGridCellsExactlyAsTheyWere() throws Exception
    {
        JsonNode grid = this.gridOf(this.screen(masterDetails ->
        {
        }));

        JsonNode cells = grid.get("rows")
                             .get(0)
                             .get("cells");
        assertEquals(2, cells.size());
        for (JsonNode cell : cells)
        {
            assertFalse(cell.has("hiddenBelow"), "no hiddenBelow key by default: " + cell);
            assertFalse(cell.has("hiddenFrom"), "no hiddenFrom key by default: " + cell);
            assertFalse(cell.has("spans"), "no spans key by default: " + cell);
            assertEquals("PARAGRAPH", cell.get("content")
                                          .get("type")
                                          .asText(),
                         "the cell holds the application's content itself, no wrapper: " + cell);
        }
        assertEquals(7, cells.get(0)
                             .get("colspan")
                             .asInt());
        assertEquals(5, cells.get(1)
                             .get("colspan")
                             .asInt());
        assertEquals(0, this.collect(grid, "BUTTON").size(), "no back button without withBackAction");
        assertEquals(0, this.collect(grid, "STACK").size(), "no wrapper without withBackAction");
    }

    @Test
    public void testTheActivePaneHidesTheOtherCellBelowMdAndNullShowsBoth() throws Exception
    {
        JsonNode detailsActive = this.gridOf(this.screen(masterDetails -> masterDetails.withActivePane(MasterDetails.Pane.DETAILS)));
        assertEquals("MD", this.cell(detailsActive, 0)
                               .get("hiddenBelow")
                               .asText(),
                     "the master is hidden below md while the details are active");
        assertFalse(this.cell(detailsActive, 1)
                        .has("hiddenBelow"));

        JsonNode masterActive = this.gridOf(this.screen(masterDetails -> masterDetails.withActivePane(MasterDetails.Pane.MASTER)));
        assertFalse(this.cell(masterActive, 0)
                        .has("hiddenBelow"));
        assertEquals("MD", this.cell(masterActive, 1)
                               .get("hiddenBelow")
                               .asText(),
                     "the details are hidden below md while the master is active");

        JsonNode unset = this.gridOf(this.screen(masterDetails -> masterDetails.withActivePane(MasterDetails.Pane.MASTER)
                                                                               .withActivePane(null)));
        assertFalse(this.cell(unset, 0)
                        .has("hiddenBelow"));
        assertFalse(this.cell(unset, 1)
                        .has("hiddenBelow"));
    }

    @Test
    public void testThePaneEnumIsTotalOverItsTwoMembers()
    {
        assertEquals(List.of("MASTER", "DETAILS"), java.util.Arrays.stream(MasterDetails.Pane.values())
                                                                   .map(Enum::name)
                                                                   .toList());
    }

    @Test
    public void testTheBackActionIsAButtonInACellHiddenFromMdAboveTheDetailsAndOnlyWhileTheDetailsAreActive() throws Exception
    {
        AtomicInteger backClicks = new AtomicInteger();
        JsonNode grid = this.gridOf(this.screen(masterDetails -> masterDetails.withActivePane(MasterDetails.Pane.DETAILS)
                                                                              .withBackAction("All partners", backClicks::incrementAndGet)));

        JsonNode detailsContent = this.cell(grid, 1)
                                      .get("content");
        assertEquals("STACK", detailsContent.get("type")
                                            .asText());
        List<JsonNode> buttons = this.collect(grid, "BUTTON");
        assertEquals(1, buttons.size());
        JsonNode button = buttons.get(0);
        assertEquals("All partners", button.get("name")
                                           .get("DEFAULT")
                                           .asText());
        assertEquals("chevron-left", button.get("icon")
                                           .asText());
        assertTrue(button.get("returnFocusToSelection")
                         .asBoolean());
        assertEquals("link", button.get("style")
                                   .asText()
                                   .toLowerCase(),
                     "the back action is a link-styled button (plan-372 K7a1: a filled secondary bar is heavy on a phone)");
        List<JsonNode> nestedCells = this.collect(detailsContent, "CELL");
        assertEquals(1, nestedCells.size());
        assertEquals("MD", nestedCells.get(0)
                                      .get("hiddenFrom")
                                      .asText(),
                     "the back button is hidden from md upwards");
        assertEquals(1, this.collect(detailsContent, "PARAGRAPH").size(), "the details content follows the back button");

        this.click(this.targetOf(button));
        assertEquals(1, backClicks.get(), "the back button fires the application's handler");

        JsonNode masterActive = this.gridOf(this.screen(masterDetails -> masterDetails.withActivePane(MasterDetails.Pane.MASTER)
                                                                                      .withBackAction("All partners", () ->
                                                                                      {
                                                                                      })));
        assertEquals(0, this.collect(masterActive, "BUTTON").size(), "no back button while the master is the active pane");
        assertEquals("PARAGRAPH", this.cell(masterActive, 1)
                                      .get("content")
                                      .get("type")
                                      .asText());
    }

    @Test
    public void testAPlainButtonCarriesNoFocusReturnFlag() throws Exception
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newPage()
                                                                                                   .withTitle("Plain button")
                                                                                                   .addContent(factory.newButton()
                                                                                                                      .withName("Plain")
                                                                                                                      .onClick(() ->
                                                                                                                      {
                                                                                                                      }))));
        List<JsonNode> buttons = this.collect(OBJECT_MAPPER.readTree(this.renderUI()), "BUTTON");
        assertEquals(1, buttons.size());
        assertFalse(buttons.get(0)
                           .has("returnFocusToSelection"),
                    "only the back action sets the flag: " + buttons.get(0));
        assertFalse(buttons.get(0)
                           .has("inlineLink"));
    }

    @Test
    public void testABlankTextOrANullHandlerIsRefusedNamingTheMethod() throws Exception
    {
        this.reactUIService.createDefaultRoot(reactUI -> reactUI.addNewComponent(factory ->
        {
            MasterDetails masterDetails = factory.newMasterDetails();
            for (String text : new String[] {null, "", "   "})
            {
                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> masterDetails.withBackAction(text, () ->
                {
                }));
                assertTrue(exception.getMessage()
                                    .contains("MasterDetails.withBackAction"));
            }
            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> masterDetails.withBackAction("Back", null));
            assertTrue(exception.getMessage()
                                .contains("MasterDetails.withBackAction"));
            return factory.newPage()
                          .withTitle("Refusals");
        }));
        this.renderUI();
    }

    private JsonNode gridOf(JsonNode ui)
    {
        List<JsonNode> grids = this.collect(ui, "CONTAINER");
        assertFalse(grids.isEmpty(), "the facade renders a grid container");
        return grids.get(0);
    }

    private JsonNode cell(JsonNode grid, int index)
    {
        return grid.get("rows")
                   .get(0)
                   .get("cells")
                   .get(index);
    }

    private String renderUI() throws Exception
    {
        return this.mockMvc.perform(get("/ui"))
                           .andExpect(status().isOk())
                           .andReturn()
                           .getResponse()
                           .getContentAsString();
    }

    private void click(Target target) throws Exception
    {
        EventBody eventBody = new EventBody(target, new DataWithContext("test-context", Collections.emptyMap(), Collections.emptyMap()));
        this.mockMvc.perform(post("/ui/event").contentType(MediaType.APPLICATION_JSON)
                                              .content(OBJECT_MAPPER.writeValueAsString(eventBody)))
                    .andExpect(status().isOk());
    }

    private Target targetOf(JsonNode buttonNode) throws Exception
    {
        return OBJECT_MAPPER.treeToValue(buttonNode.get("onClick")
                                                   .get("target"),
                                         Target.class);
    }

    private List<JsonNode> collect(JsonNode root, String type)
    {
        List<JsonNode> found = new ArrayList<>();
        this.collect(root, type, found);
        return found;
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
