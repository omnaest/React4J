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

import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.push.PushView;

/**
 * A UI wrapper component whose content the server can make the page re-fetch through the opt-in server push channel:
 * {@link PushView#rerender(String)} makes every {@link PushRerenderingContainer} of the page with that name re-render its content through the
 * subnode rerendering endpoint of the backend, exactly as an {@link IntervalRerenderingContainer} does on its timer. The page also re-fetches
 * every mounted one after it reconnected its push stream, so a missed push heals.
 * <p>
 * Requires an application annotated with {@code @EnableReactUIServerPush}; rendering it in an application without it fails with an exception
 * naming that annotation.
 *
 * @author omnaest
 */
public interface PushRerenderingContainer extends UIComponent<PushRerenderingContainer>
{
    /**
     * The page-local name pushes address this container by. Required.
     *
     * @param name
     * @return this
     */
    public PushRerenderingContainer withName(String name);

    /**
     * The content, provided anew on every (re-)render. Keep the provider a pure read of current state: it is invoked on every re-render.
     *
     * @param uiComponentProvider
     * @return this
     */
    public PushRerenderingContainer withRefreshedContent(UIComponentProvider<?> uiComponentProvider);
}
