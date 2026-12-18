/*******************************************************************************
 * Copyright 2021 Danny Kunz
 * 
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You may obtain a copy
 * of the License at
 * 
 *   http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 ******************************************************************************/
package org.omnaest.react4j.component.table;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import org.omnaest.react4j.domain.Dropdown;
import org.omnaest.react4j.domain.EventHandler;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.domain.support.UIContentHolder;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

public interface Table extends UIComponent<Table>
{
    public Table withColumnTitles(String... titles);

    public Table withColumnTitles(Iterable<String> titles);

    public Table addRow(Consumer<Row> rowConsumer);

    public <UIC extends UIComponent<?>> Table addRowContent(List<UIC> components);

    public Table addRowTextContent(List<String> texts);

    /**
     * Consumes a given element {@link Stream} and creates a new {@link Row} for each element and provides the {@link Row} together with the element in the
     * {@link BiConsumer}
     * 
     * @param elements
     * @param rowAndElementConsumer
     * @return
     */
    public <E> Table addRows(Stream<E> elements, BiConsumer<Row, E> rowAndElementConsumer);

    public <E> Table addRowsTextContent(List<E> elements, Function<E, List<String>> element);

    public static interface Row
    {
        public Row addCell(Consumer<Cell> cellConsumer);

        public Row addCellContent(UIComponentFactoryFunction factory);

        public <E> Row addCells(Stream<E> elements, BiConsumer<Cell, E> cellAndElementConsumer);

        /**
         * Gives the row an action menu: ONE extra last cell, right-aligned, holding an icon-only dropdown (the {@code MORE} icon on a small outline toggle).
         * The caller adds the items to the {@link Dropdown} it is handed. The menu is positioned fixed, so the scrolling wrapper of a
         * {@link Table#withResponsiveness(boolean) responsive} table does not clip it.
         * <p>
         * In a table where at least one row has actions, the header gets a trailing column whose text is visually hidden (the framework label "Actions",
         * translated like every framework text), and every row WITHOUT actions gets an empty trailing cell, so the columns stay aligned. A table without
         * any row action renders exactly as before.
         * <p>
         * The static HTML render shows the toggle cell without the menu (it has no interaction).
         *
         * @param ariaLabel
         *            the accessible name of the toggle, which shows no text (name the row, for example "Actions for pump 3")
         * @param menu
         *            adds the items of the menu; {@code null} adds none
         * @return this
         * @throws IllegalArgumentException
         *             naming {@code Table.Row#withActions} when the aria label is {@code null} or blank
         */
        public Row withActions(String ariaLabel, Consumer<Dropdown> menu);

        /**
         * Marks the row as the selected one: it is drawn with Bootstrap's {@code table-active} background and a semibold weight (so the selection is not shown by colour alone), and carries
         * {@code aria-current="true"}. No border or padding is added, so the text of the selected row stays on the left edge and baseline of the other rows. Default is {@code false}, which renders exactly as before.
         * <p>
         * {@code aria-selected} is deliberately not used: it is not allowed on a plain table row.
         *
         * @param selected
         *            {@code true} for the selected row
         * @return this
         */
        public Row withSelected(boolean selected);
    }

    public static interface Cell extends UIContentHolder<Cell>
    {
        /**
         * Makes the cell content the name of the record as an inline control: a link-styled BUTTON (not an anchor, because it is an action that selects the
         * record) with no padding and no border, so its text sits on the baseline of the neighbouring cells and its left edge on the left edge of the column
         * header. It replaces any content set before.
         * <p>
         * The click reaches the handler through the ordinary event path, like a {@code Button}. The static HTML render shows the control without a handler.
         *
         * @param text
         *            the visible name, translated like every other text
         * @param onClick
         *            what the click does (for example mark the row as {@link Row#withSelected(boolean) selected}); {@code null} renders a control without one
         * @return this
         * @throws IllegalArgumentException
         *             naming {@code Table.Cell#withLink} when the text is {@code null} or blank
         */
        public Cell withLink(String text, EventHandler onClick);
    }

    @Getter
    @RequiredArgsConstructor
    public static enum TableSize
    {
        REGULAR(""), SMALL("sm"), MEDIUM("md"), LARGE("lg"), EXTRA_LARGE("xl"), EXTRA_EXTRA_LARGE("xxl");

        private final String identifier;
    }

    public Table fromCSVResource(String resourcePath);

    public Table fromCSV(String csv);

    /**
     * Chooses the viewport width up to which a responsive table scrolls sideways instead of overflowing: the table is
     * wrapped in a {@code table-responsive-<size>} element. Has an effect only on a table that is
     * {@link #withResponsiveness(boolean) responsive} (the default); {@link TableSize#REGULAR} (the default) and
     * {@code null} choose no size.
     *
     * @param tableSize
     *            the size, or {@code null} to leave it unchanged
     * @return this
     */
    public Table withSize(TableSize tableSize);

    /**
     * Wraps the table in a scrolling element so that it scrolls sideways on a narrow screen instead of overflowing.
     * Default is {@code true}.
     * <p>
     * The two renderers differ in one case. The interactive renderer always wraps a responsive table, with
     * {@code table-responsive} when no {@link #withSize(TableSize) size} is chosen. The static HTML render
     * ({@code NodeRenderType.HTML}) has never wrapped a table without a size, and keeps not doing so, because wrapping
     * the default would change the output of every existing table; it wraps a responsive table that has a size, in
     * {@code table-responsive-<size>}, as the interactive renderer does. So in static output an explicit
     * {@code withResponsiveness(true)} is the same as the default: no wrapper. This is a structural difference of the
     * static render, not a missing field.
     *
     * @param responsive
     *            {@code false} to render the table without the scrolling wrapper
     * @return this
     */
    public Table withResponsiveness(boolean responsive);

    /**
     * @see #withResponsiveness(boolean)
     */
    public Table withDisabledResponsiveness();

    /**
     * How tightly the cells are set: {@link Density#COMPACT} renders {@code table-sm} (half the cell padding), {@link Density#REGULAR} (the default) and
     * {@code null} add nothing.
     *
     * @param density
     *            the density, or {@code null} for the default
     * @return this
     */
    public Table withDensity(Density density);

    /**
     * Highlights the row under the pointer ({@code table-hover}). Default is {@code false}.
     *
     * @param hover
     *            {@code true} to highlight the hovered row
     * @return this
     */
    public Table withHover(boolean hover);

    /**
     * Shades every second body row ({@code table-striped}). Default is {@code false}.
     *
     * @param striped
     *            {@code true} for zebra stripes
     * @return this
     */
    public Table withStriped(boolean striped);

    /**
     * Reflows the table into stacked records below the given breakpoint (plan-372 K3d): at and above the breakpoint the table renders as it always did; below it
     * every row becomes one record that keeps every field, each cell labelled with its column title, the row actions at the record's top right and a selected row
     * still marked. The switch is made by the browser from the viewport width, so only one of the two forms is in the page at a time. Default is {@code null}, no
     * reflow, and the output is then unchanged.
     * <p>
     * Structural difference of the static render: a static HTML page has no media queries and no script, so the static render always writes the table form.
     *
     * @param breakpoint
     *            the first width that shows the table; {@code null} switches the reflow off
     * @return this
     */
    public Table withStackedBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint breakpoint);

    /**
     * Declares columns whose label and value take the <b>whole content width</b> of a stacked record (plan-372 K9 fix round 3). A stacked record
     * ({@link #withStackedBelow(org.omnaest.react4j.domain.GridContainer.Breakpoint) withStackedBelow}) shows the first column as its title line and puts every other column in
     * one of two half-width slots; a long value such as an e-mail address then wraps in the middle of a word. A declared column gets a line of its own (Bootstrap's
     * {@code col-12}) and its label and value use the record's full width; every column that is not declared keeps the two-column layout. Declaring no column leaves the
     * record exactly as it was.
     * <p>
     * Columns are counted from zero, in the order of {@link #withColumnTitles(String...)}. Column {@code 0} is the title line, which already has the whole width, so
     * declaring it changes nothing; an index outside the table, or a negative one, is ignored. Calling the method again replaces the earlier declaration.
     * <p>
     * It has no effect on the table form (at and above the breakpoint) and none without {@code withStackedBelow}. Structural difference of the static render: a static
     * HTML page never shows the stacked form (see {@code withStackedBelow}), so its output is the same with and without a declaration.
     *
     * @param columnIndexes
     *            the zero-based indexes of the columns that are full width in a stacked record; {@code null} or none clears the declaration
     * @return this
     */
    public Table withStackedFullWidthColumns(int... columnIndexes);

    public Table fromDataTable(org.omnaest.utils.table.Table table);

    /**
     * The cell padding of a table. Every member maps to its Bootstrap class through {@link #toCssClass()}, which is total: a new member must say what it renders.
     */
    public static enum Density
    {
        REGULAR, COMPACT;

        /**
         * @return the class this density adds to the table, empty for none
         */
        public String toCssClass()
        {
            return switch (this)
            {
                case REGULAR -> "";
                case COMPACT -> "table-sm";
            };
        }
    }

}
