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
import java.util.stream.Collectors;

public interface Button extends UIComponent<Button>
{
    public Button withName(String name);

    public Button withStyle(Style style);

    /**
     * An accessible name for this button, announced by a screen reader in place of its visible text.
     * <p>
     * Necessary whenever the visible text does not identify the action on its own - an icon-only button announces
     * nothing at all without it, and several buttons reading "Edit" are indistinguishable to someone who cannot see
     * which row they sit in. Leave unset when the visible text already says what the button does; a redundant label
     * that drifts out of step with the text is worse than none.
     *
     * @param ariaLabel
     *            the accessible name, or {@code null} to announce the visible text
     * @return this
     */
    public Button withAriaLabel(String ariaLabel);

    /**
     * Shows an icon before the button's text. The icon is decorative ({@code aria-hidden}) and rendered through the same single icon path as every
     * other icon.
     * <p>
     * A button with an icon, <b>no visible text</b> and no {@link #withAriaLabel(String) aria label} is rejected when it renders
     * ({@link IllegalStateException} naming {@code withAriaLabel}): an icon-only button must be named by the application.
     *
     * @param icon
     *            the icon, or {@code null} for none
     * @return this
     */
    public Button withIcon(Icon.StandardIcon icon);

    public Button onClick(EventHandler eventHandler);

    public static enum Style
    {
        PRIMARY, SECONDARY, SUCCESS, DANGER, WARNING, INFO, LIGHT, DARK, LINK;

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
}
