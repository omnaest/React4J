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
import org.omnaest.react4j.domain.raw.Target;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Node of {@link org.omnaest.react4j.domain.PushRerenderingContainer}: {@code {"type":"PUSHRERENDERINGCONTAINER","name":"...","content":{...},
 * "target":{...}}}. The client re-fetches {@code content} through {@code POST ui} with this node's {@code target}, as for an
 * {@link IntervalRerenderingContainerNode}.
 */
public class PushRerenderingContainerNode extends AbstractNode implements Node
{
    @JsonProperty
    private String type = "PUSHRERENDERINGCONTAINER";

    @JsonProperty
    private String name;

    @JsonProperty
    private Node   content;

    @Override
    public String getType()
    {
        return this.type;
    }

    public String getName()
    {
        return this.name;
    }

    public PushRerenderingContainerNode setName(String name)
    {
        this.name = name;
        return this;
    }

    public Node getContent()
    {
        return this.content;
    }

    public PushRerenderingContainerNode setContent(Node content)
    {
        this.content = content;
        return this;
    }

    @Override
    public PushRerenderingContainerNode setTarget(Target target)
    {
        super.setTarget(target);
        return this;
    }

    @Override
    public String toString()
    {
        return "PushRerenderingContainerNode [type=" + this.type + ", name=" + this.name + ", content=" + this.content + "]";
    }

}
