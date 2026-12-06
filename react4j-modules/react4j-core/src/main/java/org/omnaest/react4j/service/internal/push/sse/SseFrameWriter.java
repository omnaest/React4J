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
package org.omnaest.react4j.service.internal.push.sse;

import java.io.IOException;

/**
 * The wire end of one {@code text/event-stream} response: writes one frame at a time. Domain free. A call may block on a slow client, which is
 * why only an {@link SseConnection}'s writer task calls it once the connection is shared.
 */
public interface SseFrameWriter
{
    /**
     * Writes {@code event: name} and {@code data: data} as one frame.
     */
    public void event(String name, String data) throws IOException;

    /**
     * Writes a comment frame ({@code :text}), which every client ignores; it keeps proxies and the client from timing out an idle stream.
     */
    public void comment(String text) throws IOException;

    /**
     * Ends the response. Must not throw.
     */
    public void complete();
}
