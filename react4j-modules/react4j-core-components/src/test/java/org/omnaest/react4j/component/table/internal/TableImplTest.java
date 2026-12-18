package org.omnaest.react4j.component.table.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.table.Table.Density;
import org.omnaest.react4j.component.table.internal.renderer.node.TableNode;
import org.omnaest.react4j.component.table.internal.renderer.node.TableNode.OptionsNode;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.RenderableUIComponent;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.service.internal.component.ComponentContext;
import org.omnaest.react4j.service.internal.nodes.ButtonNode;
import org.omnaest.react4j.service.internal.nodes.DropdownNode;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;
import org.omnaest.utils.MapUtils;

import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * plan-372 K2: the node of the table options (density, hover, striped) and of the row action menu, and the totality of {@link Density}. The default node is the
 * contract of "absent by default" (the node JSON of a table that never asks is unchanged except for what it always carried).
 *
 * @see TableImpl
 */
public class TableImplTest
{
    private final ObjectMapper mapper = new ObjectMapper().disable(MapperFeature.REQUIRE_HANDLERS_FOR_JAVA8_OPTIONALS);

    private ComponentContext newContext()
    {
        ComponentContext context = mock(ComponentContext.class);
        LocalizedTextResolverService resolver = (text, location) -> new I18nTextValue(MapUtils.builder()
                                                                                              .put(LocalizedTextResolverService.DEFAULT_LOCALE_KEY,
                                                                                                   text == null ? "" : text.getDefaultText())
                                                                                              .build());
        when(context.getTextResolver()).thenReturn(resolver);
        return context;
    }

    private RenderingProcessor selfRenderingProcessor()
    {
        RenderingProcessor renderingProcessor = mock(RenderingProcessor.class);
        when(renderingProcessor.process(any(UIComponent.class), any(Location.class))).thenAnswer(invocation ->
        {
            RenderableUIComponent<?> renderable = (RenderableUIComponent<?>) invocation.getArgument(0);
            return renderable.asRenderer()
                             .render(this.selfRenderingProcessor(), invocation.getArgument(1), Optional.empty());
        });
        return renderingProcessor;
    }

    private TableNode render(TableImpl table)
    {
        return (TableNode) table.asRenderer()
                                .render(this.selfRenderingProcessor(), Location.of("root"), Optional.empty());
    }

    private String optionsJson(TableNode node) throws Exception
    {
        return this.mapper.writeValueAsString(node.getOptions());
    }

    // ---- the options

    @Test
    public void testATableThatNeverAsksHasNoDensityHoverOrStripedOnItsNode() throws Exception
    {
        TableNode node = this.render(new TableImpl(this.newContext()));

        assertEquals("{\"size\":\"\",\"responsive\":true}", this.optionsJson(node));
        assertNull(node.getRowActionsLabel());
        assertFalse(this.mapper.writeValueAsString(node)
                               .contains("rowActionsLabel"));
    }

    @Test
    public void testTheRegularDensityANullDensityAndFalseFlagsLeaveTheNodeAsItIs() throws Exception
    {
        TableNode node = this.render((TableImpl) new TableImpl(this.newContext()).withDensity(Density.REGULAR)
                                                                                 .withDensity(null)
                                                                                 .withHover(false)
                                                                                 .withStriped(false));

        assertEquals("{\"size\":\"\",\"responsive\":true}", this.optionsJson(node));
    }

    @Test
    public void testCompactDensityIsTheEnumNameOnTheNode() throws Exception
    {
        TableNode node = this.render((TableImpl) new TableImpl(this.newContext()).withDensity(Density.COMPACT));

        assertEquals("{\"size\":\"\",\"responsive\":true,\"density\":\"COMPACT\"}", this.optionsJson(node));
    }

    @Test
    public void testHoverAndStripedAreTrueOnTheNodeOnlyWhenSetAndEachIsIndependent() throws Exception
    {
        OptionsNode hover = this.render((TableImpl) new TableImpl(this.newContext()).withHover(true)).getOptions();
        OptionsNode striped = this.render((TableImpl) new TableImpl(this.newContext()).withStriped(true)).getOptions();

        assertEquals(Boolean.TRUE, hover.getHover());
        assertNull(hover.getStriped());
        assertEquals(Boolean.TRUE, striped.getStriped());
        assertNull(striped.getHover());
        assertTrue(this.mapper.writeValueAsString(hover)
                              .contains("\"hover\":true"));
        assertFalse(this.mapper.writeValueAsString(hover)
                               .contains("striped"));
    }

    @Test
    public void testStackedBelowIsTheBreakpointNameOnTheNodeAndAbsentForATableThatNeverAskedOrAskedForNull() throws Exception
    {
        OptionsNode stacked = this.render((TableImpl) new TableImpl(this.newContext()).withStackedBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD))
                                  .getOptions();
        OptionsNode never = this.render(new TableImpl(this.newContext())).getOptions();
        OptionsNode cleared = this.render((TableImpl) new TableImpl(this.newContext()).withStackedBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.LG)
                                                                                      .withStackedBelow(null))
                                  .getOptions();

        assertEquals("MD", stacked.getStackedBelow());
        assertEquals("{\"size\":\"\",\"responsive\":true,\"stackedBelow\":\"MD\"}", this.mapper.writeValueAsString(stacked));
        assertNull(never.getStackedBelow());
        assertFalse(this.mapper.writeValueAsString(never)
                               .contains("stackedBelow"));
        assertNull(cleared.getStackedBelow());
    }

    @Test
    public void testStackedFullWidthColumnsAreTheDistinctAscendingNonNegativeIndexesAndAbsentWhenNoneIsDeclared() throws Exception
    {
        OptionsNode declared = this.render((TableImpl) new TableImpl(this.newContext()).withStackedFullWidthColumns(3, 1, 3, -2, 0))
                                   .getOptions();
        OptionsNode never = this.render(new TableImpl(this.newContext())).getOptions();
        OptionsNode empty = this.render((TableImpl) new TableImpl(this.newContext()).withStackedFullWidthColumns())
                                .getOptions();
        OptionsNode cleared = this.render((TableImpl) new TableImpl(this.newContext()).withStackedFullWidthColumns(2)
                                                                                      .withStackedFullWidthColumns((int[]) null))
                                  .getOptions();
        OptionsNode replaced = this.render((TableImpl) new TableImpl(this.newContext()).withStackedFullWidthColumns(2)
                                                                                       .withStackedFullWidthColumns(4))
                                   .getOptions();

        assertEquals(java.util.List.of(0, 1, 3), declared.getStackedFullWidthColumns());
        assertEquals("{\"size\":\"\",\"responsive\":true,\"stackedFullWidthColumns\":[0,1,3]}", this.mapper.writeValueAsString(declared));
        assertNull(never.getStackedFullWidthColumns());
        assertFalse(this.mapper.writeValueAsString(never)
                               .contains("stackedFullWidthColumns"));
        assertNull(empty.getStackedFullWidthColumns());
        assertNull(cleared.getStackedFullWidthColumns());
        assertEquals(java.util.List.of(4), replaced.getStackedFullWidthColumns());
    }

    @Test
    public void testStackedFullWidthColumnsSurviveTemplating()
    {
        TableImpl table = (TableImpl) new TableImpl(this.newContext()).withStackedBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD)
                                                                      .withStackedFullWidthColumns(3);

        TableNode node = this.render((TableImpl) table.asTemplateProvider()
                                                      .get());

        assertEquals(java.util.List.of(3), node.getOptions()
                                               .getStackedFullWidthColumns());
        assertEquals("MD", node.getOptions()
                               .getStackedBelow());
    }

    @Test
    public void testEveryDensityMapsToAClassTotally()
    {
        for (Density density : Density.values())
        {
            assertNotNull(density.toCssClass(), "density " + density + " must map to a class (the empty string for none)");
        }
        assertEquals("", Density.REGULAR.toCssClass());
        assertEquals("table-sm", Density.COMPACT.toCssClass());
        assertEquals(2, Density.values().length, "a new member must be added to the pinned mapping above and to the client's DENSITY_CLASS");
    }

    @Test
    public void testTheOptionsSurviveTemplating() throws Exception
    {
        TableImpl table = (TableImpl) new TableImpl(this.newContext()).withDensity(Density.COMPACT)
                                                                      .withHover(true)
                                                                      .withStriped(true);

        TableNode node = this.render((TableImpl) table.asTemplateProvider()
                                                      .get());

        assertEquals("{\"size\":\"\",\"responsive\":true,\"density\":\"COMPACT\",\"hover\":true,\"striped\":true}", this.optionsJson(node));
    }

    // ---- the row actions

    @Test
    public void testARowWithActionsCarriesAnIconOnlyRowActionsDropdownWithTheCallersLabelAndItems()
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.addCell(cell ->
        {
        })
                               .withActions("Actions for pump 3", menu -> menu.addItem(item -> item.withText("Edit"))
                                                                              .addItem(item -> item.withText("Delete"))));

        TableNode node = this.render(table);

        DropdownNode dropdown = (DropdownNode) node.getRows()
                                                   .get(0)
                                                   .getActions();
        assertNotNull(dropdown);
        assertEquals(Boolean.TRUE, dropdown.getRowActions());
        assertEquals(StandardIcon.MORE.get(), dropdown.getIcon());
        assertEquals("Actions for pump 3", dropdown.getAriaLabel());
        assertEquals(2, dropdown.getItems()
                                .size());
        assertEquals("Actions", node.getRowActionsLabel()
                                    .getLocaleToText()
                                    .get(LocalizedTextResolverService.DEFAULT_LOCALE_KEY));
    }

    @Test
    public void testOnlyTheRowsThatAskedHaveActionsAndTheTableLabelIsPresentWhenAnyDoes() throws Exception
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.addCell(cell ->
        {
        }));
        table.addRow(row -> row.addCell(cell ->
        {
        })
                               .withActions("Actions for row two", null));

        TableNode node = this.render(table);

        assertNull(node.getRows()
                       .get(0)
                       .getActions());
        assertNotNull(node.getRows()
                          .get(1)
                          .getActions());
        assertNotNull(node.getRowActionsLabel());
        assertFalse(this.mapper.writeValueAsString(node.getRows()
                                                       .get(0))
                               .contains("actions"));
    }

    @Test
    public void testATableWithoutAnyRowActionHasNoActionsKeyAndNoLabelInItsJson() throws Exception
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.addCell(cell ->
        {
        }));

        String json = this.mapper.writeValueAsString(this.render(table));

        assertFalse(json.contains("actions"), json);
        assertFalse(json.contains("rowActionsLabel"), json);
    }

    @Test
    public void testANullOrBlankAriaLabelThrowsAndNamesTheMethod()
    {
        TableImpl table = new TableImpl(this.newContext());
        for (String label : new String[] {null, "", "   "})
        {
            IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class, () -> table.addRow(row -> row.withActions(label, menu ->
            {
            })));
            assertTrue(thrown.getMessage()
                             .contains("Table.Row#withActions"),
                       "the message names the method: " + thrown.getMessage());
        }
    }

    @Test
    public void testTwoRowsGetDistinctMenuLocations()
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.withActions("First", menu -> menu.addItem(item -> item.withText("Edit"))));
        table.addRow(row -> row.withActions("Second", menu -> menu.addItem(item -> item.withText("Edit"))));

        List<String> locations = table.asRenderer()
                                      .getSubComponents(Location.of("root"))
                                      .map(parentAndComponent -> String.join("/", parentAndComponent.getParentLocation()
                                                                                                    .get()))
                                      .toList();

        assertEquals(List.of("root/row0/actions", "root/row1/actions"), locations);
    }

    // ---- the name link and the selected row (K2b)

    @Test
    public void testARowThatNeverAsksIsNotSelectedAndItsJsonHasNoSelectedKey() throws Exception
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.addCell(cell ->
        {
        }));
        table.addRow(row -> row.withSelected(false));

        TableNode node = this.render(table);

        assertNull(node.getRows()
                       .get(0)
                       .getSelected());
        assertNull(node.getRows()
                       .get(1)
                       .getSelected());
        assertFalse(this.mapper.writeValueAsString(node)
                               .contains("selected"));
    }

    @Test
    public void testOnlyTheSelectedRowCarriesSelectedTrueInItsJson() throws Exception
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.withSelected(false));
        table.addRow(row -> row.withSelected(true));

        TableNode node = this.render(table);

        assertNull(node.getRows()
                       .get(0)
                       .getSelected());
        assertEquals(Boolean.TRUE, node.getRows()
                                       .get(1)
                                       .getSelected());
        assertTrue(this.mapper.writeValueAsString(node.getRows()
                                                      .get(1))
                              .contains("\"selected\":true"));
    }

    @Test
    public void testALinkCellRendersAnInlineLinkButtonNodeAndAnOrdinaryCellDoesNot() throws Exception
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.addCell(cell -> cell.withLink("Pump 3", () ->
        {
        })));
        table.addRow(row -> row.addCell(cell ->
        {
        }));

        TableNode node = this.render(table);

        assertNull(node.getRows()
                       .get(1)
                       .getCells()
                       .get(0)
                       .getContent());
        assertFalse(this.mapper.writeValueAsString(node.getRows()
                                                       .get(1))
                               .contains("inlineLink"));

        ButtonNode link = (ButtonNode) node.getRows()
                                           .get(0)
                                           .getCells()
                                           .get(0)
                                           .getContent();
        assertEquals(Boolean.TRUE, link.getInlineLink());
        assertEquals("link", link.getStyle());
        assertEquals("Pump 3", link.getName()
                                   .getLocaleToText()
                                   .get(LocalizedTextResolverService.DEFAULT_LOCALE_KEY));
        assertTrue(this.mapper.writeValueAsString(link)
                              .contains("\"inlineLink\":true"));
    }

    @Test
    public void testANullOrBlankLinkTextThrowsAndNamesTheMethod()
    {
        TableImpl table = new TableImpl(this.newContext());
        for (String text : new String[] {null, "", "   "})
        {
            IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class, () -> table.addRow(row -> row.addCell(cell -> cell.withLink(text, null))));
            assertTrue(thrown.getMessage()
                             .contains("Table.Cell#withLink"),
                       "the message names the method: " + thrown.getMessage());
        }
    }

    @Test
    public void testTwoLinkCellsGetDistinctLocationsPerRowAndCell()
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.addCell(cell -> cell.withLink("One", null)));
        table.addRow(row -> row.addCell(cell -> cell.withLink("Two", null)));

        List<String> locations = table.asRenderer()
                                      .getSubComponents(Location.of("root"))
                                      .map(parentAndComponent -> String.join("/", parentAndComponent.getParentLocation()
                                                                                                    .get()))
                                      .toList();

        assertEquals(List.of("root/row0/cell0", "root/row1/cell0"), locations);
    }

    @Test
    public void testALinkAndTheSelectedFlagSurviveTemplating() throws Exception
    {
        TableImpl table = new TableImpl(this.newContext());
        table.addRow(row -> row.withSelected(true)
                               .addCell(cell -> cell.withLink("Pump 3", null)));

        TableNode node = this.render((TableImpl) table.asTemplateProvider()
                                                      .get());

        assertEquals(Boolean.TRUE, node.getRows()
                                       .get(0)
                                       .getSelected());
        assertEquals(Boolean.TRUE, ((ButtonNode) node.getRows()
                                                     .get(0)
                                                     .getCells()
                                                     .get(0)
                                                     .getContent()).getInlineLink());
    }
}
