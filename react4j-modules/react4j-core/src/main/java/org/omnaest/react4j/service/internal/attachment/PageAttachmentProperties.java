package org.omnaest.react4j.service.internal.attachment;

/**
 * The one property of the page attachment state: how many pages the registry of known pages and the store of volatile values each keep before
 * the least recently used one is forgotten. Same order of magnitude as {@code react4j.push.max-views}.
 */
final class PageAttachmentProperties
{
    static final String MAX_PAGES = "${react4j.attachment.max-pages:1000}";

    private PageAttachmentProperties()
    {
    }
}
