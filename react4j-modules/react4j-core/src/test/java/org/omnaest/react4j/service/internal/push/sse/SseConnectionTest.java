package org.omnaest.react4j.service.internal.push.sse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/**
 * plan-363 S1: the domain-free stream mechanics. The fake writer stands at the real external boundary (the HTTP response); the executors are
 * real.
 */
public class SseConnectionTest
{
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-06T10:00:00Z"), ZoneOffset.UTC);

    @Test
    public void testTheOpeningFrameIsWrittenOnTheCallingThreadAndLaterFramesOnlyByTheWriterTask() throws Exception
    {
        RecordingWriter writer = new RecordingWriter();
        List<Runnable> pendingTasks = new ArrayList<>();
        SseConnection connection = new SseConnection(writer, pendingTasks::add, 10, CLOCK);

        connection.writeOpeningFrame("open", "{}");
        assertEquals(List.of("event open {}"), writer.frames, "the opening frame is written at once, before the call returns");
        assertSame(Thread.currentThread(), writer.threads.get(0));

        assertTrue(connection.send("push", "one"));
        assertTrue(connection.sendComment(" keepalive"));
        assertEquals(List.of("event open {}"), writer.frames, "a later frame is only enqueued, the sending thread does not write");

        pendingTasks.forEach(Runnable::run);
        assertEquals(List.of("event open {}", "event push one", "comment  keepalive"), writer.frames);
    }

    @Test
    public void testFramesQueuedBehindASlowWriterAreWrittenInTheOrderTheyWereSent()
    {
        RecordingWriter writer = new RecordingWriter();
        List<Runnable> pendingTasks = new ArrayList<>();
        SseConnection connection = new SseConnection(writer, pendingTasks::add, 10, CLOCK);

        connection.send("push", "1");
        connection.send("push", "2");
        connection.send("push", "3");
        assertEquals(1, pendingTasks.size(), "one writer task drains all queued frames");
        pendingTasks.forEach(Runnable::run);

        assertEquals(List.of("event push 1", "event push 2", "event push 3"), writer.frames);
    }

    @Test
    public void testABlockedClientNeverBlocksTheSendingThreadAndFallingBehindClosesTheStream() throws Exception
    {
        CountDownLatch clientUnblocked = new CountDownLatch(1);
        RecordingWriter writer = new RecordingWriter();
        writer.blockOnEvent = clientUnblocked;
        AtomicInteger closeNotifications = new AtomicInteger();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor())
        {
            SseConnection connection = new SseConnection(writer, executor, 3, CLOCK).onClose(closeNotifications::incrementAndGet);

            long start = System.nanoTime();
            List<Boolean> accepted = new ArrayList<>();
            for (int index = 0; index < 20; index++)
            {
                accepted.add(connection.send("push", "frame" + index));
            }
            Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

            assertTrue(elapsed.compareTo(Duration.ofSeconds(1)) < 0, "20 sends against a blocked client took " + elapsed);
            assertFalse(connection.isOpen(), "a client more than 3 frames behind is closed");
            assertTrue(accepted.contains(Boolean.FALSE), "frames beyond the bound are dropped: " + accepted);
            assertFalse(connection.send("push", "late"), "a closed connection drops a frame");
            assertEquals(1, closeNotifications.get());
            clientUnblocked.countDown();
        }
    }

    @Test
    public void testCloseIsIdempotentNotifiesEachListenerOnceAndCompletesTheResponse()
    {
        RecordingWriter writer = new RecordingWriter();
        SseConnection connection = new SseConnection(writer, Runnable::run, 10, CLOCK);
        AtomicInteger notifications = new AtomicInteger();
        connection.onClose(notifications::incrementAndGet);

        connection.close();
        connection.close();

        assertFalse(connection.isOpen());
        assertEquals(1, notifications.get());
        assertEquals(List.of("complete"), writer.frames);

        AtomicInteger lateListener = new AtomicInteger();
        connection.onClose(lateListener::incrementAndGet);
        assertEquals(1, lateListener.get(), "a listener added after the close runs at once");
        assertFalse(connection.sendComment("x"));
        assertEquals(List.of("complete"), writer.frames);
    }

    @Test
    public void testAFailingWriteClosesTheStream()
    {
        RecordingWriter writer = new RecordingWriter();
        writer.failOnEvent = true;
        SseConnection connection = new SseConnection(writer, Runnable::run, 10, CLOCK);
        AtomicInteger notifications = new AtomicInteger();
        connection.onClose(notifications::incrementAndGet);

        connection.send("push", "x");

        assertFalse(connection.isOpen());
        assertEquals(1, notifications.get());
    }

    @Test
    public void testTheLastFrameTimeFollowsEveryFrame()
    {
        Instant[] now = {Instant.parse("2026-12-06T10:00:00Z")};
        Clock clock = new Clock() {
            @Override
            public Instant instant()
            {
                return now[0];
            }

            @Override
            public ZoneOffset getZone()
            {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone)
            {
                return this;
            }
        };
        SseConnection connection = new SseConnection(new RecordingWriter(), Runnable::run, 10, clock);
        assertEquals(now[0], connection.getOpenedAt());

        now[0] = now[0].plusSeconds(5);
        connection.sendComment("x");

        assertEquals(Instant.parse("2026-12-06T10:00:05Z"), connection.getLastFrameAt());
        assertEquals(Instant.parse("2026-12-06T10:00:00Z"), connection.getOpenedAt());
    }

    private static class RecordingWriter implements SseFrameWriter
    {
        private final List<String> frames  = new CopyOnWriteArrayList<>();
        private final List<Thread> threads = new CopyOnWriteArrayList<>();
        private CountDownLatch     blockOnEvent;
        private boolean            failOnEvent;

        @Override
        public void event(String name, String data) throws IOException
        {
            this.threads.add(Thread.currentThread());
            if (this.failOnEvent)
            {
                throw new IOException("broken pipe");
            }
            if (this.blockOnEvent != null)
            {
                try
                {
                    this.blockOnEvent.await(10, TimeUnit.SECONDS);
                }
                catch (InterruptedException e)
                {
                    Thread.currentThread()
                          .interrupt();
                }
            }
            this.frames.add("event " + name + " " + data);
        }

        @Override
        public void comment(String text) throws IOException
        {
            this.frames.add("comment " + text);
        }

        @Override
        public void complete()
        {
            this.frames.add("complete");
        }
    }
}
