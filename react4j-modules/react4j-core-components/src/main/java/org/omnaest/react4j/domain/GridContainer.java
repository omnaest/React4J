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
package org.omnaest.react4j.domain;

import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.omnaest.react4j.domain.TextAlignmentContainer.HorizontalAlignment;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.domain.support.UIContentHolder;

public interface GridContainer extends UIComponent<GridContainer>
{

    public GridContainer addRow(Consumer<Row> rowConsumer);

    public <E> GridContainer addRows(Stream<E> elements, BiConsumer<Row, E> rowConsumer);

    public GridContainer addRowContent(UIComponent<?> component);

    public GridContainer addRowContent(UIComponentFactoryFunction factoryConsumer);

    public GridContainer addRowContent(UIComponentProvider<?> componentProvider);

    public <E> GridContainer addRowsContent(Stream<E> elements, BiFunction<UIComponentFactory, E, UIComponent<?>> factoryConsumer);

    /**
     * The viewport widths a {@link Cell} can react to, the smallest first: from 576 px (sm) over 768 px (md), 992 px (lg) and 1200 px (xl) to 1400 px (xxl).
     * Below sm there is no breakpoint of its own: that is the stacked layout.
     * <p>
     * The node carries the member NAME; the client maps every member to the classes of its breakpoint through one total function ({@code breakpointToken} in
     * {@code Cell.tsx}), pinned over {@link #values()} on both sides.
     */
    public static enum Breakpoint
    {
        SM, MD, LG, XL, XXL
    }

    /**
     * How a {@link Cell} sits on the vertical axis of its row when the cells of the row differ in height: at the top, in the middle, at the bottom, on the
     * text baseline shared with the other cells, or stretched to the height of the row.
     * <p>
     * The node carries the member NAME; the client maps every member to one Bootstrap {@code align-self-*} class through one total function
     * ({@code verticalAlignmentToken} in {@code Cell.tsx}), pinned over {@link #values()} on both sides.
     */
    public static enum VerticalAlignment
    {
        TOP, CENTER, BOTTOM, BASELINE, STRETCH
    }

    public static interface Row extends UIContentHolder<Row>
    {
        public Row addCell(Consumer<Cell> cellConsumer);

        public Row addCellContent(UIComponentFactoryFunction factory);

        public Row addCellContent(UIComponent<?> component);

        public Row addCellContent(UIComponentProvider<?> componentProvider);

        /**
         * Adds a new {@link Cell} for each element in the given {@link Stream} and provides the element together with the {@link Cell} to the
         * {@link BiConsumer}
         * 
         * @param elements
         * @param cellConsumer
         * @return
         */
        public <E> Row addCells(Stream<E> elements, BiConsumer<Cell, E> cellConsumer);

        public default <E> Row addCells(Collection<E> elements, BiConsumer<Cell, E> cellConsumer)
        {
            return this.addCells(Optional.ofNullable(elements)
                                         .orElse(Collections.emptyList())
                                         .stream(),
                                 cellConsumer);
        }

        /**
         * Adds a {@link Cell} spanning the whole row with the given content
         * 
         * @param cellConsumer
         * @return
         */
        @Override
        public Row withContent(UIComponent<?> component);

        /**
         * Similar to {@link #withContent(UIComponent)}
         */
        @Override
        public Row withContent(UIComponentFactoryFunction factoryConsumer);

        /**
         * Similar to {@link #withContent(UIComponent)}
         */
        @Override
        public Row withContent(UIComponentProvider<?> componentProvider);

    }

    public static interface Cell extends UIContentHolder<Cell>
    {
        /**
         * Defines how many columns are spanned within the 12 columns grid system
         * <p>
         * The interactive renderer wraps each row in a Bootstrap {@code row} and each cell in a {@code col-md-N}
         * element, which is what makes the span lay the cells out side by side. The static HTML render
         * ({@code NodeRenderType.HTML}) has never emitted those wrappers: it writes the cells' content one after the
         * other inside the grid container, so the span has no effect there. A cell always has a span (the default is an
         * even share of the 12 columns), so honouring it statically would put wrappers around every cell of every
         * existing grid and change all of their output. This is a structural difference of the static render, not a
         * missing field.
         *
         * @param numberOfColumns
         * @return
         */
        public Cell withColumnSpan(int numberOfColumns);

        /**
         * Defines how many columns of the 12 columns grid the cell spans from the given {@link Breakpoint} upwards; below the smallest breakpoint a cell has
         * a span for, the cells of the row are stacked on top of each other. Several breakpoints can be combined on one cell: {@code withColumnSpan(MD, 6)}
         * and {@code withColumnSpan(LG, 4)} give a cell of half the row from md and a third of it from lg. A second call for the same breakpoint replaces
         * the first.
         * <p>
         * A span for {@link Breakpoint#MD} replaces the md span of {@link #withColumnSpan(int)} (that method IS the md span). Without any breakpoint span
         * the cell is laid out exactly as before.
         * <p>
         * Like {@link #withColumnSpan(int)} this acts on the interactive renderer only; the static HTML render has no row and column wrappers (see there).
         *
         * @param breakpoint
         *            the smallest viewport width from which the span applies, not {@code null}
         * @param numberOfColumns
         *            1 to 12
         * @return this
         * @throws IllegalArgumentException
         *             naming this method, for a {@code null} breakpoint or a span outside 1 to 12
         */
        public Cell withColumnSpan(Breakpoint breakpoint, int numberOfColumns);

        /**
         * Hides the cell on viewports narrower than the given {@link Breakpoint}; from it upwards the cell is displayed as before. A typical use is a
         * secondary column that a phone does not need. The hidden cell is not rendered into the layout at all (display none), so it takes no space and is
         * not reachable by keyboard or assistive technology while hidden.
         * <p>
         * Interactive renderer only, like the span (see {@link #withColumnSpan(int)}).
         *
         * @param breakpoint
         *            the smallest viewport width from which the cell is shown, or {@code null} to show the cell at every width
         * @return this
         */
        public Cell withHiddenBelow(Breakpoint breakpoint);

        /**
         * Hides the cell on viewports of the given {@link Breakpoint} and wider; below it the cell is displayed as before. It is the counterpart of
         * {@link #withHiddenBelow(Breakpoint)}: a control that only a phone needs (a "back" button) is hidden from md upwards. Combined with
         * {@code withHiddenBelow} at a smaller breakpoint the cell is shown between the two.
         * <p>
         * Interactive renderer only, like the span (see {@link #withColumnSpan(int)}); the client maps every member to {@code d-<bp>-none} through the same
         * total function as the other breakpoint options.
         *
         * @param breakpoint
         *            the smallest viewport width from which the cell is hidden, or {@code null} to hide it at no width
         * @return this
         */
        public Cell withHiddenFrom(Breakpoint breakpoint);

        /**
         * Hides the cell at EVERY width, while its content stays mounted: the client adds Bootstrap's {@code d-none} and the content is not removed from the
         * page, so the state it holds on the client (a typed value, a scroll position, an open panel) survives while the cell is not shown, and is still
         * there when it is shown again. Removing the cell instead would throw that state away. A typical use is a stateful pane that only some screens show.
         * <p>
         * Precedence: {@code hidden} wins over {@link #withHiddenBelow(Breakpoint)}, which would otherwise show the cell from its breakpoint upwards (the
         * client then does not add the {@code d-<bp>-block} class). {@link #withHiddenFrom(Breakpoint)} is redundant next to it: the node still carries it, the
         * client does not add its {@code d-<bp>-none} class. So a cell is never shown by combining the options.
         * <p>
         * The cell is not reachable by keyboard or assistive technology while hidden. Interactive renderer only, like the other visibility options: the
         * static HTML render writes no cell wrapper (see {@link #withColumnSpan(int)}), so there is nothing to hide, a structural difference and not a
         * missing field.
         *
         * @param hidden
         *            {@code true} to hide the cell at every width, {@code false} to show it as before (the default; the node then carries no {@code hidden} field)
         * @return this
         */
        public Cell withHidden(boolean hidden);

        /**
         * Names the cell for the time of a re-render: the identity under which the cell is recognised again when the cells of its row are added, removed or
         * reordered between two renders. Use it on every cell of a row whose cells change that way and whose cells hold state on the client (a table's scroll
         * position, a typed value): without it the client matches the cells by their POSITION in the row, so removing a cell in front of a stateful
         * sibling would let the sibling take over the removed cell's position and be rebuilt from scratch, losing its state.
         * <p>
         * An identified cell is recognised by its identity on both layers: the client uses it as the React key of the cell, and the server uses it for the
         * cell's location (so that the targets of the content, which events carry, do not shift when a sibling is removed either). A cell without identity
         * keeps the positional behaviour and the exact output it always had; it is opt-in.
         * <p>
         * The identity must match {@code [A-Za-z0-9_-]{1,64}} and must be unique within its row; the latter is checked when the grid is rendered. Do not
         * reuse one identity for different content: the cell is then taken to be the same cell.
         * <p>
         * Interactive renderer only: the static HTML render writes no cell wrapper (see {@link #withColumnSpan(int)}) and has no re-render, a structural
         * difference and not a missing field.
         *
         * @param identity
         *            the identity, or {@code null} to remove it (the cell is then identified by its position again)
         * @return this
         * @throws IllegalArgumentException
         *             naming this method, for a blank identity or one that does not match {@code [A-Za-z0-9_-]{1,64}}
         */
        public Cell withIdentity(String identity);

        /**
         * Places the cell on the vertical axis of its row, for the cells of one row that are not equally high. The typical use is {@link VerticalAlignment#BASELINE}
         * on every cell of a row that holds controls of different heights (a badge next to a button, a label next to an input), so that their texts sit on one
         * line instead of one control hanging from the top. {@link VerticalAlignment#CENTER} centres a short cell against a tall one.
         * <p>
         * <b>What BASELINE aligns, measured:</b> the first LINE baseline of each cell. A badge sits on that baseline exactly, but a Bootstrap button carries
         * {@code vertical-align: middle}, so its own text lies about 2 px off the line baseline of its cell. Measured in a browser at 1280 (text baseline of a badge
         * against the text baseline of a button in the next cell): without the option 9.6 px (MODERN), 12.0 px (TABLER) and 10.0 px (stock); with BASELINE on both
         * cells 1.6 px, 1.5 px and 2.0 px. So it removes about 8 of the 10 px, and does not give a pixel-exact match for a button.
         * <p>
         * Without the call (or with {@code null}) the cell is placed as before, which is stretched to the height of the row. Set it on each cell of the row that
         * should take part: the option aligns a cell, not the row.
         * <p>
         * <b>Structural difference of the static render, not a missing field:</b> it is a class of the cell's column wrapper, which the static HTML render never
         * writes (it emits the cells' content one after the other, see {@link #withColumnSpan(int)}), so the option has no effect there.
         *
         * @param verticalAlignment
         *            the placement, or {@code null} for the default
         * @return this
         */
        public Cell withVerticalAlignment(VerticalAlignment verticalAlignment);

        public Cell withHorizontalAlignment(HorizontalAlignment horizontalAlignment);
    }

    public GridContainer withLinkLocator(String locator);

    /**
     * Keeps the cells of every row on one line, however many there are, instead of wrapping them below each other
     * when they no longer fit the width; the grid then scrolls sideways.
     * <p>
     * Both renderers add the {@code unlimited-columns} class to the grid container. The stylesheet rules behind it
     * select the grid's {@code row} and {@code column} elements, which only the interactive renderer emits (see
     * {@link Cell#withColumnSpan(int)}), so in the static HTML render the class is present but selects nothing.
     *
     * @return this
     */
    public GridContainer withUnlimitedColumns();

}
