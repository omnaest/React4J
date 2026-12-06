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

/**
 * Handle of one open browser page (view), obtained from {@link ServerPush#currentView()}. Thread safe; usable from any thread.
 * <p>
 * Delivery is at most once and in order per view, with no server-side replay: a push made while the page holds no open stream (it was closed,
 * or is reconnecting) is dropped without an exception, and a page that reconnects or sees a gap heals by re-fetching every push container it
 * has mounted. So <b>pushed text is a preview, never the truth</b>: an application that streams text must finish with {@link #setText(String,
 * String)} and/or {@link #rerender(String)} from its own state.
 * <p>
 * Names are page-local strings chosen by the application: they address every push component of the page carrying that name. Pushed text is
 * always rendered as text, never as markup.
 *
 * @author omnaest
 */
public interface PushView
{
    /**
     * @return false once the page closed its stream (or the server closed it); pushes are then dropped. A page that reconnects with the same
     *         view makes this true again.
     */
    public boolean isOpen();

    /**
     * Appends the given text to every {@code StreamingText} of the page with the given name. One-shot and consume-on-apply: applied once to
     * page-local state, never stored on the server, so a page that reconnects does not see it again. Preview only.
     *
     * @param name
     * @param text
     * @return this
     */
    public PushView appendText(String name, String text);

    /**
     * Sets the text of every {@code StreamingText} of the page with the given name (a state assertion).
     *
     * @param name
     * @param text
     * @return this
     */
    public PushView setText(String name, String text);

    /**
     * Makes every {@code PushRerenderingContainer} of the page with the given name re-fetch its content from the server. Idempotent.
     *
     * @param name
     * @return this
     */
    public PushView rerender(String name);
}
