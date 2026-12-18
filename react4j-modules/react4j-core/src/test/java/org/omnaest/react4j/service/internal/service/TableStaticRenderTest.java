package org.omnaest.react4j.service.internal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.component.table.Table.TableSize;
import org.omnaest.react4j.component.table.internal.factory.TableFactory;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.service.internal.ReactUIServiceImpl;
import org.omnaest.react4j.service.internal.handler.EventHandlerRegistry;
import org.omnaest.react4j.service.internal.service.internal.CustomUIComponentFactoryManager;
import org.omnaest.react4j.service.internal.service.internal.UIComponentFactoryServiceImpl;
import org.omnaest.utils.MapUtils;

/**
 * plan-320 S13 (kanban 3277cf97) static-render parity test for {@code Table}: through the REAL {@link NodeHierarchyStaticRenderer} pipeline, a table with
 * the default options renders exactly as it always did (plan-261 policy criterion 2a, pinned BEFORE the renderer read the options), and a table with a
 * size is wrapped in the {@code table-responsive-<size>} element {@code Table.tsx} wraps it in. The wrapper of the DEFAULT options (responsive, no size)
 * is not rendered statically, by documented design, see {@code Table#withResponsiveness}.
 *
 * @see org.omnaest.react4j.component.table.internal.renderer.TableRendererImpl#manageNodeRenderers(org.omnaest.react4j.domain.rendering.node.NodeRendererRegistry)
 */
public class TableStaticRenderTest
{
    private ReactUIServiceImpl newUiService()
    {
        return new ReactUIServiceImpl() {
            {
                this.eventHandlerRegistry = Mockito.mock(EventHandlerRegistry.class);
                this.nodeHierarchyStaticRenderer = new NodeHierarchyStaticRenderer();
                this.uiComponentFactoryService = new UIComponentFactoryServiceImpl() {
                    {
                        // Table is a custom component, created by its factory: the manager is given exactly that one
                        this.customUIComponentFactoryManager = new CustomUIComponentFactoryManager() {
                            {
                                this.uiComponentFactories = List.of(new TableFactory());
                            }
                        };
                        // like the real resolver, an unset (null) text is resolved into an empty one
                        this.textResolver = (text, location) -> new I18nTextValue(MapUtils.builder()
                                                                                          .put(LocalizedTextResolverService.DEFAULT_LOCALE_KEY,
                                                                                               text == null ? "" : text.getDefaultText())
                                                                                          .build());
                    }
                };
            }
        };
    }

    private String render(ReactUIServiceImpl uiService) throws Exception
    {
        return uiService.renderDefaultNodeHierarchyAsStatic(NodeRenderType.HTML)
                        .replace("\r\n", "\n");
    }

    private ReactUIServiceImpl tableWith(UnaryOperator<Table> options)
    {
        ReactUIServiceImpl uiService = this.newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> options.apply(factory.newTable()
                                                                                                            .withColumnTitles("Col")
                                                                                                            .addRowTextContent(List.of("cell")))));
        return uiService;
    }

    /**
     * Pinned BEFORE the static renderer read the options: the complete output of a table with the default options (policy criterion 2a).
     */
    @Test
    public void testTableWithDefaultOptionsRendersAsItAlwaysDid() throws Exception
    {
        assertEquals("<table class=\"table\">\n\t<thead>\n\t\t<tr>\n\t\t\t\t\t\t<th scope=\"col\">Col</th>\n\t\t</tr>\n\t</thead>\n\t<tbody>\n\t\t<tr>\n\t\t\t<td><span>cell</span></td>\n\t\t</tr>\n\t</tbody>\n</table>",
                     this.render(this.tableWith(table -> table)));
    }

    /**
     * plan-372 K3d: the reflow is a browser decision (matchMedia); a static page has no media queries, so a table that asks for it renders the default table form, byte for
     * byte, for every breakpoint.
     */
    @Test
    public void testStackedBelowDoesNotChangeTheStaticOutput() throws Exception
    {
        String expected = this.render(this.tableWith(table -> table));
        for (org.omnaest.react4j.domain.GridContainer.Breakpoint breakpoint : org.omnaest.react4j.domain.GridContainer.Breakpoint.values())
        {
            assertEquals(expected, this.render(this.tableWith(table -> table.withStackedBelow(breakpoint))), "static output for " + breakpoint);
        }
    }

    /**
     * plan-372 K9 fix round 3: a column that is full width in a stacked record only acts in the stacked form, which a static page never draws (it has no media
     * queries), so the static output is the same with and without a declaration, alone and together with withStackedBelow.
     */
    @Test
    public void testStackedFullWidthColumnsDoNotChangeTheStaticOutput() throws Exception
    {
        String expected = this.render(this.tableWith(table -> table));

        assertEquals(expected, this.render(this.tableWith(table -> table.withStackedFullWidthColumns(0))));
        assertEquals(expected, this.render(this.tableWith(table -> table.withStackedFullWidthColumns(0, 3, 5))));
        assertEquals(expected,
                     this.render(this.tableWith(table -> table.withStackedBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint.MD)
                                                              .withStackedFullWidthColumns(0))));
    }
    /**
     * Table.tsx lines 32-34: a table with a size (and the default responsiveness) is wrapped in {@code div.table-responsive-<size>}.
     */
    @Test
    public void testSizedResponsiveTableIsWrappedInTheSizedResponsiveElement() throws Exception
    {
        String html = this.render(this.tableWith(table -> table.withSize(TableSize.SMALL)));
        String plain = this.render(this.tableWith(table -> table));

        assertEquals("<div class=\"table-responsive-sm\">" + plain + "</div>", html);
    }

    /**
     * Every size maps to its own suffix, the regular size (empty identifier) to none.
     */
    @Test
    public void testEverySizeUsesItsOwnSuffix() throws Exception
    {
        assertTrue(this.render(this.tableWith(table -> table.withSize(TableSize.MEDIUM)))
                       .startsWith("<div class=\"table-responsive-md\"><table"));
        assertTrue(this.render(this.tableWith(table -> table.withSize(TableSize.LARGE)))
                       .startsWith("<div class=\"table-responsive-lg\"><table"));
        assertTrue(this.render(this.tableWith(table -> table.withSize(TableSize.EXTRA_LARGE)))
                       .startsWith("<div class=\"table-responsive-xl\"><table"));
        assertTrue(this.render(this.tableWith(table -> table.withSize(TableSize.EXTRA_EXTRA_LARGE)))
                       .startsWith("<div class=\"table-responsive-xxl\"><table"));
        assertTrue(this.render(this.tableWith(table -> table.withSize(TableSize.REGULAR)))
                       .startsWith("<table"));
    }

    /**
     * Table.tsx line 33: without responsiveness there is no wrapper, whatever the size.
     */
    @Test
    public void testASizedTableWithoutResponsivenessIsNotWrapped() throws Exception
    {
        String html = this.render(this.tableWith(table -> table.withSize(TableSize.SMALL)
                                                               .withDisabledResponsiveness()));

        assertTrue(html.startsWith("<table"), () -> "expected the table without a wrapper in: " + html);
        assertFalse(html.contains("table-responsive"), () -> "expected no responsive class in: " + html);
    }

    /**
     * The documented structural divergence: the default options are responsive with no size, which {@code Table.tsx} wraps in {@code div.table-responsive};
     * the static render has never emitted that wrapper and keeps not emitting it (policy criterion 2a), so an explicit {@code withResponsiveness(true)}
     * renders like the default. Pinned so that the javadoc on {@code Table#withResponsiveness} stays true.
     */
    @Test
    public void testExplicitResponsivenessWithoutASizeRendersLikeTheDefault() throws Exception
    {
        assertEquals(this.render(this.tableWith(table -> table)), this.render(this.tableWith(table -> table.withResponsiveness(true))));
    }

    // ---- plan-372 K2: the options and the row actions, on the static renderer (the unset output is pinned above, before the options existed)

    private static final String HEAD_OPEN = "<table class=\"table";

    /**
     * Density, hover and striped add their classes INSIDE the class attribute of the table, in the order the client writes them (Table.tsx tableClassName).
     */
    @Test
    public void testDensityHoverAndStripedAddTheirClassesInsideTheClassAttribute() throws Exception
    {
        assertTrue(this.render(this.tableWith(table -> table.withDensity(Table.Density.COMPACT)))
                       .startsWith(HEAD_OPEN + " table-sm\">"));
        assertTrue(this.render(this.tableWith(table -> table.withHover(true)))
                       .startsWith(HEAD_OPEN + " table-hover\">"));
        assertTrue(this.render(this.tableWith(table -> table.withStriped(true)))
                       .startsWith(HEAD_OPEN + " table-striped\">"));
        assertTrue(this.render(this.tableWith(table -> table.withDensity(Table.Density.COMPACT)
                                                            .withHover(true)
                                                            .withStriped(true)))
                       .startsWith(HEAD_OPEN + " table-sm table-hover table-striped\">"));
    }

    /**
     * REGULAR, null and false add nothing: the output equals the default one, byte for byte.
     */
    @Test
    public void testRegularDensityNullAndFalseFlagsRenderTheDefaultOutput() throws Exception
    {
        String plain = this.render(this.tableWith(table -> table));

        assertEquals(plain, this.render(this.tableWith(table -> table.withDensity(Table.Density.REGULAR)
                                                                     .withHover(false)
                                                                     .withStriped(false))));
        assertEquals(plain, this.render(this.tableWith(table -> table.withDensity(null))));
    }

    /**
     * Changing only the options leaves the rows and header exactly as they are: the two templates differ in the class attribute only.
     */
    @Test
    public void testAnOptionTableDiffersFromTheDefaultInTheClassAttributeOnly() throws Exception
    {
        String plain = this.render(this.tableWith(table -> table));

        assertEquals(this.withoutIndentation(plain).replace("<table class=\"table\">", "<table class=\"table table-sm table-hover\">"),
                     this.withoutIndentation(this.render(this.tableWith(table -> table.withDensity(Table.Density.COMPACT)
                                                                                      .withHover(true)))));
    }

    /** The second template indents the list lines as written; the default template has always had its first list item indented one level too far. */
    private String withoutIndentation(String html)
    {
        return html.replaceAll(">\\s+<", "><");
    }

    private ReactUIServiceImpl actionTable(boolean secondRowHasActions)
    {
        ReactUIServiceImpl uiService = this.newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newTable()
                                                                                              .withColumnTitles("Col")
                                                                                              .addRow(row -> row.addCellContent(f -> f.newText()
                                                                                                                                      .addText("one"))
                                                                                                                .withActions("Actions for \"one\"",
                                                                                                                             menu -> menu.addItem(item -> item.withText("Edit"))))
                                                                                              .addRow(row ->
                                                                                              {
                                                                                                  row.addCellContent(f -> f.newText()
                                                                                                                           .addText("two"));
                                                                                                  if (secondRowHasActions)
                                                                                                  {
                                                                                                      row.withActions("Actions for two", menu -> menu.addItem(item -> item.withText("Edit")));
                                                                                                  }
                                                                                              })));
        return uiService;
    }

    /**
     * Complete markup of a table with row actions: a visually hidden header cell, a text-end cell with the icon-only toggle (named by the caller, without the
     * menu) per row, and an EMPTY trailing cell for a row that has none.
     */
    @Test
    public void testRowActionsRenderAHiddenHeaderAToggleCellAndAnEmptyCellForARowWithoutActions() throws Exception
    {
        assertEquals("<table class=\"table\">\n\t<thead>\n\t\t<tr>\n\t\t\t<th scope=\"col\">Col</th>\n\t\t\t<th scope=\"col\"><span class=\"visually-hidden\">Actions</span></th>\n"
                     + "\t\t</tr>\n\t</thead>\n\t<tbody>\n\t\t<tr>\n\t\t\t<td><span>one</span></td>\n"
                     + "\t\t\t<td class=\"text-end\"><button type=\"button\" class=\"btn btn-outline-secondary btn-sm\" aria-label=\"Actions for &quot;one&quot;\">"
                     + "<i class=\"fas fa-ellipsis-v react4j-row-actions-glyph\" aria-hidden=\"true\"></i></button></td>\n\t\t</tr>\n"
                     + "\t\t<tr>\n\t\t\t<td><span>two</span></td>\n\t\t\t<td class=\"text-end\"></td>\n\t\t</tr>\n\t</tbody>\n</table>",
                     this.render(this.actionTable(false)));
    }

    @Test
    public void testTheStaticRenderShowsOneToggleCellPerRowThatAskedAndNeverTheMenu() throws Exception
    {
        String html = this.render(this.actionTable(true));

        assertEquals(2, html.split("<button type=\"button\"", -1).length - 1);
        assertFalse(html.contains("dropdown-menu"), html);
        assertFalse(html.contains("Edit"), "the static render has no menu, so no item: " + html);
    }

    // ---- plan-372 K2b: the name link and the selected row (the unset output is pinned above and unchanged)

    private ReactUIServiceImpl rowsTable(UnaryOperator<Table.Row> firstRow, UnaryOperator<Table.Row> secondRow)
    {
        ReactUIServiceImpl uiService = this.newUiService();
        uiService.getOrCreateDefaultRoot(reactUI -> reactUI.addNewComponent(factory -> factory.newTable()
                                                                                              .withColumnTitles("Col")
                                                                                              .addRow(row -> firstRow.apply(row))
                                                                                              .addRow(row -> secondRow.apply(row))));
        return uiService;
    }

    private Table.Row textCell(Table.Row row, String text)
    {
        return row.addCellContent(f -> f.newText()
                                        .addText(text));
    }

    /** Complete markup: the selected row carries table-active, fw-semibold and aria-current, no cell carries a class, the other row nothing. */
    @Test
    public void testTheSelectedRowCarriesTheActiveSemiboldClassesAndTheCurrentMarkAndOnlyThatRow() throws Exception
    {
        assertEquals("<table class=\"table\">\n\t<thead>\n\t\t<tr>\n\t\t\t<th scope=\"col\">Col</th>\n\t\t</tr>\n\t</thead>\n\t<tbody>\n"
                     + "\t\t<tr>\n\t\t\t<td><span>one</span></td>\n\t\t</tr>\n"
                     + "\t\t<tr class=\"table-active fw-semibold\" aria-current=\"true\">\n\t\t\t<td><span>two</span></td>\n\t\t\t<td><span>second cell</span></td>\n\t\t</tr>\n"
                     + "\t</tbody>\n</table>",
                     this.render(this.rowsTable(row -> this.textCell(row, "one"), row -> this.textCell(this.textCell(row.withSelected(true), "two"), "second cell"))));
    }

    @Test
    public void testASelectedRowNeverWritesAriaSelectedAndFalseRendersTheDefaultTemplateOutput() throws Exception
    {
        String html = this.render(this.rowsTable(row -> this.textCell(row.withSelected(true), "one"), row -> this.textCell(row, "two")));

        assertFalse(html.contains("aria-selected"), "aria-selected is not allowed on a table row: " + html);
        assertEquals(this.render(this.rowsTable(row -> this.textCell(row, "one"), row -> this.textCell(row, "two"))),
                     this.render(this.rowsTable(row -> this.textCell(row.withSelected(false), "one"), row -> this.textCell(row, "two"))));
    }

    /** Complete markup of a name link: a BUTTON with the five link tokens, the text, and no handler (a static render has no channel back to the server). */
    @Test
    public void testALinkCellRendersTheInlineLinkButtonWithoutAHandler() throws Exception
    {
        String html = this.render(this.rowsTable(row -> row.addCell(cell -> cell.withLink("Pump <3>", () ->
        {
        })), row -> this.textCell(row, "two")));

        assertEquals("<table class=\"table\">\n\t<thead>\n\t\t<tr>\n\t\t\t\t\t\t<th scope=\"col\">Col</th>\n\t\t</tr>\n\t</thead>\n\t<tbody>\n"
                     + "\t\t<tr>\n\t\t\t<td><button type=\"button\" class=\"btn btn-link p-0 border-0 align-baseline text-start react4j-inline-link\">Pump &lt;3&gt;</button></td>\n\t\t</tr>\n"
                     + "\t\t<tr>\n\t\t\t<td><span>two</span></td>\n\t\t</tr>\n\t</tbody>\n</table>",
                     html);
        assertFalse(html.contains("onclick"), html);
    }

    /**
     * Plan-372 K3c: the name link of the SELECTED row takes `text-body-emphasis` (the primary link colour is under 4.5:1 on the tint of the selected row on the stock
     * sheet), the link of every other row does not, and `Table.tsx`/`Button.tsx` write the same token (`Table.test.tsx`).
     */
    @Test
    public void testOnlyTheLinkOfTheSelectedRowTakesTheBodyEmphasisClass() throws Exception
    {
        String html = this.render(this.rowsTable(row -> row.withSelected(true)
                                                           .addCell(cell -> cell.withLink("Selected", () ->
                                                           {
                                                           })),
                                                 row -> row.addCell(cell -> cell.withLink("Other", () ->
                                                 {
                                                 }))));

        assertTrue(html.contains("react4j-inline-link text-body-emphasis\">Selected</button>"), html);
        assertTrue(html.contains("react4j-inline-link\">Other</button>"), html);
        assertEquals(1, html.split("text-body-emphasis", -1).length - 1, html);
    }
}
