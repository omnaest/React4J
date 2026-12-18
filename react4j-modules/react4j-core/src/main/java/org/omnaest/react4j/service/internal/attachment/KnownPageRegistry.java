package org.omnaest.react4j.service.internal.attachment;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The pages the server has met: the first UI request of an identified page is fresh, every later one is not. Bounded (least recently used): a
 * page that was forgotten is met as fresh again, which is harmless because its volatile values are subject to the same bound.
 */
@Component
public class KnownPageRegistry
{
    private final Map<PageKey, Boolean> known;

    @Autowired
    public KnownPageRegistry(@Value(PageAttachmentProperties.MAX_PAGES) int maxPages)
    {
        this.known = new BoundedLruMap<>(maxPages);
    }

    /**
     * @return true if this is the first time the page is seen (or the first time since it was forgotten); the page is known afterwards
     */
    public synchronized boolean registerAndTellIfFirstSight(PageKey page)
    {
        return this.known.put(page, Boolean.TRUE) == null;
    }

    public synchronized int size()
    {
        return this.known.size();
    }
}
