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
package org.omnaest.react4j.domain.provider;

/**
 * One piece of volatile UI state, as handed out by {@link VolatileUIState#value(String, Object)}: it has a value for each browser page and falls
 * back to its default for a page that never set it.
 * <br>
 * <br>
 * The handle holds no request. <b>Every call resolves the page of the request bound to the calling thread at that moment</b>, so a handle can sit
 * in a field of the application and be used from a content function and from an event handler that was registered during an earlier render: the
 * handler changes the value of the page whose request invokes it, not the page that was rendered when it was registered.
 * <br>
 * <br>
 * Outside a UI request (the static index page pre-render, the root consumer at startup, a background thread) there is no page: {@link #get()}
 * returns the default and {@link #set(Object)} and {@link #reset()} throw {@link IllegalStateException}.
 *
 * @param <T>
 *            the type of the value; a name keeps one type, the framework cannot check that two handles of one name agree
 */
public interface VolatileValue<T>
{
    /**
     * @return the value of the current page, or the default if the page never set one or no UI request is bound to this thread
     */
    public T get();

    /**
     * Sets the value for the current page only. Setting the default back is the same as {@link #reset()}.
     *
     * @param value
     *            the new value, {@code null} allowed if the value type allows it
     * @throws IllegalStateException
     *             if called outside of a UI request
     */
    public void set(T value);

    /**
     * Returns the value of the current page to the default.
     *
     * @throws IllegalStateException
     *             if called outside of a UI request
     */
    public void reset();
}
