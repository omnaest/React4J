package org.omnaest.react4j.service.internal.push;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.service.internal.push.ViewStreamRegistry.OpenOutcome;
import org.omnaest.react4j.service.internal.push.ViewStreamRegistry.Settings;
import org.omnaest.react4j.service.internal.push.sse.SseFrameWriter;
import org.springframework.boot.web.context.WebServerGracefulShutdownLifecycle;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * plan-363 S1, AE4 and AE6 at the registry: an injected clock and no scheduler ({@link ViewStreamRegistry#sweep()} is called directly), writes
 * run on the calling thread, and the fake writer stands at the real external boundary (the HTTP response). No mocks.
 */
public class ViewStreamRegistryTest
{
    private static final Settings SETTINGS = new Settings(Duration.ofSeconds(15), Duration.ofMinutes(10), 3, 100);

    private final MutableClock    clock    = new MutableClock(Instant.parse("2026-12-06T10:00:00Z"));

    private ViewStreamRegistry newStartedRegistry(Settings settings)
    {
        ViewStreamRegistry registry = new ViewStreamRegistry(settings, this.clock, Runnable::run, null);
        registry.start();
        return registry;
    }

    @Test
    public void testOpeningWritesTheOpeningFrameFirstAndTheViewIsOpen()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter writer = new RecordingWriter();

        assertEquals(OpenOutcome.OPENED, registry.open("viewA", null, writer)
                                                 .outcome());

        assertEquals(List.of("event open {\"view\":\"viewA\"}"), writer.frames);
        assertTrue(registry.isOpen("viewA", null));
    }

    @Test
    public void testPushFramesCarryAnIncreasingSequenceKindNameAndTextAndARerenderNoText()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter writer = new RecordingWriter();
        registry.open("viewA", "alice", writer);

        assertTrue(registry.push("viewA", "alice", PushKind.APPEND_TEXT, "reply", "al"));
        assertTrue(registry.push("viewA", "alice", PushKind.APPEND_TEXT, "reply", "pha"));
        assertTrue(registry.push("viewA", "alice", PushKind.SET_TEXT, "reply", null));
        assertTrue(registry.push("viewA", "alice", PushKind.RERENDER, "transcript", "ignored"));

        assertEquals(List.of("event open {\"view\":\"viewA\"}", //
                             "event push {\"seq\":1,\"kind\":\"appendText\",\"name\":\"reply\",\"text\":\"al\"}",
                             "event push {\"seq\":2,\"kind\":\"appendText\",\"name\":\"reply\",\"text\":\"pha\"}",
                             "event push {\"seq\":3,\"kind\":\"setText\",\"name\":\"reply\",\"text\":\"\"}",
                             "event push {\"seq\":4,\"kind\":\"rerender\",\"name\":\"transcript\"}"),
                     writer.frames);
    }

    @Test
    public void testPushedTextIsOneJsonStringWhateverItContains() throws Exception
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter writer = new RecordingWriter();
        registry.open("viewA", null, writer);
        String text = "<b>x</b> \"quoted\"\nline two \u00e4 \u2028";

        registry.push("viewA", null, PushKind.APPEND_TEXT, "reply", text);

        String data = writer.frames.get(1)
                                   .substring("event push ".length());
        assertFalse(data.contains("\n") || data.contains("\u2028") || data.contains("\u00e4"), "one ASCII line on the wire: " + data);
        assertEquals(text, new ObjectMapper().readTree(data)
                                             .get("text")
                                             .textValue());
    }

    @Test
    public void testAViewResolvesOnlyForThePrincipalThatOpenedItAndNullEqualsNull()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter aliceWriter = new RecordingWriter();
        RecordingWriter anonymousWriter = new RecordingWriter();
        registry.open("aliceView", "alice", aliceWriter);
        registry.open("anonymousView", null, anonymousWriter);

        assertTrue(registry.isOpen("aliceView", "alice"));
        assertFalse(registry.isOpen("aliceView", "bob"));
        assertFalse(registry.isOpen("aliceView", null));
        assertFalse(registry.push("aliceView", "bob", PushKind.APPEND_TEXT, "reply", "x"));
        assertTrue(registry.isOpen("anonymousView", null));
        assertFalse(registry.isOpen("anonymousView", "alice"));

        assertEquals(1, aliceWriter.frames.size(), "nothing but the opening frame: " + aliceWriter.frames);
    }

    @Test
    public void testAPushForOneViewNeverReachesAnotherViewOfTheSamePrincipal()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter writerA = new RecordingWriter();
        RecordingWriter writerB = new RecordingWriter();
        registry.open("viewA", "alice", writerA);
        registry.open("viewB", "alice", writerB);

        registry.push("viewA", "alice", PushKind.APPEND_TEXT, "reply", "onlyA");

        assertEquals(2, writerA.frames.size());
        assertEquals(List.of("event open {\"view\":\"viewB\"}"), writerB.frames);
    }

    @Test
    public void testAnIdleStreamGetsAKeepaliveCommentOnlyAfterTheHeartbeatIntervalAndAFrameResetsTheIdleTime()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter writer = new RecordingWriter();
        registry.open("viewA", null, writer);

        this.clock.advance(Duration.ofSeconds(14));
        registry.sweep();
        assertEquals(1, writer.frames.size(), "not idle long enough yet: " + writer.frames);

        this.clock.advance(Duration.ofSeconds(1));
        registry.sweep();
        assertEquals("comment  keepalive", writer.frames.get(1));

        this.clock.advance(Duration.ofSeconds(10));
        registry.push("viewA", null, PushKind.RERENDER, "transcript", null);
        this.clock.advance(Duration.ofSeconds(10));
        registry.sweep();
        assertEquals(3, writer.frames.size(), "the push 10s ago reset the idle time: " + writer.frames);
    }

    @Test
    public void testAStreamAtItsMaximumAgeIsClosedAndAPushToItIsDroppedWithoutException()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter writer = new RecordingWriter();
        registry.open("viewA", null, writer);
        PushViewImpl view = new PushViewImpl(registry, "viewA", null);

        this.clock.advance(Duration.ofMinutes(10)
                                   .minusSeconds(1));
        registry.sweep();
        assertTrue(view.isOpen());

        this.clock.advance(Duration.ofSeconds(1));
        registry.sweep();

        assertFalse(view.isOpen());
        assertEquals("complete", writer.frames.get(writer.frames.size() - 1));
        int framesAtClose = writer.frames.size();
        view.appendText("reply", "dropped")
            .setText("reply", "dropped")
            .rerender("transcript");
        assertEquals(framesAtClose, writer.frames.size());
        assertEquals(0, registry.getOpenViewCount(), "nothing about a closed view is kept");
    }

    @Test
    public void testAReconnectOfTheSamePrincipalReplacesTheStreamAndAHandleReachesTheNewOne()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter first = new RecordingWriter();
        RecordingWriter second = new RecordingWriter();
        registry.open("viewA", "alice", first);
        PushViewImpl handle = new PushViewImpl(registry, "viewA", "alice");
        handle.appendText("reply", "x");

        assertEquals(OpenOutcome.OPENED, registry.open("viewA", "alice", second)
                                                 .outcome());
        handle.appendText("reply", "y");

        assertEquals("complete", first.frames.get(first.frames.size() - 1), "the replaced stream is completed");
        assertEquals(List.of("event open {\"view\":\"viewA\"}", "event push {\"seq\":1,\"kind\":\"appendText\",\"name\":\"reply\",\"text\":\"y\"}"),
                     second.frames, "a new stream starts a new sequence");
        assertEquals(1, registry.getOpenViewCount());
    }

    @Test
    public void testAViewIdHeldByAnotherPrincipalIsRefusedAndItsStreamLeftUntouched()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        RecordingWriter aliceWriter = new RecordingWriter();
        registry.open("viewA", "alice", aliceWriter);

        assertEquals(OpenOutcome.VIEW_OF_ANOTHER_PRINCIPAL, registry.open("viewA", "bob", new RecordingWriter())
                                                                    .outcome());

        assertTrue(registry.isOpen("viewA", "alice"));
        assertEquals(1, aliceWriter.frames.size());
    }

    @Test
    public void testTheNumberOfOpenViewsIsBounded()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        registry.open("view1", null, new RecordingWriter());
        RecordingWriter second = new RecordingWriter();
        registry.open("view2", null, second);
        registry.open("view3", null, new RecordingWriter());

        assertEquals(OpenOutcome.TOO_MANY_VIEWS, registry.open("view4", null, new RecordingWriter())
                                                         .outcome());
        assertEquals(OpenOutcome.OPENED, registry.open("view2", null, new RecordingWriter())
                                                 .outcome(),
                     "a reconnect of an open view is not a new view");

        this.clock.advance(Duration.ofMinutes(10));
        registry.sweep();
        assertEquals(OpenOutcome.OPENED, registry.open("view4", null, new RecordingWriter())
                                                 .outcome());
    }

    @Test
    public void testMalformedViewIdsAreRefused()
    {
        ViewStreamRegistry registry = this.newStartedRegistry(SETTINGS);
        for (String viewId : new String[] {null, "", "a b", "../x", "a".repeat(129), "\u00e4"})
        {
            assertEquals(OpenOutcome.INVALID_VIEW_ID, registry.open(viewId, null, new RecordingWriter())
                                                              .outcome(),
                         String.valueOf(viewId));
        }
        assertEquals(OpenOutcome.OPENED, registry.open("a".repeat(128), null, new RecordingWriter())
                                                 .outcome());
    }

    @Test
    public void testStopCompletesEveryOpenStreamAndRefusesNewOnesUntilStartedAgain()
    {
        ViewStreamRegistry registry = new ViewStreamRegistry(SETTINGS, this.clock, Runnable::run, null);
        assertEquals(OpenOutcome.NOT_RUNNING, registry.open("viewA", null, new RecordingWriter())
                                                      .outcome());
        registry.start();
        RecordingWriter writerA = new RecordingWriter();
        RecordingWriter writerB = new RecordingWriter();
        registry.open("viewA", null, writerA);
        registry.open("viewB", "alice", writerB);

        registry.stop();

        assertFalse(registry.isRunning());
        assertEquals("complete", writerA.frames.get(writerA.frames.size() - 1));
        assertEquals("complete", writerB.frames.get(writerB.frames.size() - 1));
        assertEquals(0, registry.getOpenViewCount());
        assertEquals(OpenOutcome.NOT_RUNNING, registry.open("viewC", null, new RecordingWriter())
                                                      .outcome());
        registry.start();
        assertEquals(OpenOutcome.OPENED, registry.open("viewC", null, new RecordingWriter())
                                                 .outcome());
    }

    @Test
    public void testTheRegistryStopsBeforeTheWebServersGracefulShutdownWaitsOnOpenRequests()
    {
        ViewStreamRegistry registry = new ViewStreamRegistry(SETTINGS, this.clock, Runnable::run, null);

        assertTrue(registry.getPhase() > WebServerGracefulShutdownLifecycle.SMART_LIFECYCLE_PHASE,
                   "a higher phase stops first: " + registry.getPhase() + " vs " + WebServerGracefulShutdownLifecycle.SMART_LIFECYCLE_PHASE);
        assertTrue(registry.isAutoStartup());
    }

    private static class RecordingWriter implements SseFrameWriter
    {
        private final List<String> frames = new CopyOnWriteArrayList<>();

        @Override
        public void event(String name, String data)
        {
            this.frames.add("event " + name + " " + data);
        }

        @Override
        public void comment(String text)
        {
            this.frames.add("comment " + text);
        }

        @Override
        public void complete()
        {
            this.frames.add("complete");
        }
    }

    private static class MutableClock extends Clock
    {
        private volatile Instant now;

        private MutableClock(Instant now)
        {
            this.now = now;
        }

        private void advance(Duration duration)
        {
            this.now = this.now.plus(duration);
        }

        @Override
        public Instant instant()
        {
            return this.now;
        }

        @Override
        public ZoneId getZone()
        {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone)
        {
            return this;
        }
    }
}
