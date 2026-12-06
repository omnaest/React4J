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
package org.omnaest.react4j.service.internal.configuration;

import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import org.omnaest.react4j.push.ServerPush;
import org.omnaest.react4j.service.internal.controller.push.ServerPushController;
import org.omnaest.react4j.service.internal.push.ServerPushBean;
import org.omnaest.react4j.service.internal.push.ServerPushImpl;
import org.omnaest.react4j.service.internal.push.ViewStreamRegistry;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Imported by {@code @EnableReactUIServerPush} only (excluded from {@code @EnableReactUI}'s scan by {@link ServerPushBean}).
 * <p>
 * Properties (each optional):
 * <ul>
 * <li>{@code react4j.push.heartbeat-interval} (default {@code 15s}): a {@code : keepalive} comment is written on a stream idle this long</li>
 * <li>{@code react4j.push.max-age} (default {@code 10m}): a stream this old is closed; the page reconnects and heals</li>
 * <li>{@code react4j.push.max-views} (default {@code 1000}): open views at most; a further stream is refused with 503</li>
 * <li>{@code react4j.push.max-queued-frames} (default {@code 1024}): frames a client may fall behind before its stream is closed</li>
 * </ul>
 * Publishes no executor bean: the two executors are private to the push channel, so an application autowiring an executor by type is not
 * affected.
 */
@Configuration
@ServerPushBean
@Import(ServerPushController.class)
public class ServerPushConfiguration implements DisposableBean
{
    /** a writer task may block on a slow client for the socket timeout, so one virtual thread per active writer, not a small pool */
    private final ExecutorService          writerExecutor = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService sweepScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> Thread.ofPlatform()
                                                                                                                         .name("react4j-push-sweep")
                                                                                                                         .daemon(true)
                                                                                                                         .unstarted(runnable));

    @Bean
    public ViewStreamRegistry reactUIServerPushViewStreamRegistry(@Value("${react4j.push.heartbeat-interval:15s}") String heartbeatInterval, @Value("${react4j.push.max-age:10m}") String maxAge, @Value("${react4j.push.max-views:1000}") int maxViews, @Value("${react4j.push.max-queued-frames:1024}") int maxQueuedFrames)
    {
        ViewStreamRegistry.Settings settings = new ViewStreamRegistry.Settings(DurationStyle.detectAndParse(heartbeatInterval),
                                                                               DurationStyle.detectAndParse(maxAge), maxViews, maxQueuedFrames);
        return new ViewStreamRegistry(settings, Clock.systemUTC(), this.writerExecutor, this.sweepScheduler);
    }

    @Bean
    public ServerPush reactUIServerPush(ViewStreamRegistry viewStreamRegistry)
    {
        return new ServerPushImpl(viewStreamRegistry);
    }

    @Override
    public void destroy()
    {
        this.sweepScheduler.shutdownNow();
        this.writerExecutor.shutdownNow();
    }
}
