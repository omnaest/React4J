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

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * {@link SseFrameWriter} over a Spring MVC {@link SseEmitter}. A frame sent before the emitter is returned to Spring is buffered by the emitter
 * and flushed when Spring initializes it, on the request thread.
 */
public class SseEmitterFrameWriter implements SseFrameWriter
{
    private final SseEmitter emitter;

    public SseEmitterFrameWriter(SseEmitter emitter)
    {
        this.emitter = emitter;
    }

    @Override
    public void event(String name, String data) throws IOException
    {
        this.emitter.send(SseEmitter.event()
                                    .name(name)
                                    .data(data));
    }

    @Override
    public void comment(String text) throws IOException
    {
        this.emitter.send(SseEmitter.event()
                                    .comment(text));
    }

    @Override
    public void complete()
    {
        try
        {
            this.emitter.complete();
        }
        catch (RuntimeException e)
        {
            // already completed or the response is gone; nothing left to end
        }
    }
}
