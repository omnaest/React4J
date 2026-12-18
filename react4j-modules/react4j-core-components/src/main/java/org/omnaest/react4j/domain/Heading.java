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

public interface Heading extends UIComponent<Heading>
{
    public Heading withText(String text);

    public Heading withNonTranslatedText(String text);

    public Heading withLevel(int level);

    public Heading withLevel(Level level);

    /**
     * Makes the heading LOOK like another level while it keeps its semantic level: {@code withLevel(H1).withVisualLevel(H4)} is still an {@code <h1>} for
     * screen readers and the document outline, and is drawn with the size and weight of an {@code <h4>} (Bootstrap's {@code .h4} class, emitted by the
     * interactive and the static renderer alike).
     * <p>
     * Use it only for a standalone heading whose size must differ from its level, for example a page title that is semantically {@code h1} but sits in a
     * narrow panel. <b>For the structure of a screen do not choose sizes</b>: nest {@code Section}s (the {@code /react4j-ui} rule), whose heading size follows
     * from the nesting. Without the call the heading is drawn with the size of its own level, and its markup is unchanged.
     *
     * @param level
     *            the level whose look the heading takes, or {@code null} for the look of its own level (the default)
     * @return this
     */
    public Heading withVisualLevel(Level level);

    public static enum Level
    {
        H1, H2, H3, H4, H5, H6;

        public int level()
        {
            return this.ordinal() + 1;
        }
    }

}
