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
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import lombok.extern.slf4j.Slf4j;

/**
 * One open server-sent-events stream, domain free (plan-363: shaped so a later lift to a Commons SSE helper is a file move).
 * <ul>
 * <li>{@link #writeOpeningFrame(String, String)} writes synchronously on the calling thread. Call it on the request thread BEFORE the response
 * object is returned to the framework and before the connection is shared: the response is then committed on the request thread, never off it
 * (memory {@code sse-mimeheaders-npe-is-an-off-thread-commit-race-send-the-first-frame-before-returning-the-emitter}).</li>
 * <li>Every later frame ({@link #send(String, String)}, {@link #sendComment(String)}) is only enqueued: the calling thread never writes and so is
 * never blocked by a slow or dead client. One writer task at a time drains the queue on the given executor.</li>
 * <li>The queue is bounded: a client that falls more than {@code maxQueuedFrames} frames behind is closed (its frames dropped), not buffered
 * without limit.</li>
 * <li>{@link #close()} is idempotent, notifies the close listeners once, drops what is still queued and completes the response on the executor, so
 * closing never blocks either.</li>
 * </ul>
 */
@Slf4j
public class SseConnection
{
    private final SseFrameWriter writer;
    private final Executor       writerExecutor;
    private final int            maxQueuedFrames;
    private final Clock          clock;
    private final Instant        openedAt;
    private final Queue<Frame>   queue          = new ConcurrentLinkedQueue<>();
    private final AtomicInteger  queuedFrames   = new AtomicInteger();
    private final AtomicBoolean  writerActive   = new AtomicBoolean();
    private final AtomicBoolean  closed         = new AtomicBoolean();
    private final List<Runnable> closeListeners = new ArrayList<>();
    private volatile Instant     lastFrameAt;

    public SseConnection(SseFrameWriter writer, Executor writerExecutor, int maxQueuedFrames, Clock clock)
    {
        this.writer = writer;
        this.writerExecutor = writerExecutor;
        this.maxQueuedFrames = maxQueuedFrames;
        this.clock = clock;
        this.openedAt = clock.instant();
        this.lastFrameAt = this.openedAt;
    }

    /**
     * Writes the first frame synchronously on the calling thread; see the class comment for why it must be the request thread.
     */
    public void writeOpeningFrame(String eventName, String data) throws IOException
    {
        this.writer.event(eventName, data);
        this.lastFrameAt = this.clock.instant();
    }

    /**
     * Enqueues an event frame.
     *
     * @return false if the frame was dropped: the connection is closed, or this frame overflowed the queue (which closes it)
     */
    public boolean send(String eventName, String data)
    {
        return this.enqueue(new EventFrame(eventName, data));
    }

    /**
     * Enqueues a comment frame.
     *
     * @return false if the frame was dropped
     */
    public boolean sendComment(String text)
    {
        return this.enqueue(new CommentFrame(text));
    }

    public boolean isOpen()
    {
        return !this.closed.get();
    }

    public Instant getOpenedAt()
    {
        return this.openedAt;
    }

    /**
     * @return when the last frame was written or enqueued
     */
    public Instant getLastFrameAt()
    {
        return this.lastFrameAt;
    }

    /**
     * Registers a listener run once when the connection closes, whatever closed it. Runs at once if it is already closed.
     */
    public SseConnection onClose(Runnable listener)
    {
        boolean alreadyClosed;
        synchronized (this.closeListeners)
        {
            alreadyClosed = this.closed.get();
            if (!alreadyClosed)
            {
                this.closeListeners.add(listener);
            }
        }
        if (alreadyClosed)
        {
            this.runQuietly(listener);
        }
        return this;
    }

    public void close()
    {
        if (this.closed.compareAndSet(false, true))
        {
            this.queue.clear();
            this.queuedFrames.set(0);
            List<Runnable> listeners;
            synchronized (this.closeListeners)
            {
                listeners = new ArrayList<>(this.closeListeners);
                this.closeListeners.clear();
            }
            listeners.forEach(this::runQuietly);
            if (!this.execute(this::completeQuietly))
            {
                // the executor is shut down (context stopping): complete here, a completion must not be lost
                this.completeQuietly();
            }
        }
    }

    private boolean enqueue(Frame frame)
    {
        if (this.closed.get())
        {
            return false;
        }
        if (this.queuedFrames.incrementAndGet() > this.maxQueuedFrames)
        {
            log.debug("SSE client fell more than {} frames behind, closing its stream", this.maxQueuedFrames);
            this.close();
            return false;
        }
        this.queue.add(frame);
        this.lastFrameAt = this.clock.instant();
        this.scheduleWriter();
        return true;
    }

    private void scheduleWriter()
    {
        if (this.writerActive.compareAndSet(false, true))
        {
            if (!this.execute(this::writeQueuedFrames))
            {
                this.writerActive.set(false);
                this.close();
            }
        }
    }

    private void writeQueuedFrames()
    {
        do
        {
            Frame frame;
            while (!this.closed.get() && (frame = this.queue.poll()) != null)
            {
                this.queuedFrames.decrementAndGet();
                try
                {
                    frame.writeTo(this.writer);
                }
                catch (Exception e)
                {
                    log.debug("SSE write failed, closing the stream: {}", e.toString());
                    this.close();
                }
            }
            this.writerActive.set(false);
        }
        while (!this.closed.get() && !this.queue.isEmpty() && this.writerActive.compareAndSet(false, true));
    }

    private boolean execute(Runnable task)
    {
        try
        {
            this.writerExecutor.execute(task);
            return true;
        }
        catch (RejectedExecutionException e)
        {
            return false;
        }
    }

    private void completeQuietly()
    {
        try
        {
            this.writer.complete();
        }
        catch (Exception e)
        {
            log.debug("SSE complete failed: {}", e.toString());
        }
    }

    private void runQuietly(Runnable runnable)
    {
        try
        {
            runnable.run();
        }
        catch (Exception e)
        {
            log.warn("SSE close listener failed", e);
        }
    }

    private static interface Frame
    {
        void writeTo(SseFrameWriter writer) throws IOException;
    }

    private static record EventFrame(String name, String data) implements Frame {
        @Override
        public void writeTo(SseFrameWriter writer) throws IOException
        {
            writer.event(this.name, this.data);
        }
    }

    private static record CommentFrame(String text) implements Frame {
        @Override
        public void writeTo(SseFrameWriter writer) throws IOException
        {
            writer.comment(this.text);
        }
    }
}
