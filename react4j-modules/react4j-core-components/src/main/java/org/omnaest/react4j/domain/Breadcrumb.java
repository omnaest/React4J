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

import java.util.function.Consumer;
import java.util.function.Supplier;

public interface Breadcrumb extends UIComponent<Breadcrumb>
{
    public Breadcrumb addEntry(Consumer<BreadcrumbEntry> breadcrumbEntryConsumer);

    /**
     * Declares this {@link Breadcrumb} as an anchor target for CSS selection, by rendering the given
     * {@code locator} as the {@code id} attribute of the surrounding {@code <nav>} element.
     * <p>
     * This is mechanism (A) of the two {@code *Locator} mechanisms this component family uses - "be an anchor
     * target" - and is the same contract already published on {@link Card#withLinkLocator(String)} and
     * {@link GridContainer#withLinkLocator(String)}. It is the opposite of
     * {@link BreadcrumbEntry#withLinkedLocator(String)}, which makes an entry *point at* another component's
     * locator rather than *be* one.
     * <p>
     * Leave unset to render no {@code id} attribute at all - not an empty or {@code null}-valued one.
     *
     * @param locator
     *            the value to render as the {@code <nav>}'s {@code id} attribute, or {@code null} to render
     *            none
     * @return this
     */
    public Breadcrumb withLinkLocator(String locator);

    /**
     * One entry of the trail. How its anchor is resolved:
     * <ul>
     * <li><b>active</b> beats everything: an {@link #withActiveState(boolean) active} entry is the current page, rendered as plain text and never as an
     * anchor.</li>
     * <li><b>href</b>: the {@link #withLink(String) link} wins over the {@link #withLinkedLocator(String) linked locator} ({@code href="#id"}); with neither
     * set the anchor carries no {@code href} attribute at all (never {@code href="null"}). An empty string counts as not set.</li>
     * <li>On the interactive React renderer an {@link #onClick(EventHandler) onClick} handler additionally ranks between active and link, so the full order
     * there is active, then onClick, then link, then linked locator. The static HTML render has no event channel (see {@code onClick}), so its order is
     * active, then link, then linked locator.</li>
     * </ul>
     * Apart from that structural onClick difference the two renderers resolve an entry identically.
     */
    public static interface BreadcrumbEntry extends UIComponent<BreadcrumbEntry>
    {
        public BreadcrumbEntry withText(String text);

        /**
         * The link of the entry, which wins over {@link #withLinkedLocator(String)}. See the rules on {@link BreadcrumbEntry}.
         */
        public BreadcrumbEntry withLink(String link);

        /**
         * Points the entry at the component carrying the given link locator, as {@code href="#id"}, unless a {@link #withLink(String) link} is set, which
         * wins. See the rules on {@link BreadcrumbEntry}.
         */
        public BreadcrumbEntry withLinkedLocator(String id);

        public BreadcrumbEntry withLinked(UIComponent component);

        public BreadcrumbEntry withActiveState(boolean active);

        /**
         * The accessible name of the entry's link ({@code aria-label} of its anchor), for an entry whose visible text alone does not say where it leads (a
         * truncated name, an icon, "..."). Translated like the entry's text.
         * <p>
         * <b>Accessibility:</b> the label should CONTAIN the visible text of the entry (WCAG 2.5.3, label in name): a speech-control user says the words they see.
         * Write "Customers, back to the list", not a text that omits "Customers".
         * <p>
         * <b>Written on the anchor only, on both renderers</b> (the interactive client and the static HTML render). An {@link #withActiveState(boolean) active}
         * entry renders no anchor, so it carries neither this label nor the {@link #withTooltip(String) tooltip}: its name is its text, and the current page
         * is announced through {@code aria-current}.
         *
         * @param ariaLabel
         *            the label, or {@code null} to remove it (the anchor is then named by its text, as before)
         * @return this
         */
        public BreadcrumbEntry withAriaLabel(String ariaLabel);

        /**
         * A tooltip for the entry's link, rendered as the {@code title} attribute of its anchor (shown by the browser on hover). Translated like the entry's
         * text. A tooltip is a hover aid and not an accessible name: use {@link #withAriaLabel(String)} for that.
         * <p>
         * Written on the anchor only, on both renderers; an {@link #withActiveState(boolean) active} entry renders no anchor and carries no tooltip.
         *
         * @param tooltip
         *            the tooltip, or {@code null} to remove it
         * @return this
         */
        public BreadcrumbEntry withTooltip(String tooltip);

        /**
         * Registers a server-side click handler for this entry, invoked on a {@code POST /ui/event} round
         * trip when the entry's rendered anchor is clicked - mirroring
         * {@link Pagination.PaginationItem#onClick(EventHandler)} exactly.
         * <p>
         * <b>Deliberate renderer divergence.</b> This handler reaches the interactive React client renderer
         * only. A {@link org.omnaest.react4j.domain.rendering.node.NodeRenderType#HTML} static render has no
         * channel back to the server - there is no browser-side script to issue the {@code POST /ui/event}
         * request - so the HTML renderer ignores {@code onClick} entirely rather than emitting a handler
         * reference nothing can invoke. This is structural, not an oversight: a static page cannot round-trip
         * to the server by construction.
         * <p>
         * Per {@code Breadcrumb}'s entry-precedence rules, an {@code active} entry is never clickable
         * regardless of whether {@code onClick} is set, and where both {@code onClick} and {@code link}/
         * {@code withLinkedLocator} are set, {@code onClick} takes precedence on the interactive renderer.
         *
         * @param eventHandler
         *            the handler to invoke when this entry is clicked, or {@code null} to register none
         * @return this
         */
        public BreadcrumbEntry onClick(EventHandler eventHandler);
    }

    public static interface BreadcrumbProvider extends Supplier<Breadcrumb>
    {
    }

    public static interface BreadcrumbConsumer extends Consumer<Breadcrumb>
    {
    }
}
