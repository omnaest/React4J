package org.omnaest.react4j.service.internal.attachment;

import java.util.Optional;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * What the interceptor found out about a UI request, kept as a request attribute so that it dies with the request. Its presence on the request
 * bound to the calling thread is what makes a call "attached"; without it (the static index page pre-render, the root consumer at startup, any
 * background thread) a call is detached.
 */
public final class PageAttachmentRequestState
{
    private static final String ATTRIBUTE = PageAttachmentRequestState.class.getName();

    private final PageKey       page;

    private final boolean       fresh;

    PageAttachmentRequestState(PageKey page, boolean fresh)
    {
        this.page = page;
        this.fresh = fresh;
    }

    public PageKey getPage()
    {
        return this.page;
    }

    public boolean isFresh()
    {
        return this.fresh;
    }

    void bindTo(HttpServletRequest request)
    {
        request.setAttribute(ATTRIBUTE, this);
    }

    /**
     * @return the state of the UI request bound to the calling thread at this moment; empty if no UI request is bound
     */
    public static Optional<PageAttachmentRequestState> current()
    {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes)
        {
            return Optional.ofNullable((PageAttachmentRequestState) attributes.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST));
        }
        return Optional.empty();
    }
}
