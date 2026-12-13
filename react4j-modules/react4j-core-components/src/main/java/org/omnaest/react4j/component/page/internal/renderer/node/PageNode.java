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
package org.omnaest.react4j.component.page.internal.renderer.node;

import java.util.List;

import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.service.internal.nodes.AbstractNode;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Serialized as
 * {@code {"type":"PAGE","title":<text or null>,"subtitle":<text or null>,"width":"NARROW|DEFAULT|WIDE|FULL","actions":[...] or null,"content":[...]}}.
 * The client reads exactly this (plan-372 section 8). Has the implicit no-arg constructor the static renderer registry needs to read the
 * {@link #getType() type} it registers under.
 */
public class PageNode extends AbstractNode implements Node
{
    @JsonProperty
    private String        type  = "PAGE";

    @JsonProperty
    private I18nTextValue title;

    @JsonProperty
    private I18nTextValue subtitle;

    @JsonProperty
    private Page.Width    width = Page.Width.DEFAULT;

    /**
     * Null when no action was added.
     */
    @JsonProperty
    private List<Node>    actions;

    /**
     * Empty, not null, when no content was added.
     */
    @JsonProperty
    private List<Node>    content;

    @Override
    public String getType()
    {
        return this.type;
    }

    public I18nTextValue getTitle()
    {
        return this.title;
    }

    public PageNode setTitle(I18nTextValue title)
    {
        this.title = title;
        return this;
    }

    public I18nTextValue getSubtitle()
    {
        return this.subtitle;
    }

    public PageNode setSubtitle(I18nTextValue subtitle)
    {
        this.subtitle = subtitle;
        return this;
    }

    public Page.Width getWidth()
    {
        return this.width;
    }

    public PageNode setWidth(Page.Width width)
    {
        this.width = width;
        return this;
    }

    public List<Node> getActions()
    {
        return this.actions;
    }

    public PageNode setActions(List<Node> actions)
    {
        this.actions = actions;
        return this;
    }

    public List<Node> getContent()
    {
        return this.content;
    }

    public PageNode setContent(List<Node> content)
    {
        this.content = content;
        return this;
    }
}
