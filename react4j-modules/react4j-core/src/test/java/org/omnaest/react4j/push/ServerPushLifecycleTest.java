package org.omnaest.react4j.push;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.EnableReactUIServerPush;
import org.omnaest.react4j.push.SseStreams.Frame;
import org.omnaest.react4j.service.internal.push.PushViewImpl;
import org.omnaest.react4j.service.internal.push.ViewStreamRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * plan-363 S1 AE6 through the real Spring wiring (the scheduler, the configured durations): keepalive comments flow on an idle stream, and a
 * stream at its maximum age is completed. Short durations via the {@code react4j.push.*} properties.
 */
@SpringBootTest(classes = ServerPushLifecycleTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK, properties = {"react4j.push.heartbeat-interval=100ms", "react4j.push.max-age=1500ms"})
@AutoConfigureMockMvc
public class ServerPushLifecycleTest
{
    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIServerPush
    public static class TestApplication
    {
    }

    @Autowired
    private MockMvc            mockMvc;

    @Autowired
    private ViewStreamRegistry registry;

    @Test
    public void testKeepaliveCommentsFlowOnAnIdleStreamAfterTheOpeningFrame() throws Exception
    {
        MvcResult stream = this.openStream(UUID.randomUUID()
                                               .toString());

        List<Frame> frames = SseStreams.awaitFrames(stream, all -> keepaliveCount(all) >= 2, Duration.ofSeconds(3));

        assertEquals("open", frames.get(0)
                                   .event(),
                     "the opening frame comes before any keepalive: " + frames);
        assertTrue(keepaliveCount(frames) >= 2, SseStreams.contentOf(stream));
        assertTrue(SseStreams.contentOf(stream)
                             .contains("\n: keepalive\n"),
                   "the comment frame on the wire: " + SseStreams.contentOf(stream));
    }

    @Test
    public void testAStreamAtItsMaximumAgeIsCompletedAndItsViewClosed() throws Exception
    {
        String viewId = UUID.randomUUID()
                            .toString();
        long start = System.nanoTime();
        MvcResult stream = this.openStream(viewId);
        PushViewImpl view = new PushViewImpl(this.registry, viewId, null);
        assertTrue(view.isOpen());

        stream.getAsyncResult(5000);
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertTrue(elapsed.compareTo(Duration.ofMillis(1400)) >= 0, "completed by its maximum age, not earlier: " + elapsed);
        assertFalse(view.isOpen());
        view.appendText("reply", "dropped without an exception");
    }

    private MvcResult openStream(String viewId) throws Exception
    {
        return this.mockMvc.perform(get("/ui/push").param("view", viewId))
                           .andExpect(request().asyncStarted())
                           .andReturn();
    }

    private static long keepaliveCount(List<Frame> frames)
    {
        return frames.stream()
                     .filter(frame -> " keepalive".equals(frame.comment()))
                     .count();
    }
}
