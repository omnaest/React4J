package org.omnaest.react4j.service.internal.attachment;

import java.util.Optional;

import org.omnaest.react4j.domain.provider.PageAttachment;
import org.springframework.stereotype.Component;

/**
 * Answers for the UI request bound to the calling thread at the moment of each call, and holds no request itself.
 */
@Component
public class PageAttachmentImpl implements PageAttachment
{
    @Override
    public Optional<String> getId()
    {
        return PageAttachmentRequestState.current()
                                         .map(PageAttachmentRequestState::getPage)
                                         .map(PageKey::pageId);
    }

    @Override
    public boolean isIdentified()
    {
        return this.getId()
                   .isPresent();
    }

    @Override
    public boolean isFresh()
    {
        return PageAttachmentRequestState.current()
                                         .map(PageAttachmentRequestState::isFresh)
                                         .orElse(false);
    }
}
