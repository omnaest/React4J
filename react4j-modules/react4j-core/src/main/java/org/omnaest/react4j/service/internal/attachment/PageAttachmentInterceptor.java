package org.omnaest.react4j.service.internal.attachment;

import java.util.List;

import org.omnaest.react4j.domain.provider.PageAttachment;
import org.omnaest.react4j.domain.provider.PageAttachmentListener;
import org.omnaest.react4j.service.internal.controller.DataController;
import org.omnaest.react4j.service.internal.controller.ReactUIController;
import org.omnaest.react4j.service.internal.controller.upload.FileUploadController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Marks a UI request, before its controller runs, as belonging to a page. A UI request is a request handled by the controllers of the UI
 * endpoints ({@code GET/POST ui}, {@code POST ui/event}, {@code POST ui/data/query}, the two uploads, each also with a language tag): deciding by
 * the handler instead of by a path keeps this in step with the controllers. The index page, the static resources and {@code GET ui/push} are not UI
 * requests and are not touched.
 * <p>
 * For an identified page the first request is fresh. For the unidentified page of a principal, every {@code GET ui} without a usable id is fresh and
 * forgets that page's volatile values, because a client without ids has no other way to say that it reloaded.
 */
public class PageAttachmentInterceptor implements HandlerInterceptor
{
    private static final Logger                          LOG            = LoggerFactory.getLogger(PageAttachmentInterceptor.class);

    private static final List<Class<?>>                  UI_CONTROLLERS = List.of(ReactUIController.class, DataController.class, FileUploadController.class);

    private final KnownPageRegistry                      registry;

    private final VolatileValueStore                     store;

    private final PageAttachment                         pageAttachment;

    private final ObjectProvider<PageAttachmentListener> listeners;

    public PageAttachmentInterceptor(KnownPageRegistry registry, VolatileValueStore store, PageAttachment pageAttachment, ObjectProvider<PageAttachmentListener> listeners)
    {
        this.registry = registry;
        this.store = store;
        this.pageAttachment = pageAttachment;
        this.listeners = listeners;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
    {
        if (handler instanceof HandlerMethod handlerMethod && isUiRequest(request, handlerMethod))
        {
            PageKey page = PageIdResolver.pageKeyOf(request);
            boolean fresh;
            if (page.isIdentified())
            {
                fresh = this.registry.registerAndTellIfFirstSight(page);
            }
            else
            {
                fresh = isGetOfTheUi(request, handlerMethod);
                if (fresh)
                {
                    this.store.clearPage(page);
                }
            }
            new PageAttachmentRequestState(page, fresh).bindTo(request);
            if (fresh)
            {
                this.notifyListeners();
            }
        }
        return true;
    }

    private void notifyListeners()
    {
        this.listeners.orderedStream()
                      .forEach(listener ->
                      {
                          try
                          {
                              listener.onFreshAttach(this.pageAttachment);
                          }
                          catch (RuntimeException e)
                          {
                              LOG.warn("A PageAttachmentListener failed on a fresh page attach and was skipped: " + listener.getClass()
                                                                                                                            .getName(),
                                       e);
                          }
                      });
    }

    private static boolean isUiRequest(HttpServletRequest request, HandlerMethod handlerMethod)
    {
        return request.getDispatcherType() == DispatcherType.REQUEST && ("GET".equalsIgnoreCase(request.getMethod()) || "POST".equalsIgnoreCase(request.getMethod()))
               && UI_CONTROLLERS.stream()
                                .anyMatch(controller -> controller.isAssignableFrom(handlerMethod.getBeanType()));
    }

    private static boolean isGetOfTheUi(HttpServletRequest request, HandlerMethod handlerMethod)
    {
        return "GET".equalsIgnoreCase(request.getMethod()) && ReactUIController.class.isAssignableFrom(handlerMethod.getBeanType());
    }
}
