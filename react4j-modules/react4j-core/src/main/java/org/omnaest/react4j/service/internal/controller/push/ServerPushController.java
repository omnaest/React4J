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
package org.omnaest.react4j.service.internal.controller.push;

import java.time.Duration;

import org.omnaest.react4j.service.internal.push.ServerPushBean;
import org.omnaest.react4j.service.internal.push.ServerPushImpl;
import org.omnaest.react4j.service.internal.push.ViewStreamRegistry;
import org.omnaest.react4j.service.internal.push.ViewStreamRegistry.OpenResult;
import org.omnaest.react4j.service.internal.push.sse.SseConnection;
import org.omnaest.react4j.service.internal.push.sse.SseEmitterFrameWriter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The push stream of one page view: {@code GET ui/push?view=<id>} (and {@code GET {languageTag}/ui/push?view=<id>}), answered as
 * {@code text/event-stream}. Registered only by {@code @EnableReactUIServerPush}; excluded from {@code @EnableReactUI}'s scan by
 * {@link ServerPushBean}.
 * <p>
 * Every refusal is decided before an emitter exists, so it is a plain status: 400 for a missing or malformed view id, 409 when the id is held
 * by a stream of another principal (the existing stream is left untouched), 503 when the maximum number of views is open or the application is
 * stopping.
 */
@RestController
@ServerPushBean
public class ServerPushController
{
    private final ObjectProvider<ViewStreamRegistry> registryProvider;

    /**
     * The registry is looked up, not required: an application whose OWN component scan reaches this package (its base package is an ancestor of
     * it) gets this controller without {@code @EnableReactUIServerPush}, and must then neither fail to start nor serve a stream - it answers 404
     * exactly as if the endpoint did not exist.
     */
    public ServerPushController(ObjectProvider<ViewStreamRegistry> registryProvider)
    {
        this.registryProvider = registryProvider;
    }

    @GetMapping(path = {"/ui/push", "{languageTag}/ui/push"}, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> openStream(@RequestParam(name = "view", required = false) String viewId, @PathVariable(name = "languageTag", required = false) String languageTag, HttpServletRequest request)
    {
        ViewStreamRegistry registry = this.registryProvider.getIfAvailable();
        if (registry == null)
        {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                 .build();
        }
        SseEmitter emitter = new SseEmitter(emitterTimeoutOf(registry).toMillis());
        OpenResult result = registry.open(viewId, ServerPushImpl.principalNameOf(request), new SseEmitterFrameWriter(emitter));
        switch (result.outcome())
        {
            case OPENED :
                SseConnection connection = result.connection();
                emitter.onCompletion(connection::close);
                emitter.onTimeout(connection::close);
                emitter.onError(error -> connection.close());
                return ResponseEntity.ok()
                                     .cacheControl(CacheControl.noStore())
                                     .header("X-Accel-Buffering", "no")
                                     .body(emitter);
            case INVALID_VIEW_ID :
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                     .build();
            case VIEW_OF_ANOTHER_PRINCIPAL :
                return ResponseEntity.status(HttpStatus.CONFLICT)
                                     .build();
            case TOO_MANY_VIEWS :
            case NOT_RUNNING :
            default :
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                                     .build();
        }
    }

    /**
     * The servlet async timeout of a stream: only a backstop, the registry closes a stream at its maximum age.
     */
    private static Duration emitterTimeoutOf(ViewStreamRegistry registry)
    {
        return registry.getSettings()
                       .maxAge()
                       .plus(registry.getSettings()
                                     .heartbeatInterval()
                                     .multipliedBy(2));
    }
}
