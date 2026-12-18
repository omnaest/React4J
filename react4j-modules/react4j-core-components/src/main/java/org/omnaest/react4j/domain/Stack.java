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

import org.omnaest.react4j.domain.support.UIComponentWithContent;

public interface Stack extends UIComponentWithContent<Stack>
{
    public Stack withDirection(Direction direction);

    public Stack withGap(int gap);

    /**
     * Lets the children of a horizontal stack continue on a further line when they do not fit the width, instead of overflowing sideways.
     * <p>
     * Use it for a row of chips, badges or buttons whose number or length is not known in advance: on a phone such a row would otherwise run out of the
     * card or page and make it scroll sideways. The gap of {@link #withGap(int)} applies between the lines as well as between the items of a line.
     * Without the call a horizontal stack keeps every child on one line, exactly as before, and its markup is unchanged.
     * <p>
     * Only meaningful for {@link Direction#HORIZONTAL}; in a vertical stack the children are on separate lines anyway, so the option is ignored there and
     * the markup stays as it is. It is honoured by the interactive renderer and by the static HTML render alike.
     *
     * @param wrap
     *            {@code true} to wrap the children onto further lines, {@code false} (the default) to keep them on one line
     * @return this
     */
    public Stack withWrap(boolean wrap);

    public static enum Direction
    {
        HORIZONTAL, VERTICAL;

        public static Optional<Direction> of(String value)
        {
            return Optional.ofNullable(value)
                           .filter(Arrays.asList(values())
                                         .stream()
                                         .map(Direction::name)
                                         .collect(Collectors.toSet())::contains)
                           .map(Direction::valueOf);
        }
    }
}
