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

import org.omnaest.react4j.domain.raw.Node;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

public class IconNode extends AbstractNode implements Node
{
    @JsonProperty
    private String type = "ICON";

    @JsonProperty
    private String icon;

    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String ariaLabel;

    @Override
    public String getType()
    {
        return this.type;
    }

    public String getIcon()
    {
        return this.icon;
    }

    public IconNode setIcon(String icon)
    {
        this.icon = icon;
        return this;
    }

    public String getAriaLabel()
    {
        return this.ariaLabel;
    }

    public IconNode setAriaLabel(String ariaLabel)
    {
        this.ariaLabel = ariaLabel;
        return this;
    }

}
