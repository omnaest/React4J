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
import java.util.function.Supplier;

public interface Icon extends UIComponent<Icon>
{
    public Icon from(StandardIcon value);

    /**
     * Gives this icon an accessible name. An icon is <b>decorative by default</b>: without a label it is hidden from assistive technology
     * ({@code aria-hidden="true"}), which is right whenever text beside it says the same thing. An icon that stands alone and carries meaning needs
     * a label, which is then exposed as its one accessible name ({@code role="img"} plus {@code aria-label}) and the icon is no longer hidden.
     *
     * @param label
     *            the accessible name, or {@code null} (or blank) for a decorative icon
     * @return this
     */
    public Icon withAriaLabel(String label);

    /**
     * The curated, purpose-named icon vocabulary. A constant names what the icon <b>means</b>, the Font Awesome glyph behind it is an internal
     * detail ({@link #get()}) that can change without breaking a caller. Every constant has its own key, which the unit and browser guards require.
     */
    public static enum StandardIcon implements Supplier<String>
    {
        ENVELOPE("envelope-open-text"), DOLLAR_SIGN("dollar-sign"), MICROSCOPE("microscope"), HEARTBEAT("heartbeat"), DNA("dna"),

        ADD("plus"), EDIT("pen"), DELETE("trash-alt"), SEARCH("search"), MORE("ellipsis-v"), CLOSE("times"), CHECK("check"), INFO("info-circle"), WARNING("exclamation-triangle"), ERROR(
                "exclamation-circle"), LOCK("lock"), UNLOCK("lock-open"), SHOW("eye"), HIDE("eye-slash"), KEY("key"), USER("user"), SETTINGS("cog"), UPLOAD("upload"), DOWNLOAD("download"), COPY(
                        "copy"), TREND_UP("arrow-up"), TREND_DOWN("arrow-down"), CHEVRON_LEFT(
                                "chevron-left"), CHEVRON_RIGHT("chevron-right"), FILE("file"), FOLDER("folder"), CALENDAR("calendar-alt"), CLOCK("clock"), REFRESH("sync-alt"), FILTER("filter");

        private String key;

        private StandardIcon(String key)
        {
            this.key = key;
        }

        @Override
        public String get()
        {
            return key;
        }

        public static Optional<StandardIcon> of(String value)
        {
            return Arrays.asList(values())
                         .stream()
                         .filter(icon -> icon.name()
                                             .equals(value))
                         .findFirst();
        }
    }
}
