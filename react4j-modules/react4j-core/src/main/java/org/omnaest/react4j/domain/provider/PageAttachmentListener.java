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
 * A reaction to a freshly loaded browser page. Declare any Spring bean implementing it (use {@code @Order} to order several); the framework calls
 * every one of them once per fresh attach (see {@link PageAttachment#isFresh()}), on the request thread and <b>before</b> the request is handled,
 * so whatever a listener changes is already visible in the render of that same request.
 * <br>
 * <br>
 * A listener that throws is logged and skipped; the request is handled as if it had not been there. The {@link PageAttachment} passed in is the
 * same request-bound bean that can be injected anywhere: it answers for the request being handled, so do not keep it for later.
 */
@FunctionalInterface
public interface PageAttachmentListener
{
    /**
     * @param attachment
     *            the fresh page; {@link PageAttachment#isFresh()} is true for the duration of the call
     */
    public void onFreshAttach(PageAttachment attachment);
}
