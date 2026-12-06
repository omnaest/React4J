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

import java.util.Objects;

import org.omnaest.react4j.push.PushView;

/**
 * A view address (view id and the principal that resolved it), resolved against the registry on every call: a push made while the page holds
 * no open stream is dropped, and a page that reconnected with the same view is reached again.
 */
public class PushViewImpl implements PushView
{
    private final ViewStreamRegistry registry;
    private final String             viewId;
    private final String             principal;

    public PushViewImpl(ViewStreamRegistry registry, String viewId, String principal)
    {
        this.registry = registry;
        this.viewId = viewId;
        this.principal = principal;
    }

    @Override
    public boolean isOpen()
    {
        return this.registry.isOpen(this.viewId, this.principal);
    }

    @Override
    public PushView appendText(String name, String text)
    {
        return this.push(PushKind.APPEND_TEXT, name, text);
    }

    @Override
    public PushView setText(String name, String text)
    {
        return this.push(PushKind.SET_TEXT, name, text);
    }

    @Override
    public PushView rerender(String name)
    {
        return this.push(PushKind.RERENDER, name, null);
    }

    private PushView push(PushKind kind, String name, String text)
    {
        Objects.requireNonNull(name, "the name of the push component is required");
        this.registry.push(this.viewId, this.principal, kind, name, text);
        return this;
    }

    @Override
    public String toString()
    {
        return "PushView [viewId=" + this.viewId + "]";
    }
}
