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
package org.omnaest.react4j.component.page;

import java.util.function.Consumer;

import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * A page: a contained, padded, horizontally centred content column with an optional header (title, subtitle and actions) above its content, and
 * vertical spacing between the content's blocks. It is how a screen gets its page structure; a screen that does not use it renders exactly as before.
 * <p>
 * The header is shown only when there is something for it: a title, a subtitle or at least one action. The content is always shown.
 * <p>
 * Null handling, as the closest sibling setters do it: a {@code null} text unsets it (like {@code Text#withStyle(null)}), a {@code null} component is
 * ignored (like {@code Anker#addComponent(null)}), and a {@code null} width is the {@link Width#DEFAULT}. {@code addAction} and {@code addContent} with a
 * {@code null} {@link UIComponentFactoryFunction} throw a {@link NullPointerException}, like every sibling that takes one.
 *
 * @see UIComponentFactoryFunction
 */
public interface Page extends UIComponent<Page>
{
    /**
     * How wide the content column may grow. The column is always as wide as the window allows up to this limit, and stays centred.
     */
    public static enum Width
    {
        /**
         * A narrow column, for a single focused task like setting up or unlocking something.
         */
        NARROW,
        /**
         * The usual reading and working width.
         */
        DEFAULT,
        /**
         * A wide column, for content like tables.
         */
        WIDE,
        /**
         * No limit: the full width of the window.
         */
        FULL
    }

    /**
     * The title of the page, shown as its heading. The text is translated like the other texts. {@code null} unsets it.
     *
     * @param title
     * @return this
     */
    public Page withTitle(String title);

    /**
     * The subtitle of the page, shown below the title. The text is translated like the other texts. {@code null} unsets it.
     *
     * @param subtitle
     * @return this
     */
    public Page withSubtitle(String subtitle);

    /**
     * The width limit of the column, {@link Width#DEFAULT} unless set. {@code null} is the default.
     *
     * @param width
     * @return this
     */
    public Page withWidth(Width width);

    /**
     * Adds a component to the actions of the header, beside the title, in the order of the calls. Meant for the few things a user does with the
     * whole page, like a button. {@code null} is ignored.
     *
     * @param action
     * @return this
     */
    public Page addAction(UIComponent<?> action);

    /**
     * @see #addAction(UIComponent)
     * @param factoryFunction
     *            creates the action with the factory of this page
     * @return this
     */
    public Page addAction(UIComponentFactoryFunction factoryFunction);

    /**
     * Adds a component to the content of the page, in the order of the calls. The content blocks are spaced apart by the page. {@code null} is ignored.
     *
     * @param content
     * @return this
     */
    public Page addContent(UIComponent<?> content);

    /**
     * @see #addContent(UIComponent)
     * @param factoryFunction
     *            creates the content with the factory of this page
     * @return this
     */
    public Page addContent(UIComponentFactoryFunction factoryFunction);

    /**
     * Adds a {@link Section} to the content of the page, in the order of the calls: a new section is created, handed to the consumer to fill, and added like
     * any other content block. Everything the page does for its content (spacing between the blocks) applies to it. A {@code null} consumer throws a
     * {@link NullPointerException}, like every sibling that takes a function.
     *
     * @param section
     *            fills the new section
     * @return this
     */
    public Page addSection(Consumer<Section> section);
}
