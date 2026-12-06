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
package org.omnaest.react4j.service.internal.push;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.omnaest.react4j.service.internal.push.sse.SseConnection;
import org.omnaest.react4j.service.internal.push.sse.SseFrameWriter;
import org.springframework.context.SmartLifecycle;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.json.JsonWriteFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * The open push views (plan-363 C2/C3): view id -&gt; its one open stream, the principal that opened it and its frame sequence.
 * <ul>
 * <li>Nothing is stored per principal, and nothing about a view outlives its stream: a view is removed the moment its stream closes. A page
 * that reconnects with the same view id (same principal) replaces its previous stream and starts a new sequence.</li>
 * <li>A push reaches the view's stream only if the pusher's principal is the one that opened it; otherwise, and for a closed view, it is
 * dropped.</li>
 * <li>{@link #sweep()} writes a keepalive comment on every stream idle for the heartbeat interval and closes every stream older than the maximum
 * age (the client reconnects and heals). Driven by the injected scheduler; tests call it directly with an injected clock.</li>
 * <li>Bounded: at most {@code maxViews} open views; a new one beyond is refused.</li>
 * <li>As a {@link SmartLifecycle} of the highest phase it stops FIRST on context close, completing every open stream before the web server's
 * graceful shutdown would wait on them (the deployer starts every service with {@code server.shutdown=graceful}).</li>
 * </ul>
 */
@Slf4j
public class ViewStreamRegistry implements SmartLifecycle
{
    public static final String   OPEN_EVENT        = "open";
    public static final String   PUSH_EVENT        = "push";
    public static final String   KEEPALIVE_COMMENT = " keepalive";
    private static final Pattern VIEW_ID_PATTERN   = Pattern.compile("[A-Za-z0-9_-]{1,128}");

    public static record Settings(Duration heartbeatInterval, Duration maxAge, int maxViews, int maxQueuedFrames) {
        public Settings {
            requirePositive(heartbeatInterval, "heartbeatInterval");
            requirePositive(maxAge, "maxAge");
            if (maxViews < 1 || maxQueuedFrames < 1)
            {
                throw new IllegalArgumentException("maxViews and maxQueuedFrames must be at least 1: " + maxViews + ", " + maxQueuedFrames);
            }
        }

        private static void requirePositive(Duration duration, String name)
        {
            if (duration == null || duration.isZero() || duration.isNegative())
            {
                throw new IllegalArgumentException(name + " must be a positive duration: " + duration);
            }
        }
    }

    public static enum OpenOutcome
    {
        OPENED, INVALID_VIEW_ID, VIEW_OF_ANOTHER_PRINCIPAL, TOO_MANY_VIEWS, NOT_RUNNING
    }

    public static record OpenResult(OpenOutcome outcome, SseConnection connection) {
        public boolean isOpened()
        {
            return this.outcome == OpenOutcome.OPENED;
        }
    }

    private final Settings                 settings;
    private final Clock                    clock;
    private final Executor                 writerExecutor;
    private final ScheduledExecutorService sweepScheduler;
    private final Map<String, View>        views        = new ConcurrentHashMap<>();
    private final ObjectMapper             objectMapper = JsonMapper.builder()
                                                                    .enable(JsonWriteFeature.ESCAPE_NON_ASCII)
                                                                    .build();
    private volatile boolean               running;
    private ScheduledFuture<?>             sweepTask;

    /**
     * @param settings
     * @param clock
     * @param writerExecutor
     *            runs the per-stream writer tasks; a task may block on a slow client, so it must not be a small shared pool
     * @param sweepScheduler
     *            runs {@link #sweep()} periodically while running; null for none (tests call {@link #sweep()} themselves)
     */
    public ViewStreamRegistry(Settings settings, Clock clock, Executor writerExecutor, ScheduledExecutorService sweepScheduler)
    {
        this.settings = settings;
        this.clock = clock;
        this.writerExecutor = writerExecutor;
        this.sweepScheduler = sweepScheduler;
    }

    /**
     * Opens the stream of a view and writes its opening frame on the calling thread (call it on the request thread, before the response object
     * is returned).
     *
     * @param viewId
     * @param principal
     *            name of the principal opening it, null for none
     * @param writer
     * @return the outcome; on {@link OpenOutcome#OPENED} with the connection
     */
    public synchronized OpenResult open(String viewId, String principal, SseFrameWriter writer)
    {
        if (viewId == null || !VIEW_ID_PATTERN.matcher(viewId)
                                              .matches())
        {
            return new OpenResult(OpenOutcome.INVALID_VIEW_ID, null);
        }
        if (!this.running)
        {
            return new OpenResult(OpenOutcome.NOT_RUNNING, null);
        }
        View existing = this.views.get(viewId);
        if (existing != null && !existing.isOwnedBy(principal))
        {
            return new OpenResult(OpenOutcome.VIEW_OF_ANOTHER_PRINCIPAL, null);
        }
        if (existing == null && this.views.size() >= this.settings.maxViews())
        {
            log.warn("Refusing a server push stream: {} views are open, the configured maximum", this.views.size());
            return new OpenResult(OpenOutcome.TOO_MANY_VIEWS, null);
        }

        SseConnection connection = new SseConnection(writer, this.writerExecutor, this.settings.maxQueuedFrames(), this.clock);
        try
        {
            connection.writeOpeningFrame(OPEN_EVENT, this.toJson(Map.of("view", viewId)));
        }
        catch (IOException e)
        {
            connection.close();
            throw new UncheckedIOException(e);
        }
        View view = new View(viewId, principal, connection);
        this.views.put(viewId, view);
        connection.onClose(() -> this.views.remove(viewId, view));
        if (existing != null)
        {
            existing.connection.close();
        }
        return new OpenResult(OpenOutcome.OPENED, connection);
    }

    /**
     * @return true if the view has an open stream opened by the given principal
     */
    public boolean isOpen(String viewId, String principal)
    {
        View view = viewId != null ? this.views.get(viewId) : null;
        return view != null && view.isOwnedBy(principal) && view.connection.isOpen();
    }

    /**
     * Enqueues a push frame on the view's stream; never blocks on the client.
     *
     * @return false if dropped: no open stream of that view and principal, or the client fell too far behind
     */
    public boolean push(String viewId, String principal, PushKind kind, String name, String text)
    {
        View view = viewId != null ? this.views.get(viewId) : null;
        return view != null && view.isOwnedBy(principal) && view.push(kind, name, text);
    }

    /**
     * Writes a keepalive comment on every idle stream and closes every stream older than the maximum age.
     */
    public void sweep()
    {
        Instant now = this.clock.instant();
        for (View view : this.views.values())
        {
            SseConnection connection = view.connection;
            if (!now.isBefore(connection.getOpenedAt()
                                        .plus(this.settings.maxAge())))
            {
                connection.close();
            }
            else if (!now.isBefore(connection.getLastFrameAt()
                                             .plus(this.settings.heartbeatInterval())))
            {
                connection.sendComment(KEEPALIVE_COMMENT);
            }
        }
    }

    public int getOpenViewCount()
    {
        return this.views.size();
    }

    public Settings getSettings()
    {
        return this.settings;
    }

    @Override
    public synchronized void start()
    {
        this.running = true;
        if (this.sweepScheduler != null && this.sweepTask == null)
        {
            long periodMillis = Math.max(50, Math.min(this.settings.heartbeatInterval()
                                                                   .toMillis(),
                                                      this.settings.maxAge()
                                                                   .toMillis())
                                             / 2);
            this.sweepTask = this.sweepScheduler.scheduleWithFixedDelay(this::sweepQuietly, periodMillis, periodMillis, TimeUnit.MILLISECONDS);
        }
    }

    /**
     * Refuses new streams and completes every open one.
     */
    @Override
    public synchronized void stop()
    {
        this.running = false;
        if (this.sweepTask != null)
        {
            this.sweepTask.cancel(false);
            this.sweepTask = null;
        }
        this.views.values()
                  .forEach(view -> view.connection.close());
    }

    @Override
    public boolean isRunning()
    {
        return this.running;
    }

    /**
     * The highest phase: stopped before every other lifecycle, in particular before the web server's graceful shutdown phase, which would
     * otherwise wait its whole timeout on the open streams.
     */
    @Override
    public int getPhase()
    {
        return Integer.MAX_VALUE;
    }

    private void sweepQuietly()
    {
        try
        {
            this.sweep();
        }
        catch (Exception e)
        {
            log.warn("Server push sweep failed", e);
        }
    }

    private String toJson(Object value)
    {
        try
        {
            return this.objectMapper.writeValueAsString(value);
        }
        catch (JsonProcessingException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private class View
    {
        private final String        viewId;
        private final String        principal;
        private final SseConnection connection;
        private long                sequence;

        private View(String viewId, String principal, SseConnection connection)
        {
            this.viewId = viewId;
            this.principal = principal;
            this.connection = connection;
        }

        private boolean isOwnedBy(String principal)
        {
            return Objects.equals(this.principal, principal);
        }

        private synchronized boolean push(PushKind kind, String name, String text)
        {
            if (!this.connection.isOpen())
            {
                return false;
            }
            Map<String, Object> frame = new LinkedHashMap<>();
            frame.put("seq", ++this.sequence);
            frame.put("kind", kind.getWireName());
            frame.put("name", name);
            if (kind.carriesText())
            {
                frame.put("text", text != null ? text : "");
            }
            return this.connection.send(PUSH_EVENT, ViewStreamRegistry.this.toJson(frame));
        }

        @Override
        public String toString()
        {
            return "View [viewId=" + this.viewId + "]";
        }
    }
}
