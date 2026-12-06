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
package org.omnaest.react4j.push;

import java.util.Optional;

/**
 * Entry point of the opt-in server push channel of React4J: lets an event handler address the one browser page (view) that sent the UI event it
 * is handling, and push to it later, from any thread.
 * <p>
 * Available as a Spring bean only in an application annotated with {@code @EnableReactUIServerPush}; an application without it has no such bean,
 * no push endpoint, and rendering a push component ({@code StreamingText}, {@code PushRerenderingContainer}) there fails naming the annotation.
 * <p>
 * Usage inside an event handler:
 *
 * <pre>
 * serverPush.currentView()
 *           .ifPresent(view -&gt; executor.submit(() -&gt; view.appendText("reply", "al")
 *                                                    .appendText("reply", "pha")));
 * </pre>
 *
 * @see PushView
 * @author omnaest
 */
public interface ServerPush
{
    /**
     * The open view that sent the UI event being handled on THIS thread.
     * <p>
     * Empty outside the handling of a UI event, when the page holds no open push stream, or when that stream was opened by another principal
     * than the one sending the event. Capture the result inside the handler; the returned {@link PushView} may then be used from any thread,
     * also after the handler returned.
     *
     * @return the view of the current UI event, if it can be addressed
     */
    public Optional<PushView> currentView();
}
