package org.omnaest.react4j.service.internal.attachment;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A map that holds at most {@code maxEntries} entries and drops the least recently used one (read or written) when another is added. Not thread
 * safe: the owner synchronizes, because a read of an access-ordered map reorders it.
 */
final class BoundedLruMap<K, V> extends LinkedHashMap<K, V>
{
    private static final long serialVersionUID = 1L;

    private final int         maxEntries;

    BoundedLruMap(int maxEntries)
    {
        super(16, 0.75f, true);
        if (maxEntries < 1)
        {
            throw new IllegalArgumentException("The bound of the page attachment state must be at least 1: " + maxEntries);
        }
        this.maxEntries = maxEntries;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<K, V> eldest)
    {
        return this.size() > this.maxEntries;
    }
}
