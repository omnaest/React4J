package org.omnaest.react4j.service.internal.attachment;

import org.omnaest.react4j.domain.provider.PageAttachment;
import org.omnaest.react4j.domain.provider.PageAttachmentListener;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers the {@link PageAttachmentInterceptor} on the application's Spring MVC. It is a plain {@link WebMvcConfigurer}, so it applies to an
 * application that configures MVC through Spring Boot and to one that uses {@code @EnableWebMvc}.
 */
@Configuration
public class PageAttachmentWebConfiguration implements WebMvcConfigurer
{
    private final KnownPageRegistry                      registry;

    private final VolatileValueStore                     store;

    private final PageAttachment                         pageAttachment;

    private final ObjectProvider<PageAttachmentListener> listeners;

    public PageAttachmentWebConfiguration(KnownPageRegistry registry, VolatileValueStore store, PageAttachment pageAttachment, ObjectProvider<PageAttachmentListener> listeners)
    {
        this.registry = registry;
        this.store = store;
        this.pageAttachment = pageAttachment;
        this.listeners = listeners;
    }

    @Override
    public void addInterceptors(InterceptorRegistry interceptors)
    {
        interceptors.addInterceptor(new PageAttachmentInterceptor(this.registry, this.store, this.pageAttachment, this.listeners));
    }
}
