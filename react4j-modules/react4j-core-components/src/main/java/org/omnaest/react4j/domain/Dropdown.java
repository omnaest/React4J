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

import java.util.Arrays;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public interface Dropdown extends UIComponent<Dropdown>
{
    public Dropdown withTitle(String title);

    public Dropdown withStyle(Style style);

    /**
     * Shows an icon before the title on the toggle. The icon is decorative ({@code aria-hidden}). A toggle with an icon, <b>no title</b> and no
     * {@link #withAriaLabel(String) aria label} is rejected when it renders ({@link IllegalStateException} naming {@code withAriaLabel}).
     *
     * @param icon
     *            the icon, or {@code null} for none
     * @return this
     */
    public Dropdown withIcon(Icon.StandardIcon icon);

    /**
     * An accessible name for the toggle, announced by a screen reader in place of its visible title. Needed for an icon-only toggle
     * ({@code withIcon(MORE)} without a title).
     *
     * @param ariaLabel
     *            the accessible name, or {@code null} to announce the title
     * @return this
     */
    public Dropdown withAriaLabel(String ariaLabel);

    public Dropdown withPresentation(Presentation presentation);

    public Dropdown withDrop(Drop drop);

    /**
     * Gives the opened menu a maximum height within the viewport and lets it scroll inside itself, so that a menu with many items never runs off the screen
     * and its last item can still be reached and clicked.
     * <p>
     * Use it for a menu whose number of items is not known in advance or can be large (a list of records, of saved views, of recent files). A short, fixed
     * menu does not need it. It applies to both presentations ({@link Presentation#BUTTON} and {@link Presentation#NAV}); a {@code SplitButton} and the row
     * action menu of a table are not changed by it. Without the call (or with {@code false}) the menu is drawn as it always was and its markup is unchanged.
     * <p>
     * A {@code Dropdown} has no static HTML render, so the option is honoured by the interactive renderer only.
     *
     * @param scrollableMenu
     *            {@code true} for a menu that scrolls inside a maximum height, {@code false} (the default) for a menu as tall as its items
     * @return this
     */
    public Dropdown withScrollableMenu(boolean scrollableMenu);

    public Dropdown addItem(Consumer<DropdownItem> dropdownItemConsumer);

    public Dropdown addDivider();

    public Dropdown addHeader(String text);

    public static interface DropdownItem extends UIComponent<DropdownItem>
    {
        public DropdownItem withText(String text);

        public DropdownItem withLink(String link);

        public DropdownItem withActiveState(boolean active);

        public DropdownItem withDisabledState(boolean disabled);

        public DropdownItem onClick(EventHandler eventHandler);
    }

    public static enum Style
    {
        PRIMARY, SECONDARY, SUCCESS, DANGER, WARNING, INFO, LIGHT, DARK;

        public static Optional<Style> of(String value)
        {
            return Optional.ofNullable(value)
                           .filter(Arrays.asList(values())
                                         .stream()
                                         .map(Style::name)
                                         .collect(Collectors.toSet())::contains)
                           .map(Style::valueOf);
        }
    }

    public static enum Presentation
    {
        BUTTON, NAV;

        public static Optional<Presentation> of(String value)
        {
            return Optional.ofNullable(value)
                           .filter(Arrays.asList(values())
                                         .stream()
                                         .map(Presentation::name)
                                         .collect(Collectors.toSet())::contains)
                           .map(Presentation::valueOf);
        }
    }

    public static enum Drop
    {
        UP, DOWN, START, END;

        public static Optional<Drop> of(String value)
        {
            return Optional.ofNullable(value)
                           .filter(Arrays.asList(values())
                                         .stream()
                                         .map(Drop::name)
                                         .collect(Collectors.toSet())::contains)
                           .map(Drop::valueOf);
        }
    }
}
