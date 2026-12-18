package org.omnaest.react4j.service.internal.attachment;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The volatile values, per page and name. Only values that differ from their default are held, and a page with no such value holds nothing, so an
 * application that never leaves a default behind costs no memory. Bounded (least recently used page).
 */
@Component
public class VolatileValueStore
{
    /** Stands for a stored {@code null}, so that "not set" and "set to null" stay apart. */
    private static final Object                     NULL = new Object();

    private final Map<PageKey, Map<String, Object>> pages;

    @Autowired
    public VolatileValueStore(@Value(PageAttachmentProperties.MAX_PAGES) int maxPages)
    {
        this.pages = new BoundedLruMap<>(maxPages);
    }

    @SuppressWarnings("unchecked")
    public synchronized <T> T get(PageKey page, String name, T defaultValue)
    {
        Map<String, Object> values = this.pages.get(page);
        Object stored = values != null ? values.get(name) : null;
        if (stored == null)
        {
            return defaultValue;
        }
        return stored == NULL ? null : (T) stored;
    }

    /**
     * Stores the value for the page; a value equal to the default is the same as {@link #reset(PageKey, String)}.
     */
    public synchronized <T> void set(PageKey page, String name, T value, T defaultValue)
    {
        if (Objects.equals(value, defaultValue))
        {
            this.reset(page, name);
        }
        else
        {
            this.pages.computeIfAbsent(page, key -> new HashMap<>())
                      .put(name, value != null ? value : NULL);
        }
    }

    public synchronized void reset(PageKey page, String name)
    {
        Map<String, Object> values = this.pages.get(page);
        if (values != null)
        {
            values.remove(name);
            if (values.isEmpty())
            {
                this.pages.remove(page);
            }
        }
    }

    /**
     * Forgets every value of the page.
     */
    public synchronized void clearPage(PageKey page)
    {
        this.pages.remove(page);
    }

    public synchronized int pageCount()
    {
        return this.pages.size();
    }
}
