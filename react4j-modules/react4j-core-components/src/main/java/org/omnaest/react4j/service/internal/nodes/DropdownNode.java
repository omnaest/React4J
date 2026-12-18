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

import java.util.List;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

public class DropdownNode extends AbstractNode implements Node
{
    @JsonProperty
    private String                 type = "DROPDOWN";

    @JsonProperty
    private String                 presentation;

    @JsonProperty
    private I18nTextValue          title;

    @JsonProperty
    private String                 style;

    @JsonProperty
    private String                 drop;

    @JsonProperty
    private List<DropdownItemNode> items;

    /** The Font Awesome key of the toggle's icon; absent from the JSON when no icon was set. */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String                 icon;

    /** The accessible name of the toggle; absent from the JSON when none was set. */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String                 ariaLabel;

    /** Internal: true for the action menu of a table row, absent otherwise (see DropdownImpl#asRowActionsToggle). */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean                rowActions;

    /**
     * {@code true} when the opened menu scrolls inside a maximum height (plan-410 L2); ABSENT otherwise, so the node of a dropdown that never asked is unchanged.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean                scrollableMenu;

    /**
     * @return {@code true} when the menu scrolls, otherwise {@code null} (never {@code false}: the property is absent then)
     */
    public Boolean getScrollableMenu()
    {
        return this.scrollableMenu;
    }

    /**
     * @param scrollableMenu
     *            {@code true} for a scrolling menu; {@code false} stores nothing, so the property stays absent
     */
    public DropdownNode setScrollableMenu(boolean scrollableMenu)
    {
        this.scrollableMenu = scrollableMenu ? Boolean.TRUE : null;
        return this;
    }

    public Boolean getRowActions()
    {
        return this.rowActions;
    }

    public DropdownNode setRowActions(Boolean rowActions)
    {
        this.rowActions = rowActions;
        return this;
    }

    public String getIcon()
    {
        return this.icon;
    }

    public DropdownNode setIcon(String icon)
    {
        this.icon = icon;
        return this;
    }

    public String getAriaLabel()
    {
        return this.ariaLabel;
    }

    public DropdownNode setAriaLabel(String ariaLabel)
    {
        this.ariaLabel = ariaLabel;
        return this;
    }

    @Override
    public String getType()
    {
        return this.type;
    }

    public String getPresentation()
    {
        return this.presentation;
    }

    public DropdownNode setPresentation(String presentation)
    {
        this.presentation = presentation;
        return this;
    }

    public I18nTextValue getTitle()
    {
        return this.title;
    }

    public DropdownNode setTitle(I18nTextValue title)
    {
        this.title = title;
        return this;
    }

    public String getStyle()
    {
        return this.style;
    }

    public DropdownNode setStyle(String style)
    {
        this.style = style;
        return this;
    }

    public String getDrop()
    {
        return this.drop;
    }

    public DropdownNode setDrop(String drop)
    {
        this.drop = drop;
        return this;
    }

    public List<DropdownItemNode> getItems()
    {
        return this.items;
    }

    public DropdownNode setItems(List<DropdownItemNode> items)
    {
        this.items = items;
        return this;
    }

}
