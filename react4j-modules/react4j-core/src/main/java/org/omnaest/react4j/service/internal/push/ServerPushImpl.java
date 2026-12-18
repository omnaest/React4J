/*******************************************************************************
 * Copyright 2021 Danny Kunz
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You may obtain a copy
 * of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 ******************************************************************************/
package org.omnaest.react4j.service.internal.push;

import java.security.Principal;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.omnaest.react4j.domain.provider.PageAttachment;
import org.omnaest.react4j.push.PushView;
import org.omnaest.react4j.push.ServerPush;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Resolves the view per call (plan-363 C2) from the request bound to the current thread: the UI event request ({@code POST ui/event} or
 * {@code POST {languageTag}/ui/event}) names its page's view in the {@value #VIEW_HEADER} header, and the view resolves only if its stream is
 * open and was opened by the same principal ({@link HttpServletRequest#getUserPrincipal()} name, null equals null). The returned handle keeps
 * nothing of the request, so it is usable from any thread.
 */
public class ServerPushImpl implements ServerPush
{
    public static final String       VIEW_HEADER          = PageAttachment.HEADER_NAME;

    private static final String      UI_EVENT_PATH_SUFFIX = "/ui/event";

    private final ViewStreamRegistry registry;

    public ServerPushImpl(ViewStreamRegistry registry)
    {
        this.registry = registry;
    }

    @Override
    public Optional<PushView> currentView()
    {
        return this.currentUIEventRequest()
                   .flatMap(request -> Optional.ofNullable(StringUtils.trimToNull(request.getHeader(VIEW_HEADER)))
                                               .map(viewId -> new PushViewImpl(this.registry, viewId, principalNameOf(request))))
                   .filter(PushViewImpl::isOpen)
                   .map(PushView.class::cast);
    }

    public static String principalNameOf(HttpServletRequest request)
    {
        return Optional.ofNullable(request.getUserPrincipal())
                       .map(Principal::getName)
                       .orElse(null);
    }

    private Optional<HttpServletRequest> currentUIEventRequest()
    {
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (requestAttributes instanceof ServletRequestAttributes servletRequestAttributes)
        {
            HttpServletRequest request = servletRequestAttributes.getRequest();
            if ("POST".equalsIgnoreCase(request.getMethod()) && StringUtils.endsWith(request.getRequestURI(), UI_EVENT_PATH_SUFFIX))
            {
                return Optional.of(request);
            }
        }
        return Optional.empty();
    }

}
