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

import org.omnaest.react4j.component.value.node.ValueNode;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

public class CardNode extends AbstractNode implements Node
{
    @JsonProperty
    private String        type = "CARD";

    @JsonProperty
    private ValueNode     featuredTitle;

    @JsonProperty
    private ValueNode     title;

    @JsonProperty
    private I18nTextValue subTitle;

    @JsonProperty
    private String        locator;

    @JsonProperty
    private Node          header;

    @JsonProperty
    private Node          content;

    @JsonProperty
    private Node          footer;

    @JsonProperty
    private ImageNode     image;

    @JsonProperty
    private boolean       adjust;

    @JsonProperty
    private boolean       fullHeight;

    @JsonProperty
    private String        ariaLabel;

    /**
     * {@code false} when the body of the card must not become a horizontal scroller (plan-410 L1); ABSENT otherwise, which means the default {@code true}, so
     * the node of a card that never asked is unchanged.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean       horizontalScroll;

    @Override
    public String getType()
    {
        return this.type;
    }

    public ValueNode getTitle()
    {
        return this.title;
    }

    public CardNode setTitle(ValueNode title)
    {
        this.title = title;
        return this;
    }

    public String getLocator()
    {
        return this.locator;
    }

    public CardNode setLocator(String locator)
    {
        this.locator = locator;
        return this;
    }

    public Node getContent()
    {
        return this.content;
    }

    public CardNode setContent(Node content)
    {
        this.content = content;
        return this;
    }

    public Node getHeader()
    {
        return this.header;
    }

    public CardNode setHeader(Node header)
    {
        this.header = header;
        return this;
    }

    public Node getFooter()
    {
        return this.footer;
    }

    public CardNode setFooter(Node footer)
    {
        this.footer = footer;
        return this;
    }

    public String getAriaLabel()
    {
        return this.ariaLabel;
    }

    public CardNode setAriaLabel(String ariaLabel)
    {
        this.ariaLabel = ariaLabel;
        return this;
    }

    /**
     * @return {@code false} when the card asked for no horizontal scrolling, otherwise {@code null} (never {@code true}: the property is absent then)
     */
    public Boolean getHorizontalScroll()
    {
        return this.horizontalScroll;
    }

    /**
     * @param horizontalScroll
     *            {@code false} to switch the scroller off; {@code true} (the default) stores nothing, so the property stays absent
     */
    public CardNode setHorizontalScroll(boolean horizontalScroll)
    {
        this.horizontalScroll = horizontalScroll ? null : Boolean.FALSE;
        return this;
    }

    public boolean isFullHeight()
    {
        return this.fullHeight;
    }

    public CardNode setFullHeight(boolean fullHeight)
    {
        this.fullHeight = fullHeight;
        return this;
    }

    public boolean isAdjust()
    {
        return this.adjust;
    }

    public CardNode setAdjust(boolean value)
    {
        this.adjust = value;
        return this;
    }

    public ValueNode getFeaturedTitle()
    {
        return this.featuredTitle;
    }

    public CardNode setFeaturedTitle(ValueNode featuredTitle)
    {
        this.featuredTitle = featuredTitle;
        return this;
    }

    public I18nTextValue getSubTitle()
    {
        return this.subTitle;
    }

    public CardNode setSubTitle(I18nTextValue subTitle)
    {
        this.subTitle = subTitle;
        return this;
    }

    public ImageNode getImage()
    {
        return this.image;
    }

    public CardNode setImage(ImageNode image)
    {
        this.image = image;
        return this;
    }

}
