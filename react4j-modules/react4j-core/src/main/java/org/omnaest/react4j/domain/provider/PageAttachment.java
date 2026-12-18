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

import java.util.Optional;

/**
 * The browser page the current UI request belongs to: one page is one load of the application in one browser tab, and it keeps its identity across
 * a push reconnect, a back/forward navigation and every request it makes, but a reload or a second tab is another page.
 * <br>
 * <br>
 * The client sends the page's id in the {@value #HEADER_NAME} header of every UI request ({@code GET/POST ui}, {@code POST ui/event},
 * {@code POST ui/data/query}, the uploads). <b>The id comes from the browser and is untrusted</b>: it must match {@code [A-Za-z0-9_-]{1,128}}
 * (anything else counts as no id, never as an error), it only selects which page's {@link VolatileUIState volatile values} apply, and it never
 * crosses principals: the same id sent by two different users is two different pages. A client that sends no id (an old bundle, a script, a test)
 * is one <i>unidentified</i> page per principal.
 * <br>
 * <br>
 * Resolved per call from the request bound to the thread, so the bean can be held in a field and used from a content function or an event handler.
 * Outside a UI request (the static index page pre-render, the root consumer at startup, any background thread) the attachment is <i>detached</i>:
 * no id, never fresh.
 *
 * @see VolatileUIState
 * @see PageAttachmentListener
 */
public interface PageAttachment
{
    /**
     * The request header the client sends the page id in. It is the same header that names the push view of {@code POST ui/event}: one id per page.
     */
    public static final String HEADER_NAME = "X-React4J-View";

    /**
     * @return the page id of the current UI request; empty if the client sent none, a malformed one, or if no UI request is bound to this thread
     */
    public Optional<String> getId();

    /**
     * @return true if the current UI request carried a well-formed page id
     */
    public boolean isIdentified();

    /**
     * Tells a freshly loaded page from one that is only reconnecting. A fresh page is one the server meets for the first time: the first UI request
     * the server sees for its id and principal. The second {@code GET ui} with the same id is a back/forward navigation or a reconnect and is not
     * fresh. The unidentified page of a principal is fresh on every {@code GET ui} that carries no id, because that is all a client without ids
     * can say about a reload.
     * <br>
     * <br>
     * After a server restart the first request of a page that stayed open is fresh as well; its volatile values are gone with the restart anyway.
     *
     * @return true during the request that attaches a fresh page; false for every later request of the page, and outside a UI request
     */
    public boolean isFresh();
}
