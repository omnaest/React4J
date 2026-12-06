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

import org.omnaest.react4j.push.PushView;

/**
 * A text that the server can stream into the page through the opt-in server push channel: {@link PushView#appendText(String, String)} and
 * {@link PushView#setText(String, String)} address every {@link StreamingText} of the page with the same name. The text is always rendered as
 * text, never as markup.
 * <p>
 * Requires an application annotated with {@code @EnableReactUIServerPush}; rendering it in an application without it fails with an exception
 * naming that annotation.
 * <p>
 * Structural difference of the static render: the static HTML shows the initial text only; streaming needs the interactive client.
 *
 * @author omnaest
 */
public interface StreamingText extends UIComponent<StreamingText>
{
    /**
     * The page-local name pushes address this text by. Required.
     *
     * @param name
     * @return this
     */
    public StreamingText withName(String name);

    /**
     * The text shown before anything is pushed (and shown by the static render). Default is the empty text.
     *
     * @param initialText
     * @return this
     */
    public StreamingText withText(String initialText);
}
