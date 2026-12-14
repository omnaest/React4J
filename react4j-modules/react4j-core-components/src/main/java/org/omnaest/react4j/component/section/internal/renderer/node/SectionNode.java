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
package org.omnaest.react4j.component.section.internal.renderer.node;

import java.util.List;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.service.internal.nodes.AbstractNode;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Serialized as
 * {@code {"type":"SECTION","level":<1 or more>,"headingId":<id or null>,"role":<name of the Section.Role>,"title":<text or null>,"subtitle":<text or null>,"actions":[...] or null,"content":[...]}}.
 * The {@code role} key is present only for a role other than the default GROUP (it is absent, not null, for a section that never asked for one).
 * The client component {@code Section.tsx} reads exactly this. {@code level} is computed on the server from the location of the section (1 plus the number
 * of enclosing sections, however deep; each renderer maps it to a look, three looks exist and every level above 3 uses the third), and {@code headingId} is derived from the same location and is {@code null} without a title, so both renderers read the two
 * values and neither derives them. Has the implicit no-arg constructor the static renderer registry needs to read the {@link #getType() type} it
 * registers under.
 */
public class SectionNode extends AbstractNode implements Node
{
    @JsonProperty
    private String        type  = "SECTION";

    /**
     * 1 plus the number of enclosing sections.
     */
    @JsonProperty
    private int           level = 1;

    /**
     * The id of the heading element, unique per section; {@code null} when there is no title.
     */
    @JsonProperty
    private String        headingId;

    /**
     * The name of the {@code Section.Role}; absent (not serialized) for the default role GROUP, so the node of a section that never asked for a role is
     * unchanged.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String        role;

    @JsonProperty
    private I18nTextValue title;

    @JsonProperty
    private I18nTextValue subtitle;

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

    public int getLevel()
    {
        return this.level;
    }

    public SectionNode setLevel(int level)
    {
        this.level = level;
        return this;
    }

    public String getHeadingId()
    {
        return this.headingId;
    }

    public SectionNode setHeadingId(String headingId)
    {
        this.headingId = headingId;
        return this;
    }

    public String getRole()
    {
        return this.role;
    }

    public SectionNode setRole(String role)
    {
        this.role = role;
        return this;
    }

    public I18nTextValue getTitle()
    {
        return this.title;
    }

    public SectionNode setTitle(I18nTextValue title)
    {
        this.title = title;
        return this;
    }

    public I18nTextValue getSubtitle()
    {
        return this.subtitle;
    }

    public SectionNode setSubtitle(I18nTextValue subtitle)
    {
        this.subtitle = subtitle;
        return this;
    }

    public List<Node> getActions()
    {
        return this.actions;
    }

    public SectionNode setActions(List<Node> actions)
    {
        this.actions = actions;
        return this;
    }

    public List<Node> getContent()
    {
        return this.content;
    }

    public SectionNode setContent(List<Node> content)
    {
        this.content = content;
        return this;
    }
}
