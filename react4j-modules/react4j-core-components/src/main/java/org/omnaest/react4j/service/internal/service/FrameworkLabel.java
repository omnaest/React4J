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
package org.omnaest.react4j.service.internal.service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.Locations;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.i18n.UILocale;

/**
 * The vocabulary of the strings the FRAMEWORK itself shows (the skip link, the navigation toggle, the busy text, the DiagramViewer controls), as opposed to
 * the texts an application supplies. Every member carries its English source text, which is what a user sees when no translation exists, so an application
 * that never configures a {@code TranslationProvider} (and the built-in offline {@code i18n/<locale>/translation.json}) renders
 * exactly the English it always did.
 * <p>
 * <b>Adding a framework string.</b> A component that needs a fixed text of its own (K4 will add "Show password" and "Hide password") adds ONE member here
 * with its exact English text and a camel-case {@link #key()}, resolves it on the server in its renderer through {@link #resolve(LocalizedTextResolverService)}
 * or {@link #resolveAll}, puts the resulting {@link I18nTextValue} on its node, and reads it on the client through {@code I18nRenderer} with the same English
 * as the fallback for an absent field. <b>It never hard-codes English on the client alone</b>, because then a translation provider could not reach it.
 * <p>
 * <b>The translation key never depends on the screen.</b> Each member resolves against the fixed location {@code react4j/label/<MEMBER>} (see
 * {@link #location()}), so the key a translation file or provider receives is the same wherever the component sits. The source locale is always English,
 * whatever default language the application declared for its own texts.
 * <p>
 * Internal: not part of the published API.
 */
public enum FrameworkLabel
{
    /** The skip link of the root frame, visible on keyboard focus. */
    SKIP_LINK("skipLink", "Skip to main content"),
    /** The accessible name of the navigation toggle button of the root frame. */
    TOGGLE_NAVIGATION("toggleNavigation", "Toggle navigation"),
    /** The text announced to a screen reader while the server is working. */
    BUSY("busy", "Working"),
    /** The accessible name of the DiagramViewer's control band. */
    DIAGRAM_ZOOM_CONTROLS("diagramZoomControls", "Diagram zoom controls"),
    /** The accessible name of the DiagramViewer's ratio select. */
    DIAGRAM_ZOOM_RATIO("diagramZoomRatio", "Zoom ratio"),
    /** The accessible name of the DiagramViewer's zoom-in button. */
    DIAGRAM_ZOOM_IN("diagramZoomIn", "Zoom in"),
    /** The accessible name of the DiagramViewer's zoom-out button. */
    DIAGRAM_ZOOM_OUT("diagramZoomOut", "Zoom out"),
    /** The accessible name of the DiagramViewer's reset button. */
    DIAGRAM_RESET_ZOOM("diagramResetZoom", "Reset zoom"),
    /** The visible text of the DiagramViewer's reset button. */
    DIAGRAM_RESET("diagramReset", "Reset"),
    /** The accessible name of the DiagramViewer's scrollable region. */
    DIAGRAM_SCROLLABLE("diagramScrollable", "Scrollable diagram"),
    /** The ratio option that shows the whole diagram. */
    DIAGRAM_WHOLE("diagramWhole", "Whole diagram"),
    /** The ratio option that fits the diagram. */
    DIAGRAM_FIT("diagramFit", "Fit (100%)"),
    /** The ratio option shown while the zoom matches no fixed ratio. */
    DIAGRAM_CUSTOM("diagramCustom", "Custom"),
    /** The accessible name of a password input's visibility toggle while the password is hidden (pressing it shows the password). */
    SHOW_PASSWORD("showPassword", "Show password"),
    /** The accessible name of a password input's visibility toggle while the password is shown (pressing it hides the password). */
    HIDE_PASSWORD("hidePassword", "Hide password"),
    /** The visually hidden header text of the trailing column of a table whose rows have action menus (Table.Row#withActions). */
    ROW_ACTIONS("rowActions", "Actions"),
    /** The accessible name of a Modal that has no title (a titled modal is named by its title). */
    DIALOG("dialog", "Dialog");

    private static final UILocale SOURCE_LOCALE = UILocale.of(Locale.ENGLISH);

    private final String          key;
    private final String          sourceText;

    private FrameworkLabel(String key, String sourceText)
    {
        this.key = key;
        this.sourceText = sourceText;
    }

    /**
     * @return the camel-case name of the label on a node's {@code labels} object, which the client reads
     */
    public String key()
    {
        return this.key;
    }

    /**
     * @return the exact English text, the source text of every translation
     */
    public String sourceText()
    {
        return this.sourceText;
    }

    /**
     * @return the fixed location {@code react4j/label/<MEMBER>} the translation key derives from
     */
    public Location location()
    {
        return Location.of("react4j")
                       .and("label")
                       .and(this.name());
    }

    /**
     * Resolves this label for the request locale.
     *
     * @param resolver
     *            the text resolver, {@code null} in a hand-constructed test context
     * @return the value with the DEFAULT key, or {@code null} without a resolver
     */
    public I18nTextValue resolve(LocalizedTextResolverService resolver)
    {
        if (resolver == null)
        {
            return null;
        }
        Location location = this.location();
        return resolver.apply(I18nText.of(Locations.of(location), this.sourceText, SOURCE_LOCALE), location);
    }

    /**
     * Resolves the given labels in the given order, each under its {@link #key()}.
     *
     * @param resolver
     *            the text resolver, {@code null} in a hand-constructed test context
     * @param labels
     * @return the map for a node's {@code labels} field, or {@code null} without a resolver
     */
    public static Map<String, I18nTextValue> resolveAll(LocalizedTextResolverService resolver, FrameworkLabel... labels)
    {
        if (resolver == null)
        {
            return null;
        }
        Map<String, I18nTextValue> result = new LinkedHashMap<>();
        for (FrameworkLabel label : labels)
        {
            I18nTextValue value = label.resolve(resolver);
            if (value != null)
            {
                result.put(label.key(), value);
            }
        }
        return result;
    }
}
