package org.omnaest.react4j.service.internal.attachment;

import java.util.Optional;
import java.util.regex.Pattern;

import org.omnaest.react4j.domain.provider.PageAttachment;
import org.omnaest.react4j.service.internal.push.ServerPushImpl;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Reads the page identity of a request. The page id is client input and is accepted only in the shape of a push view id
 * ({@code [A-Za-z0-9_-]{1,128}}); a blank, absent or malformed one is no id, never an error. The principal is the one the push registry uses.
 */
public final class PageIdResolver
{
    private static final Pattern PAGE_ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,128}");

    private PageIdResolver()
    {
    }

    public static Optional<String> pageIdOf(HttpServletRequest request)
    {
        String header = request.getHeader(PageAttachment.HEADER_NAME);
        return header != null && PAGE_ID_PATTERN.matcher(header)
                                                .matches() ? Optional.of(header) : Optional.empty();
    }

    public static PageKey pageKeyOf(HttpServletRequest request)
    {
        return new PageKey(ServerPushImpl.principalNameOf(request), pageIdOf(request).orElse(null));
    }
}
