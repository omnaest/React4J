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
 * UI state that belongs to one browser page and to nothing longer: an open dialog, an expanded menu, a dismissed banner. It is gone after a
 * reload, it is kept while the page only reconnects its push stream or navigates back and forth, and a second tab never shares it. The framework
 * holds it, bounded and per user and page, so the application keeps no map of its own.
 * <br>
 * <br>
 * <b>Usage.</b> Replace the application field that holds the state, which is shared by every tab and survives every reload, with a handle:
 *
 * <pre>
 * // before: private final AtomicBoolean dialogOpen = new AtomicBoolean(false);
 * private final VolatileValue&lt;Boolean&gt; dialogOpen;
 *
 * MyProvider(VolatileUIState volatileUIState)
 * {
 *     this.dialogOpen = volatileUIState.value("dialogOpen", false);
 * }
 *
 * // read it inside a RerenderingContainer content function (a root consumer runs once, at startup, with no page):
 * factory.newRerenderingContainer()
 *        .withContent(f -&gt; this.dialogOpen.get() ? f.newText().addNonTranslatedText("dialog") : f.newText().addNonTranslatedText("-"))
 *
 * // set it in a handler:
 * factory.newButton().withName("Open").onClick(() -&gt; this.dialogOpen.set(true))
 * </pre>
 *
 * <b>Volatile or navigational?</b> Ask what the user expects after a reload. State that is only a <i>mode of this view</i> (a dialog, a menu, a
 * banner) is volatile. State that is <i>where the user is</i> (the selected item, the open view) is navigational: keep it in the application as
 * before, or in the URL ({@link RequestLocation}, {@link Navigator}); this API does not touch it. <b>Draft input that carries real work</b> (a
 * half-written text, a filled form) is neither: it is durable, kept by the application so that a reload or a second tab cannot lose it. Volatile
 * state may vanish at any time without harm: the framework keeps a bounded number of pages and forgets the least recently used one beyond that
 * ({@code react4j.attachment.max-pages}, default 1000).
 * <br>
 * <br>
 * The values live in server memory only: a server restart resets all of them. The scope of one value is (principal, page id, name), where the
 * principal is {@link jakarta.servlet.http.HttpServletRequest#getUserPrincipal()} and the page is identified as described at
 * {@link PageAttachment}. A client that sends no page id shares one page per principal, and that page is reset by every {@code GET ui} without an
 * id.
 *
 * @see VolatileValue
 * @see PageAttachment
 * @see PageAttachmentListener
 */
public interface VolatileUIState
{
    /**
     * Declares a volatile value. Cheap, holds no request and creates no state: call it once and keep the handle, or call it again whenever needed.
     *
     * @param name
     *            the name of the value, unique within the application; not blank
     * @param defaultValue
     *            what every page sees until it sets something else; setting a value equal to it frees the memory of that value
     * @param <T>
     *            the type of the value
     * @return the handle; its {@link VolatileValue#get()}, {@link VolatileValue#set(Object)} and {@link VolatileValue#reset()} act on the page of
     *         the request bound to the calling thread
     * @throws IllegalArgumentException
     *             if the name is blank
     */
    public <T> VolatileValue<T> value(String name, T defaultValue);
}
