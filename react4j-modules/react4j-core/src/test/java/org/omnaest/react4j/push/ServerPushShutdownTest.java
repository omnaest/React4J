package org.omnaest.react4j.push;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.EnableReactUI;
import org.omnaest.react4j.EnableReactUIServerPush;
import org.omnaest.react4j.service.internal.push.ViewStreamRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * plan-363 S1 AE6: stopping the application context (what a graceful shutdown does first, see
 * {@code ViewStreamRegistryTest#testTheRegistryStopsBeforeTheWebServersGracefulShutdownWaitsOnOpenRequests}) completes every open stream
 * promptly, with the default (long) maximum age, so nothing but the stop can have completed them. Own context, discarded afterwards.
 */
@SpringBootTest(classes = ServerPushShutdownTest.TestApplication.class, webEnvironment = WebEnvironment.MOCK, properties = {"react4j.push.max-views=50", "react4j.push.max-queued-frames=64"})
@AutoConfigureMockMvc
@DirtiesContext
public class ServerPushShutdownTest
{
    private static final Duration PROMPTLY = Duration.ofSeconds(2);

    @SpringBootApplication
    @EnableReactUI
    @EnableReactUIServerPush
    public static class TestApplication
    {
    }

    @Autowired
    private MockMvc                        mockMvc;

    @Autowired
    private ConfigurableApplicationContext context;

    @Autowired
    private ViewStreamRegistry             registry;

    @Test
    public void testStoppingTheContextCompletesEveryOpenStreamPromptlyAndRefusesNewStreams() throws Exception
    {
        String viewA = UUID.randomUUID()
                           .toString();
        String viewB = UUID.randomUUID()
                           .toString();
        MvcResult streamA = this.openStream(viewA);
        MvcResult streamB = this.openStream(viewB);
        assertEquals(2, this.registry.getOpenViewCount());

        try
        {
            long start = System.nanoTime();
            this.context.stop();
            streamA.getAsyncResult(PROMPTLY.toMillis());
            streamB.getAsyncResult(PROMPTLY.toMillis());
            Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

            assertTrue(elapsed.compareTo(PROMPTLY) < 0, "completed in " + elapsed);
            assertFalse(this.registry.isOpen(viewA, null));
            assertEquals(0, this.registry.getOpenViewCount());
            this.mockMvc.perform(get("/ui/push").param("view", UUID.randomUUID()
                                                                   .toString()))
                        .andExpect(status().isServiceUnavailable());
        }
        finally
        {
            this.context.start();
        }
        this.openStream(UUID.randomUUID()
                            .toString());
    }

    /**
     * The two bounds are configurable (the durations are shown in effect by {@code ServerPushLifecycleTest}).
     */
    @Test
    public void testTheConfiguredBoundsReachTheRegistry()
    {
        assertEquals(50, this.registry.getSettings()
                                      .maxViews());
        assertEquals(64, this.registry.getSettings()
                                      .maxQueuedFrames());
    }

    private MvcResult openStream(String viewId) throws Exception
    {
        return this.mockMvc.perform(get("/ui/push").param("view", viewId))
                           .andExpect(request().asyncStarted())
                           .andReturn();
    }
}
