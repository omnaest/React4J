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
package org.omnaest.react4j.component.stattile;

import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.UIComponent;

/**
 * A stat tile: one key figure with its name. The caller states WHAT is shown (a label, a value, an optional caption, an optional icon and a {@link Tone});
 * the framework draws the surface, the sizes (the value is the largest text of the tile, the label the smallest) and the tone colour. A row of tiles of
 * one level is the content of a {@code Section} with the role {@code SUMMARY}, which makes the tiles of one row equally high.
 * <p>
 * The value is a text the caller has already formatted ({@code "4.2 m3/h"}, {@code "99.8 %"}): the tile does not format numbers. Every text is translated like
 * the texts of the other components. The tone colours the caption and the icon only, never the label and the value, and it is never the only carrier of a
 * meaning: pair a toned tile with a caption or a label that says it in words. The icon is decorative (hidden from assistive technology), because the text of
 * the tile already says what it shows.
 */
public interface StatTile extends UIComponent<StatTile>
{
    /**
     * The name of the figure ("Online"), shown small above the value.
     *
     * @param label
     *            the text, or {@code null} to unset it
     * @return this
     */
    public StatTile withLabel(String label);

    /**
     * The figure itself ("8", "4.2 m3/h"), shown large.
     *
     * @param value
     *            the text, or {@code null} to unset it
     * @return this
     */
    public StatTile withValue(String value);

    /**
     * A line under the value ("+1 since yesterday"), coloured by the {@link Tone}.
     *
     * @param caption
     *            the text, or {@code null} to unset it
     * @return this
     */
    public StatTile withCaption(String caption);

    /**
     * A decorative icon at the end of the label row, coloured by the {@link Tone}.
     *
     * @param icon
     *            the icon, or {@code null} to unset it
     * @return this
     */
    public StatTile withIcon(StandardIcon icon);

    /**
     * @param tone
     *            the tone, or {@code null}, which is {@link Tone#NEUTRAL}
     * @return this
     */
    public StatTile withTone(Tone tone);

    /**
     * The meaning of the colour of a tile. The names follow the vocabulary of the badge, so that one word means one thing across components. Every member
     * maps to a text colour that reads on all three served stylesheets (the map lives in the renderers, the public type carries no CSS).
     */
    public static enum Tone
    {
        NEUTRAL, SUCCESS, WARNING, DANGER, INFO
    }
}
