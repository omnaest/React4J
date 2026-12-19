package org.omnaest.react4j.service.internal.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.service.internal.nodes.GridContainerNode;
import org.omnaest.react4j.service.internal.nodes.GridContainerNode.CellNode;
import org.omnaest.react4j.service.internal.nodes.GridContainerNode.RowNode;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;

/**
 * Goal-1 contract-fidelity test: asserts the {@link GridContainerImpl} builder API ({@code addRow}/{@code addRowContent}/
 * {@code withLinkLocator}/{@code withUnlimitedColumns}) maps onto the produced {@link GridContainerNode} rows/cells,
 * including the default even-split column span.
 *
 * @see GridContainerImpl
 * @author omnaest
 */
public class GridContainerImplTest
{
    private ComponentContext newContext()
    {
        ComponentContext context = mock(ComponentContext.class);
        when(context.getTextResolver()).thenReturn(mock(LocalizedTextResolverService.class));
        return context;
    }

    @Test
    public void testDefaultsHaveEmptyRowsAndLimitedColumns()
    {
        ComponentContext context = this.newContext();
        GridContainerImpl grid = new GridContainerImpl(context);

        Node node = grid.asRenderer()
                        .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty());

        GridContainerNode gridNode = (GridContainerNode) node;
        assertTrue(gridNode.getRows()
                           .isEmpty());
        assertEquals(false, gridNode.isUnlimitedColumns());
    }

    @Test
    public void testAddRowContentDefaultsColumnSpanToFullWidth()
    {
        ComponentContext context = this.newContext();
        GridContainerImpl grid = new GridContainerImpl(context);

        UIComponent<?> content = mock(UIComponent.class);
        grid.addRowContent(content);

        Node node = grid.asRenderer()
                        .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty());

        RowNode row = ((GridContainerNode) node).getRows()
                                                .get(0);
        assertEquals(1, row.getCells()
                           .size());
        assertEquals(12, row.getCells()
                            .get(0)
                            .getColspan());
    }

    @Test
    public void testTwoCellsInARowSplitColumnsEvenly()
    {
        ComponentContext context = this.newContext();
        GridContainerImpl grid = new GridContainerImpl(context);

        grid.addRow(row -> row.addCellContent(mock(UIComponent.class))
                              .addCellContent(mock(UIComponent.class)));

        Node node = grid.asRenderer()
                        .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty());

        List<CellNode> cells = ((GridContainerNode) node).getRows()
                                                         .get(0)
                                                         .getCells();
        assertEquals(2, cells.size());
        assertEquals(6, cells.get(0)
                             .getColspan());
        assertEquals(6, cells.get(1)
                             .getColspan());
    }

    @Test
    public void testExplicitColumnSpanOverridesDefaultSplit()
    {
        ComponentContext context = this.newContext();
        GridContainerImpl grid = new GridContainerImpl(context);

        grid.addRow(row -> row.addCell(cell -> cell.withColumnSpan(4)
                                                   .withContent(mock(UIComponent.class))));

        Node node = grid.asRenderer()
                        .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty());

        assertEquals(4, ((GridContainerNode) node).getRows()
                                                  .get(0)
                                                  .getCells()
                                                  .get(0)
                                                  .getColspan());
    }

    @Test
    public void testCellContentIsRendered()
    {
        ComponentContext context = this.newContext();
        GridContainerImpl grid = new GridContainerImpl(context);
        UIComponent<?> content = mock(UIComponent.class);
        grid.addRowContent(content);

        RenderingProcessor renderingProcessor = mock(RenderingProcessor.class);
        Location location = Location.of("root");
        Node contentNode = mock(Node.class);
        when(renderingProcessor.process(org.mockito.ArgumentMatchers.eq(content), org.mockito.ArgumentMatchers.any())).thenReturn(contentNode);

        Node node = grid.asRenderer()
                        .render(renderingProcessor, location, Optional.empty());

        CellNode cell = ((GridContainerNode) node).getRows()
                                                  .get(0)
                                                  .getCells()
                                                  .get(0);
        assertSame(contentNode, cell.getContent());
    }

    @Test
    public void testWithLinkLocatorAndUnlimitedColumnsMapToNode()
    {
        ComponentContext context = this.newContext();
        GridContainerImpl grid = new GridContainerImpl(context);

        grid.withLinkLocator("my-grid");
        grid.withUnlimitedColumns();

        Node node = grid.asRenderer()
                        .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty());

        GridContainerNode gridNode = (GridContainerNode) node;
        assertEquals("my-grid", gridNode.getLocator());
        assertTrue(gridNode.isUnlimitedColumns());
    }

    /**
     * Plan-372 K3a, pinned BEFORE the change: the serialised cell of a grid that never asks for a breakpoint span or for hiding carries exactly these
     * properties. The two new ones must stay ABSENT then (criterion 2b of the additive-API policy).
     */
    @Test
    public void testTheSerialisedDefaultCellCarriesNeitherSpansNorHiddenBelow() throws Exception
    {
        GridContainerImpl grid = new GridContainerImpl(this.newContext());
        grid.addRow(row -> row.addCell(cell -> cell.withColumnSpan(4)
                                                   .withContent(mock(UIComponent.class))));

        GridContainerNode gridNode = (GridContainerNode) grid.asRenderer()
                                                             .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty());
        com.fasterxml.jackson.databind.JsonNode json = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                                                                                                     .disable(com.fasterxml.jackson.databind.MapperFeature.REQUIRE_HANDLERS_FOR_JAVA8_OPTIONALS)
                                                                                                     .build()
                                                                                                     .valueToTree(gridNode.getRows()
                                                                                                                          .get(0)
                                                                                                                          .getCells()
                                                                                                                          .get(0));

        assertEquals("CELL", json.get("type")
                                 .asText());
        assertEquals(4, json.get("colspan")
                            .asInt());
        assertTrue(json.has("content"));
        org.junit.jupiter.api.Assertions.assertFalse(json.has("spans"), json.toString());
        org.junit.jupiter.api.Assertions.assertFalse(json.has("hiddenBelow"), json.toString());
        org.junit.jupiter.api.Assertions.assertFalse(json.has("hiddenFrom"), json.toString());
    }

    /**
     * Plan-372 K3c: {@code withHiddenFrom} is carried by member name for EVERY breakpoint (the client maps each to {@code d-<bp>-none} through its total
     * function), is absent by default, and {@code null} unsets it.
     */
    @Test
    public void testHiddenFromIsCarriedByMemberNameForEveryBreakpointAndNullUnsetsIt()
    {
        assertEquals(null, this.renderOneCell(c -> c.withColumnSpan(6)).getHiddenFrom());
        for (org.omnaest.react4j.domain.GridContainer.Breakpoint breakpoint : org.omnaest.react4j.domain.GridContainer.Breakpoint.values())
        {
            assertEquals(breakpoint.name(), this.renderOneCell(c -> c.withHiddenFrom(breakpoint)).getHiddenFrom());
        }
        assertEquals(null, this.renderOneCell(c -> c.withHiddenFrom(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD)
                                                    .withHiddenFrom(null))
                               .getHiddenFrom());
        assertEquals(null, this.renderOneCell(c -> c.withHiddenFrom(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD)).getHiddenBelow(),
                     "hiddenFrom does not set hiddenBelow");
    }

    private CellNode renderOneCell(java.util.function.Consumer<org.omnaest.react4j.domain.GridContainer.Cell> filler)
    {
        GridContainerImpl grid = new GridContainerImpl(this.newContext());
        grid.addRow(row -> row.addCell(cell ->
        {
            cell.withContent(mock(UIComponent.class));
            filler.accept(cell);
        }));
        return ((GridContainerNode) grid.asRenderer()
                                        .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty())).getRows()
                                                                                                                       .get(0)
                                                                                                                       .getCells()
                                                                                                                       .get(0);
    }

    @Test
    public void testBreakpointSpansAreCarriedByMemberNameInEnumOrderWhateverTheCallOrder()
    {
        CellNode cell = this.renderOneCell(c -> c.withColumnSpan(org.omnaest.react4j.domain.GridContainer.Breakpoint.LG, 4)
                                                 .withColumnSpan(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD, 6)
                                                 .withColumnSpan(org.omnaest.react4j.domain.GridContainer.Breakpoint.LG, 3));

        assertEquals(List.of("MD", "LG"), List.copyOf(cell.getSpans()
                                                          .keySet()));
        assertEquals(6, cell.getSpans()
                            .get("MD"));
        assertEquals(3, cell.getSpans()
                            .get("LG"),
                     "a second call for the same breakpoint replaces the first");
        assertEquals(12, cell.getColspan(), "the plain colspan is untouched by a breakpoint span");
    }

    @Test
    public void testHiddenBelowIsCarriedByMemberNameAndNullShowsTheCellAgain()
    {
        assertEquals("MD", this.renderOneCell(c -> c.withHiddenBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD)).getHiddenBelow());
        assertEquals(null, this.renderOneCell(c -> c.withHiddenBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD)
                                                    .withHiddenBelow(null))
                               .getHiddenBelow());
    }

    @Test
    public void testACellThatAsksForNeitherHasBothNodeFieldsNull()
    {
        CellNode cell = this.renderOneCell(c ->
        {
        });
        assertEquals(null, cell.getSpans());
        assertEquals(null, cell.getHiddenBelow());
    }

    @Test
    public void testASpanOutsideOneToTwelveAndANullBreakpointThrowNamingTheMethod()
    {
        for (int span : new int[] {0, 13, -1, Integer.MAX_VALUE})
        {
            IllegalArgumentException exception = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                                                                                               () -> this.renderOneCell(c -> c.withColumnSpan(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD,
                                                                                                                                              span)));
            assertTrue(exception.getMessage()
                                .contains("GridContainer.Cell.withColumnSpan(Breakpoint, int)"),
                       exception.getMessage());
        }
        IllegalArgumentException nullBreakpoint = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                                                                                                () -> this.renderOneCell(c -> c.withColumnSpan(null, 4)));
        assertTrue(nullBreakpoint.getMessage()
                                 .contains("GridContainer.Cell.withColumnSpan(Breakpoint, int)"));
        // both ends of the range are accepted
        assertEquals(1, this.renderOneCell(c -> c.withColumnSpan(org.omnaest.react4j.domain.GridContainer.Breakpoint.SM, 1))
                            .getSpans()
                            .get("SM"));
        assertEquals(12, this.renderOneCell(c -> c.withColumnSpan(org.omnaest.react4j.domain.GridContainer.Breakpoint.XXL, 12))
                             .getSpans()
                             .get("XXL"));
    }

    /**
     * The client maps these names to {@code col-<bp>-N} and {@code d-<bp>-block} through one total function ({@code breakpointToken} in Cell.tsx, pinned
     * there over exactly this list): a new member must be added there too, and this test is what says so.
     */
    @Test
    public void testTheBreakpointVocabularyIsTheOneTheClientMapsTotally()
    {
        assertEquals(List.of("SM", "MD", "LG", "XL", "XXL"), java.util.Arrays.stream(org.omnaest.react4j.domain.GridContainer.Breakpoint.values())
                                                                             .map(Enum::name)
                                                                             .collect(java.util.stream.Collectors.toList()));
        for (org.omnaest.react4j.domain.GridContainer.Breakpoint breakpoint : org.omnaest.react4j.domain.GridContainer.Breakpoint.values())
        {
            assertEquals(breakpoint.name(), this.renderOneCell(c -> c.withHiddenBelow(breakpoint))
                                                .getHiddenBelow());
            assertEquals(List.of(breakpoint.name()), List.copyOf(this.renderOneCell(c -> c.withColumnSpan(breakpoint, 5))
                                                                     .getSpans()
                                                                     .keySet()));
        }
    }

    /**
     * plan-410 L1, criterion E: the client maps these names to {@code align-self-*} through one total function ({@code verticalAlignmentToken} in Cell.tsx,
     * pinned there over exactly this list). A new member fails here BY NAME, which says the client mapping is the thing to extend; each member is carried by
     * name, a cell that never asked (or asked for null) carries none, and the key is absent from the JSON then.
     */
    @Test
    public void testTheVerticalAlignmentVocabularyIsTheOneTheClientMapsTotally()
    {
        assertEquals(List.of("TOP", "CENTER", "BOTTOM", "BASELINE", "STRETCH"),
                     java.util.Arrays.stream(org.omnaest.react4j.domain.GridContainer.VerticalAlignment.values())
                                     .map(Enum::name)
                                     .collect(java.util.stream.Collectors.toList()));
        for (org.omnaest.react4j.domain.GridContainer.VerticalAlignment alignment : org.omnaest.react4j.domain.GridContainer.VerticalAlignment.values())
        {
            assertEquals(alignment.name(), this.renderOneCell(c -> c.withVerticalAlignment(alignment))
                                               .getVerticalAlignment(),
                         "member " + alignment + " is not carried to the node by name");
        }
        assertEquals(null, this.renderOneCell(c -> c.withColumnSpan(6)).getVerticalAlignment());
        assertEquals(null, this.renderOneCell(c -> c.withVerticalAlignment(org.omnaest.react4j.domain.GridContainer.VerticalAlignment.TOP)
                                                    .withVerticalAlignment(null))
                               .getVerticalAlignment());
    }

    /**
     * plan-410 L1, criterion D: the serialised cell of a cell that never asked carries no {@code verticalAlignment} key.
     */
    @Test
    public void testTheSerialisedDefaultCellCarriesNoVerticalAlignment()
    {
        com.fasterxml.jackson.databind.JsonNode json = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                                                                                                     .disable(com.fasterxml.jackson.databind.MapperFeature.REQUIRE_HANDLERS_FOR_JAVA8_OPTIONALS).build()
                                                                                                     .valueToTree(this.renderOneCell(c -> c.withColumnSpan(4)));
        org.junit.jupiter.api.Assertions.assertFalse(json.has("verticalAlignment"), json.toString());
        com.fasterxml.jackson.databind.JsonNode aligned = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                                                                                                        .disable(com.fasterxml.jackson.databind.MapperFeature.REQUIRE_HANDLERS_FOR_JAVA8_OPTIONALS)
                                                                                                        .build()
                                                                                                        .valueToTree(this.renderOneCell(c -> c.withVerticalAlignment(org.omnaest.react4j.domain.GridContainer.VerticalAlignment.BASELINE)));
        assertEquals("BASELINE", aligned.get("verticalAlignment")
                                        .asText());
    }

    /**
     * plan-410 L1, criterion R: the alignment survives templating (the cells are shared by the template copy).
     */
    @Test
    public void testVerticalAlignmentSurvivesTemplating()
    {
        GridContainerImpl grid = new GridContainerImpl(this.newContext());
        grid.addRow(row -> row.addCell(cell -> cell.withVerticalAlignment(org.omnaest.react4j.domain.GridContainer.VerticalAlignment.CENTER)
                                                   .withContent(mock(UIComponent.class))));
        GridContainerImpl templated = (GridContainerImpl) grid.asTemplateProvider()
                                                              .get();

        assertEquals("CENTER", ((GridContainerNode) templated.asRenderer()
                                                             .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty())).getRows()
                                                                                                                                            .get(0)
                                                                                                                                            .getCells()
                                                                                                                                            .get(0)
                                                                                                                                            .getVerticalAlignment());
    }

    @Test
    public void testSpansAndHiddenBelowSurviveTemplating()
    {
        GridContainerImpl grid = new GridContainerImpl(this.newContext());
        grid.addRow(row -> row.addCell(cell -> cell.withColumnSpan(org.omnaest.react4j.domain.GridContainer.Breakpoint.LG, 4)
                                                   .withHiddenBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD)
                                                   .withContent(mock(UIComponent.class))));
        GridContainerImpl templated = (GridContainerImpl) grid.asTemplateProvider()
                                                              .get();

        CellNode cell = ((GridContainerNode) templated.asRenderer()
                                                      .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty())).getRows()
                                                                                                                                     .get(0)
                                                                                                                                     .getCells()
                                                                                                                                     .get(0);
        assertEquals(4, cell.getSpans()
                            .get("LG"));
        assertEquals("MD", cell.getHiddenBelow());
    }

    @Test
    public void testFieldsSurviveTemplating()
    {
        ComponentContext context = this.newContext();
        GridContainerImpl grid = new GridContainerImpl(context);
        grid.addRowContent(mock(UIComponent.class));
        grid.withLinkLocator("my-grid");

        GridContainerImpl templated = (GridContainerImpl) grid.asTemplateProvider()
                                                              .get();

        Node node = templated.asRenderer()
                             .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty());

        GridContainerNode gridNode = (GridContainerNode) node;
        assertEquals(1, gridNode.getRows()
                                .size());
        assertEquals("my-grid", gridNode.getLocator());
    }

    // ---- plan-422 S1 / S2: cell identity and hidden ------------------------------------------------------------------------------------------------

    private static final com.fasterxml.jackson.databind.json.JsonMapper JSON = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                                                                                                                             .disable(com.fasterxml.jackson.databind.MapperFeature.REQUIRE_HANDLERS_FOR_JAVA8_OPTIONALS)
                                                                                                                             .build();

    private GridContainerImpl identifiedGrid(String... identities)
    {
        GridContainerImpl grid = new GridContainerImpl(this.newContext());
        grid.addRow(row ->
        {
            for (String identity : identities)
            {
                row.addCell(cell -> cell.withIdentity(identity)
                                        .withContent(mock(UIComponent.class)));
            }
        });
        return grid;
    }

    private List<List<String>> renderedCellLocations(GridContainerImpl grid)
    {
        RenderingProcessor processor = mock(RenderingProcessor.class);
        grid.asRenderer()
            .render(processor, Location.of("root"), Optional.empty());
        org.mockito.ArgumentCaptor<Location> captor = org.mockito.ArgumentCaptor.forClass(Location.class);
        org.mockito.Mockito.verify(processor, org.mockito.Mockito.atLeast(0))
                           .process(org.mockito.ArgumentMatchers.any(UIComponent.class), captor.capture());
        return captor.getAllValues()
                     .stream()
                     .map(Location::get)
                     .collect(java.util.stream.Collectors.toList());
    }

    private List<List<String>> subComponentLocations(GridContainerImpl grid)
    {
        return grid.asRenderer()
                   .getSubComponents(Location.of("root"))
                   .map(parentLocationAndComponent -> parentLocationAndComponent.getParentLocation()
                                                                                .get())
                   .collect(java.util.stream.Collectors.toList());
    }

    /** AC1.2: the identity is on the node, and a cell without one has no {@code identity} key in the JSON (the default JSON pin is unchanged). */
    @Test
    public void testIdentityIsOnTheNodeAndAbsentFromTheJsonWhenUnset()
    {
        assertEquals("nav-1", this.renderOneCell(c -> c.withIdentity("nav-1")).getIdentity());
        assertEquals(null, this.renderOneCell(c -> c.withIdentity("nav-1")
                                                    .withIdentity(null))
                               .getIdentity());
        com.fasterxml.jackson.databind.JsonNode unset = JSON.valueToTree(this.renderOneCell(c -> c.withColumnSpan(4)));
        org.junit.jupiter.api.Assertions.assertFalse(unset.has("identity"), unset.toString());
        com.fasterxml.jackson.databind.JsonNode unsetAgain = JSON.valueToTree(this.renderOneCell(c -> c.withIdentity("a")
                                                                                                       .withIdentity(null)));
        org.junit.jupiter.api.Assertions.assertFalse(unsetAgain.has("identity"), unsetAgain.toString());
        assertEquals("nav-1", JSON.valueToTree(this.renderOneCell(c -> c.withIdentity("nav-1")))
                                  .get("identity")
                                  .asText());
    }

    /** AC1.2: an identified cell's Location segment is derived from the identity in render AND getSubComponents; an unidentified cell keeps {@code cell<M>}. */
    @Test
    public void testAnIdentifiedCellsLocationSegmentIsDerivedFromItsIdentityInRenderAndInGetSubComponents()
    {
        GridContainerImpl grid = new GridContainerImpl(this.newContext());
        grid.addRow(row -> row.addCell(cell -> cell.withIdentity("a")
                                                   .withContent(mock(UIComponent.class)))
                              .addCell(cell -> cell.withContent(mock(UIComponent.class)))
                              .addCell(cell -> cell.withIdentity("c_3-X")
                                                   .withContent(mock(UIComponent.class))));
        List<List<String>> expected = List.of(List.of("root", "row0", "cell-a"), List.of("root", "row0", "cell1"), List.of("root", "row0", "cell-c_3-X"));

        assertEquals(expected, this.renderedCellLocations(grid));
        assertEquals(expected, this.subComponentLocations(grid));
    }

    /** AC1.2, the point of O2: removing the first cell leaves the kept cell's Location (and so its Targets) where it was; positionally it would shift. */
    @Test
    public void testTheKeptCellsLocationDoesNotShiftWhenASiblingInFrontOfItIsRemoved()
    {
        List<String> before = this.renderedCellLocations(this.identifiedGrid("first", "second"))
                                  .get(1);
        List<String> after = this.renderedCellLocations(this.identifiedGrid("second"))
                                 .get(0);
        assertEquals(List.of("root", "row0", "cell-second"), before);
        assertEquals(before, after);
        assertEquals(this.subComponentLocations(this.identifiedGrid("first", "second"))
                         .get(1),
                     this.subComponentLocations(this.identifiedGrid("second"))
                         .get(0));
    }

    @Test
    public void testAnInvalidIdentityThrowsNamingTheMethod()
    {
        GridContainerImpl grid = new GridContainerImpl(this.newContext());
        grid.addRow(row -> row.addCell(cell ->
        {
            for (String invalid : new String[] {"", "   ", "a b", "a/b", "a.b", "ä", "a".repeat(65)})
            {
                IllegalArgumentException e = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> cell.withIdentity(invalid),
                                                                                           "'" + invalid + "'");
                assertTrue(e.getMessage()
                            .contains("GridContainer.Cell.withIdentity"),
                           e.getMessage());
            }
            cell.withIdentity("a".repeat(64));
            cell.withIdentity("Z_9-a");
        }));
    }

    @Test
    public void testTwoCellsWithTheSameIdentityInOneRowThrowAtRenderNamingTheMethodButNotAcrossRows()
    {
        GridContainerImpl duplicate = this.identifiedGrid("x", "y", "x");
        IllegalStateException e = org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                                                                                () -> duplicate.asRenderer()
                                                                                               .render(mock(RenderingProcessor.class), Location.of("root"),
                                                                                                       Optional.empty()));
        assertTrue(e.getMessage()
                    .contains("withIdentity"),
                   e.getMessage());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, () -> duplicate.asRenderer()
                                                                                                  .getSubComponents(Location.of("root"))
                                                                                                  .count());

        GridContainerImpl twoRows = new GridContainerImpl(this.newContext());
        twoRows.addRow(row -> row.addCell(cell -> cell.withIdentity("x")
                                                      .withContent(mock(UIComponent.class))));
        twoRows.addRow(row -> row.addCell(cell -> cell.withIdentity("x")
                                                      .withContent(mock(UIComponent.class))));
        assertEquals(List.of(List.of("root", "row0", "cell-x"), List.of("root", "row1", "cell-x")), this.renderedCellLocations(twoRows));
    }

    @Test
    public void testIdentityAndHiddenSurviveTemplating()
    {
        GridContainerImpl grid = new GridContainerImpl(this.newContext());
        grid.addRow(row -> row.addCell(cell -> cell.withIdentity("keep")
                                                   .withHidden(true)
                                                   .withContent(mock(UIComponent.class))));
        GridContainerImpl templated = (GridContainerImpl) grid.asTemplateProvider()
                                                              .get();

        CellNode cell = ((GridContainerNode) templated.asRenderer()
                                                      .render(mock(RenderingProcessor.class), Location.of("root"), Optional.empty())).getRows()
                                                                                                                                     .get(0)
                                                                                                                                     .getCells()
                                                                                                                                     .get(0);
        assertEquals("keep", cell.getIdentity());
        assertEquals(Boolean.TRUE, cell.getHidden());
        assertEquals(List.of(List.of("root", "row0", "cell-keep")), this.subComponentLocations(templated));
    }

    /** AC2.2: hidden is absent unless true, false unsets, the JSON carries it only for true. */
    @Test
    public void testHiddenIsAbsentUnlessTrueAndFalseUnsetsIt()
    {
        assertEquals(null, this.renderOneCell(c -> c.withColumnSpan(4)).getHidden());
        assertEquals(Boolean.TRUE, this.renderOneCell(c -> c.withHidden(true)).getHidden());
        assertEquals(null, this.renderOneCell(c -> c.withHidden(true)
                                                    .withHidden(false))
                               .getHidden());
        org.junit.jupiter.api.Assertions.assertFalse(JSON.valueToTree(this.renderOneCell(c -> c.withHidden(false)))
                                                         .has("hidden"));
        assertEquals(true, JSON.valueToTree(this.renderOneCell(c -> c.withHidden(true)))
                               .get("hidden")
                               .asBoolean());
    }
}
