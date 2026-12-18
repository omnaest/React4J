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

public class StackNode extends AbstractNode implements Node
{
    @JsonProperty
    private String  type = "STACK";

    @JsonProperty
    private Node    content;

    @JsonProperty
    private String  direction;

    @JsonProperty
    private int     gap;

    /**
     * {@code true} when the children may wrap onto further lines (plan-410 L1); ABSENT otherwise, so the node of a stack that never asked is unchanged.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean wrap;

    @Override
    public String getType()
    {
        return this.type;
    }

    public Node getContent()
    {
        return this.content;
    }

    public StackNode setContent(Node content)
    {
        this.content = content;
        return this;
    }

    public String getDirection()
    {
        return this.direction;
    }

    public StackNode setDirection(String direction)
    {
        this.direction = direction;
        return this;
    }

    public int getGap()
    {
        return this.gap;
    }

    public StackNode setGap(int gap)
    {
        this.gap = gap;
        return this;
    }

    /**
     * @return {@code true} when the stack wraps, otherwise {@code null} (never {@code false}: the property is absent then)
     */
    public Boolean getWrap()
    {
        return this.wrap;
    }

    /**
     * @param wrap
     *            {@code true} to wrap; {@code false} stores nothing, so the property stays absent
     */
    public StackNode setWrap(boolean wrap)
    {
        this.wrap = wrap ? Boolean.TRUE : null;
        return this;
    }

}
