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

import java.util.Map;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

public class HomePageNode extends AbstractNode
{
    @JsonProperty
    private String                     type = "HOMEPAGE";

    @JsonProperty
    private Node                       navigation;

    @JsonProperty
    private Node                       body;

    /** The framework's own strings of the root frame (see {@code FrameworkLabel}), keyed by the label key; absent in a hand-constructed test context. */
    @JsonProperty
    @JsonInclude(Include.NON_NULL)
    private Map<String, I18nTextValue> labels;

    @Override
    public String getType()
    {
        return this.type;
    }

    public Node getNavigation()
    {
        return this.navigation;
    }

    public HomePageNode setNavigation(Node navigation)
    {
        this.navigation = navigation;
        return this;
    }

    public Map<String, I18nTextValue> getLabels()
    {
        return this.labels;
    }

    public HomePageNode setLabels(Map<String, I18nTextValue> labels)
    {
        this.labels = labels;
        return this;
    }

    public Node getBody()
    {
        return this.body;
    }

    public HomePageNode setBody(Node body)
    {
        this.body = body;
        return this;
    }

}
