package org.omnaest.react4j.service.internal.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * plan-409 AC10 (store half) and the value rules behind AC1, AC3, AC4 and AC5: no mocks, the store is a plain algorithmic node. The fixtures use
 * values that differ from each other and from their defaults, so that a value landing on the wrong page, name or principal shows.
 */
public class VolatileValueStoreTest
{
    private static final PageKey ALICE_V1     = new PageKey("alice", "v1");

    private static final PageKey ALICE_V2     = new PageKey("alice", "v2");

    private static final PageKey BOB_V1       = new PageKey("bob", "v1");

    private static final PageKey ANONYMOUS_V1 = new PageKey(null, "v1");

    private static final PageKey ALICE_NO_ID  = new PageKey("alice", null);

    @Test
    public void testAPageThatSetNothingSeesTheDefault()
    {
        VolatileValueStore store = new VolatileValueStore(10);

        assertEquals(Boolean.FALSE, store.get(ALICE_V1, "dialogOpen", false));
        assertEquals("none", store.get(ALICE_V1, "mode", "none"));
        assertEquals(0, store.pageCount(), "reading creates nothing");
    }

    @Test
    public void testAValueIsKeptPerPageNameAndPrincipal()
    {
        VolatileValueStore store = new VolatileValueStore(10);
        store.set(ALICE_V1, "count", 7, 0);
        store.set(ALICE_V1, "mode", "edit", "none");

        assertEquals(7, store.get(ALICE_V1, "count", 0));
        assertEquals("edit", store.get(ALICE_V1, "mode", "none"));
        assertEquals(0, store.get(ALICE_V2, "count", 0), "another page of the same principal");
        assertEquals(0, store.get(BOB_V1, "count", 0), "the same id of another principal");
        assertEquals(0, store.get(ANONYMOUS_V1, "count", 0), "the same id without a principal");
        assertEquals(0, store.get(ALICE_NO_ID, "count", 0), "the unidentified page of the same principal");
    }

    @Test
    public void testTheUnidentifiedPageIsOnePagePerPrincipal()
    {
        VolatileValueStore store = new VolatileValueStore(10);
        store.set(ALICE_NO_ID, "count", 3, 0);

        assertEquals(3, store.get(new PageKey("alice", null), "count", 0));
        assertEquals(0, store.get(new PageKey("bob", null), "count", 0));
        assertEquals(0, store.get(ALICE_V1, "count", 0), "an identified page never reads the unidentified one");
    }

    @Test
    public void testSettingTheDefaultBackFreesTheValueAndTheLastValueFreesThePage()
    {
        VolatileValueStore store = new VolatileValueStore(10);
        store.set(ALICE_V1, "count", 7, 0);
        store.set(ALICE_V1, "mode", "edit", "none");
        assertEquals(1, store.pageCount());

        store.set(ALICE_V1, "count", 0, 0);
        assertEquals(1, store.pageCount(), "mode is still held");
        assertEquals("edit", store.get(ALICE_V1, "mode", "none"));

        store.reset(ALICE_V1, "mode");
        assertEquals(0, store.pageCount(), "the last value of the page returned to its default");
    }

    @Test
    public void testResetOfAValueThatWasNeverSetChangesNothing()
    {
        VolatileValueStore store = new VolatileValueStore(10);
        store.set(ALICE_V1, "count", 7, 0);

        store.reset(ALICE_V1, "other");
        store.reset(BOB_V1, "count");

        assertEquals(7, store.get(ALICE_V1, "count", 0));
        assertEquals(1, store.pageCount());
    }

    @Test
    public void testANullValueIsSomethingSetAndNotTheDefault()
    {
        VolatileValueStore store = new VolatileValueStore(10);

        store.set(ALICE_V1, "choice", null, "preset");
        assertNull(store.get(ALICE_V1, "choice", "preset"), "set to null is not the same as not set");
        assertEquals(1, store.pageCount());

        store.set(ALICE_V1, "choice", "preset", "preset");
        assertEquals("preset", store.get(ALICE_V1, "choice", "preset"));
        assertEquals(0, store.pageCount());

        store.set(ALICE_V1, "other", "x", null);
        store.set(ALICE_V1, "other", null, null);
        assertEquals(0, store.pageCount(), "null is the default here, so setting it frees the value");
    }

    @Test
    public void testClearPageForgetsEveryValueOfThatPageOnly()
    {
        VolatileValueStore store = new VolatileValueStore(10);
        store.set(ALICE_NO_ID, "count", 3, 0);
        store.set(ALICE_NO_ID, "mode", "edit", "none");
        store.set(ALICE_V1, "count", 9, 0);

        store.clearPage(ALICE_NO_ID);

        assertEquals(0, store.get(ALICE_NO_ID, "count", 0));
        assertEquals("none", store.get(ALICE_NO_ID, "mode", "none"));
        assertEquals(9, store.get(ALICE_V1, "count", 0), "an identified page of the same principal is not touched");
        assertEquals(1, store.pageCount());
    }

    @Test
    public void testPastTheBoundTheLeastRecentlyUsedPageLosesItsValues()
    {
        VolatileValueStore store = new VolatileValueStore(2);
        store.set(ALICE_V1, "count", 11, 0);
        store.set(ALICE_V2, "count", 22, 0);
        assertEquals(11, store.get(ALICE_V1, "count", 0), "reading V1 makes V2 the least recently used page");

        store.set(BOB_V1, "count", 33, 0);

        assertEquals(2, store.pageCount(), "the store never holds more pages than its bound");
        assertEquals(0, store.get(ALICE_V2, "count", 0), "the least recently used page was forgotten");
        assertEquals(11, store.get(ALICE_V1, "count", 0));
        assertEquals(33, store.get(BOB_V1, "count", 0));
    }

    @Test
    public void testManyPagesNeverGrowTheStorePastItsBound()
    {
        VolatileValueStore store = new VolatileValueStore(40);
        for (int i = 0; i < 4000; i++)
        {
            store.set(new PageKey("p" + i % 5, "id-" + i), "count", i + 1, 0);
        }

        assertEquals(40, store.pageCount());
    }

    @Test
    public void testABoundBelowOneIsRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new VolatileValueStore(0));
    }
}
