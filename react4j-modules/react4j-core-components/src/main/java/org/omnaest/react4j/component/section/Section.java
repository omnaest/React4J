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
package org.omnaest.react4j.component.section;

import java.util.function.Consumer;

import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.UIComponent;

/**
 * A section: one structural block of information. The caller says WHAT belongs together (a title, an optional subtitle, header actions and the content);
 * the framework draws the boundary, the inner padding, the gap between the content blocks and the heading, so the content needs no spacing of its own and
 * cannot end up glued to the edge or to a neighbouring text.
 * <p>
 * <b>The level is derived, never set.</b> A section has the <i>level</i> 1 plus the number of sections that enclose it, however many other components
 * (a {@code Card}, a {@code Stack}, a {@code Page}) sit between them: only sections count. A page is level 0 by name. The level is computed at render time
 * and written into the node, so both renderers read the same value; moving a block into or out of another section re-levels it.
 * <p>
 * <b>The level decides the look, and the caller never styles it.</b> Nesting a section takes its content one information level down, and the framework draws
 * the boundary that serves that level:
 * <ul>
 * <li>level 1: a card, with a heading of the second outline level ({@code h2});</li>
 * <li>level 2 (a <i>panel</i>): an inset surface with rounded corners and no second border inside the card of the level above, a tighter padding and gap,
 * a heading of the third outline level ({@code h3}, semibold);</li>
 * <li>level 3 (a <i>detail group</i>): no surface, a rule on the start side, a tighter gap, a muted heading of the fourth outline level ({@code h4}); it
 * is a {@code role="group"} labelled by its heading.</li>
 * </ul>
 * Nesting deeper than level 3 renders the level 3 look with an {@code h4} (the clamp: the outline has nothing below {@code h4} and a fourth boundary would
 * leave no room); the node and the {@code data-level} attribute keep the true depth. Both ways to nest, {@link #addSection(Consumer)} and
 * {@link #addContent(UIComponent) addContent(newSection())}, give the same levels.
 * <p>
 * The content blocks are laid out one under the other with an even gap, each in a block element of its own, so two texts never merge into one run. A
 * section does not change the identity of the components inside it: it is not a parent of them in the sense of the UI context ids, so wrapping a form in a
 * section leaves its context ids as they were.
 * <p>
 * The header is shown only when there is something for it: a title, a subtitle or at least one action. The content is always shown. A titled section is a
 * labelled region: its heading is an {@code h2} whose id is derived from the location of the section, unique per section, and the section refers to it with
 * {@code aria-labelledby}.
 * <p>
 * Null handling, as {@link Page} does it: a {@code null} text unsets it, a {@code null} component is ignored.
 *
 * @see Page#addSection(java.util.function.Consumer)
 */
public interface Section extends UIComponent<Section>
{
    /**
     * The title of the section, shown as its heading. The text is translated like the other texts. {@code null} unsets it.
     *
     * @param title
     * @return this
     */
    public Section withTitle(String title);

    /**
     * The subtitle of the section, shown below the title. The text is translated like the other texts. {@code null} unsets it.
     *
     * @param subtitle
     * @return this
     */
    public Section withSubtitle(String subtitle);

    /**
     * Adds a component to the header of the section, beside the title (below it where the window is too narrow), in the order of the calls. Meant for the
     * few things a user does with the whole section, like a button. {@code null} is ignored.
     *
     * @param action
     * @return this
     */
    public Section addAction(UIComponent<?> action);

    /**
     * Adds a component to the content of the section, in the order of the calls. The content blocks are spaced apart by the section. {@code null} is
     * ignored.
     *
     * @param content
     * @return this
     */
    public Section addContent(UIComponent<?> content);

    /**
     * Adds a section nested in this one, one level down, to the content in the order of the calls: a new section is created, handed to the consumer to fill,
     * and added like any other content block. The same as {@link #addContent(UIComponent) addContent(newSection())} with the new section filled first. A
     * {@code null} consumer throws a {@link NullPointerException}, like {@link org.omnaest.react4j.component.page.Page#addSection(Consumer)}.
     *
     * @param nested
     *            fills the new section
     * @return this
     */
    public Section addSection(Consumer<Section> nested);
}
