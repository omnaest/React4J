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
import org.omnaest.react4j.domain.raw.Node;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

public class HeadingNode extends AbstractNode implements Node
{
    @JsonProperty
    private String        type = "HEADING";

    @JsonProperty
    private I18nTextValue text;

    @JsonProperty
    private int           level;

    /**
     * The level (1 to 6) whose look the heading takes (plan-410 L2); ABSENT unless asked, so the node of a heading that never asked is unchanged.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer       visualLevel;

    @Override
    public String getType()
    {
        return this.type;
    }

    public HeadingNode setText(I18nTextValue text)
    {
        this.text = text;
        return this;
    }

    public I18nTextValue getText()
    {
        return this.text;
    }

    public int getLevel()
    {
        return this.level;
    }

    public HeadingNode setLevel(int level)
    {
        this.level = level;
        return this;
    }

    /**
     * @return the level (1 to 6) whose look the heading takes, or {@code null} for the look of its own level
     */
    public Integer getVisualLevel()
    {
        return this.visualLevel;
    }

    public HeadingNode setVisualLevel(Integer visualLevel)
    {
        this.visualLevel = visualLevel;
        return this;
    }

}
