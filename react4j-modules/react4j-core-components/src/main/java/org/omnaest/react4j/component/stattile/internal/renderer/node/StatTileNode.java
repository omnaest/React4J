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
package org.omnaest.react4j.component.stattile.internal.renderer.node;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.service.internal.nodes.AbstractNode;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Serialized as {@code {"type":"STATTILE","label":...,"value":...,"caption":...,"icon":<Font Awesome key>,"tone":<name of the StatTile.Tone>}}. Every field
 * but {@code type} is ABSENT (not null) when unset, and the {@code tone} is absent for NEUTRAL. The client component {@code StatTile.tsx} reads exactly this.
 * Has the implicit no-arg constructor the static renderer registry needs to read the {@link #getType() type} it registers under.
 */
public class StatTileNode extends AbstractNode implements Node
{
    @JsonProperty
    private String        type = "STATTILE";

    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private I18nTextValue label;

    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private I18nTextValue value;

    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private I18nTextValue caption;

    /**
     * The Font Awesome key of the icon (the mapping lives only in {@code StandardIcon}).
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String        icon;

    /**
     * The name of the {@code StatTile.Tone}; absent for NEUTRAL.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String        tone;

    @Override
    public String getType()
    {
        return this.type;
    }

    public I18nTextValue getLabel()
    {
        return this.label;
    }

    public StatTileNode setLabel(I18nTextValue label)
    {
        this.label = label;
        return this;
    }

    public I18nTextValue getValue()
    {
        return this.value;
    }

    public StatTileNode setValue(I18nTextValue value)
    {
        this.value = value;
        return this;
    }

    public I18nTextValue getCaption()
    {
        return this.caption;
    }

    public StatTileNode setCaption(I18nTextValue caption)
    {
        this.caption = caption;
        return this;
    }

    public String getIcon()
    {
        return this.icon;
    }

    public StatTileNode setIcon(String icon)
    {
        this.icon = icon;
        return this;
    }

    public String getTone()
    {
        return this.tone;
    }

    public StatTileNode setTone(String tone)
    {
        this.tone = tone;
        return this;
    }
}
