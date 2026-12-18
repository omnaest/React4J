package org.omnaest.react4j.service.internal.attachment;

import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.omnaest.react4j.domain.provider.VolatileUIState;
import org.omnaest.react4j.domain.provider.VolatileValue;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Hands out handles onto the {@link VolatileValueStore}. A handle resolves the page of the request bound to the calling thread on every call and
 * keeps nothing of it, so it is safe to hold in a field and to use from a handler registered at an earlier render.
 */
@Component
public class VolatileUIStateImpl implements VolatileUIState
{
    private final VolatileValueStore store;

    @Autowired
    public VolatileUIStateImpl(VolatileValueStore store)
    {
        this.store = store;
    }

    @Override
    public <T> VolatileValue<T> value(String name, T defaultValue)
    {
        if (StringUtils.isBlank(name))
        {
            throw new IllegalArgumentException("The name of a volatile value must not be blank");
        }
        return new StoreBackedValue<>(this.store, name, defaultValue);
    }

    private static final class StoreBackedValue<T> implements VolatileValue<T>
    {
        private final VolatileValueStore store;

        private final String             name;

        private final T                  defaultValue;

        private StoreBackedValue(VolatileValueStore store, String name, T defaultValue)
        {
            this.store = store;
            this.name = name;
            this.defaultValue = defaultValue;
        }

        @Override
        public T get()
        {
            Optional<PageAttachmentRequestState> state = PageAttachmentRequestState.current();
            return state.isPresent() ? this.store.get(state.get()
                                                           .getPage(),
                                                      this.name, this.defaultValue)
                    : this.defaultValue;
        }

        @Override
        public void set(T value)
        {
            this.store.set(this.attachedPage(), this.name, value, this.defaultValue);
        }

        @Override
        public void reset()
        {
            this.store.reset(this.attachedPage(), this.name);
        }

        private PageKey attachedPage()
        {
            return PageAttachmentRequestState.current()
                                             .map(PageAttachmentRequestState::getPage)
                                             .orElseThrow(() -> new IllegalStateException("The volatile value '" + this.name
                                                                                          + "' can only be changed while a UI request (GET or POST ui, ui/event, ui/data/query, an upload) is handled: no UI request is bound to this thread, as in the static index page, the root consumer at startup or a background thread"));
        }
    }
}
