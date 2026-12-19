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
package org.omnaest.react4j.service.internal.nodes;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Handler;
import org.omnaest.react4j.domain.raw.Node;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * @see PaginationItemNode
 */
public class BreadcrumbEntryNode extends AbstractNode implements Node
{
    @JsonProperty
    private String        type = "BREADCRUMB_ENTRY";

    @JsonProperty
    private I18nTextValue text;

    @JsonProperty
    private String        link;

    @JsonProperty
    private String        linkedId;

    @JsonProperty
    private boolean       active;

    @JsonProperty
    private Handler       onClick;

    /**
     * The accessible name of the entry's anchor (plan-422 S3); ABSENT when the entry has none. Written on the anchor only: an active entry renders no anchor.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private I18nTextValue ariaLabel;

    /**
     * The tooltip of the entry's anchor, rendered as its {@code title} attribute (plan-422 S3); ABSENT when the entry has none. Written on the anchor only.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private I18nTextValue tooltip;

    public I18nTextValue getAriaLabel()
    {
        return this.ariaLabel;
    }

    public BreadcrumbEntryNode setAriaLabel(I18nTextValue ariaLabel)
    {
        this.ariaLabel = ariaLabel;
        return this;
    }

    public I18nTextValue getTooltip()
    {
        return this.tooltip;
    }

    public BreadcrumbEntryNode setTooltip(I18nTextValue tooltip)
    {
        this.tooltip = tooltip;
        return this;
    }

    @Override
    public String getType()
    {
        return this.type;
    }

    public I18nTextValue getText()
    {
        return this.text;
    }

    public BreadcrumbEntryNode setText(I18nTextValue text)
    {
        this.text = text;
        return this;
    }

    public String getLink()
    {
        return this.link;
    }

    public BreadcrumbEntryNode setLink(String link)
    {
        this.link = link;
        return this;
    }

    public String getLinkedId()
    {
        return this.linkedId;
    }

    public BreadcrumbEntryNode setLinkedId(String linkedId)
    {
        this.linkedId = linkedId;
        return this;
    }

    public boolean isActive()
    {
        return this.active;
    }

    public BreadcrumbEntryNode setActive(boolean active)
    {
        this.active = active;
        return this;
    }

    public Handler getOnClick()
    {
        return this.onClick;
    }

    public BreadcrumbEntryNode setOnClick(Handler onClick)
    {
        this.onClick = onClick;
        return this;
    }

}
