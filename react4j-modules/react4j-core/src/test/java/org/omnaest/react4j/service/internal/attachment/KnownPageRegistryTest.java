package org.omnaest.react4j.service.internal.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/**
 * plan-409 AC10 (registry half) and the first-sight rule of AC7: no mocks, the registry is a plain algorithmic node.
 */
public class KnownPageRegistryTest
{
    private static PageKey page(String principal, String id)
    {
        return new PageKey(principal, id);
    }

    @Test
    public void testTheFirstSightOfAPageIsFreshAndEveryLaterOneIsNot()
    {
        KnownPageRegistry registry = new KnownPageRegistry(10);

        assertTrue(registry.registerAndTellIfFirstSight(page("alice", "v1")));
        assertFalse(registry.registerAndTellIfFirstSight(page("alice", "v1")));
        assertFalse(registry.registerAndTellIfFirstSight(page("alice", "v1")));
    }

    @Test
    public void testThePrincipalAndTheIdEachMakeAnotherPage()
    {
        KnownPageRegistry registry = new KnownPageRegistry(10);
        assertTrue(registry.registerAndTellIfFirstSight(page("alice", "v1")));

        assertTrue(registry.registerAndTellIfFirstSight(page("alice", "v2")), "another id");
        assertTrue(registry.registerAndTellIfFirstSight(page("bob", "v1")), "another principal");
        assertTrue(registry.registerAndTellIfFirstSight(page(null, "v1")), "the anonymous principal is a principal of its own");
        assertFalse(registry.registerAndTellIfFirstSight(page(null, "v1")));
    }

    @Test
    public void testPastTheBoundTheLeastRecentlyUsedPageIsForgottenAndMeetsAsFreshAgain()
    {
        KnownPageRegistry registry = new KnownPageRegistry(3);
        registry.registerAndTellIfFirstSight(page("p", "A"));
        registry.registerAndTellIfFirstSight(page("p", "B"));
        registry.registerAndTellIfFirstSight(page("p", "C"));
        assertFalse(registry.registerAndTellIfFirstSight(page("p", "A")), "A is used again and becomes the most recent");

        assertTrue(registry.registerAndTellIfFirstSight(page("p", "D")), "a fourth page");
        assertEquals(3, registry.size(), "the registry never holds more than its bound");

        assertFalse(registry.registerAndTellIfFirstSight(page("p", "C")), "C survived");
        assertFalse(registry.registerAndTellIfFirstSight(page("p", "A")), "A survived because it was used after B");
        assertTrue(registry.registerAndTellIfFirstSight(page("p", "B")), "B was the least recently used one and was forgotten");
        assertEquals(3, registry.size());
    }

    @Test
    public void testManyPagesNeverGrowTheRegistryPastItsBound()
    {
        KnownPageRegistry registry = new KnownPageRegistry(50);
        for (int i = 0; i < 5000; i++)
        {
            registry.registerAndTellIfFirstSight(page("p" + i % 7, "id-" + i));
        }

        assertEquals(50, registry.size());
    }

    @Test
    public void testExactlyOneOfManyConcurrentFirstRequestsOfAPageIsFresh() throws Exception
    {
        KnownPageRegistry registry = new KnownPageRegistry(10);
        int threads = 16;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try
        {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++)
            {
                results.add(executor.submit(() ->
                {
                    start.await();
                    return registry.registerAndTellIfFirstSight(page("alice", "same-page"));
                }));
            }
            start.countDown();

            long fresh = 0;
            for (Future<Boolean> result : results)
            {
                if (result.get(10, TimeUnit.SECONDS))
                {
                    fresh++;
                }
            }
            assertEquals(1, fresh, "the page is met for the first time exactly once");
        }
        finally
        {
            executor.shutdownNow();
        }
    }

    @Test
    public void testABoundBelowOneIsRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new KnownPageRegistry(0));
        assertThrows(IllegalArgumentException.class, () -> new KnownPageRegistry(-5));
    }
}
