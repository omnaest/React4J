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
import java.util.Map;

import org.omnaest.react4j.domain.raw.Node;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

public class GridContainerNode extends AbstractNode
{
    @JsonProperty
    private String        type = "CONTAINER";

    @JsonProperty
    private String        locator;

    @JsonProperty
    private List<RowNode> rows;

    @JsonProperty
    private boolean       unlimitedColumns;

    public static class RowNode extends AbstractNode
    {
        @JsonProperty
        private String         type = "ROW";

        @JsonProperty
        private List<CellNode> cells;

        @Override
        public String getType()
        {
            return this.type;
        }

        public List<CellNode> getCells()
        {
            return this.cells;
        }

        public RowNode setCells(List<CellNode> cells)
        {
            this.cells = cells;
            return this;
        }

    }

    public static class CellNode extends AbstractNode
    {
        @JsonProperty
        private String               type    = "CELL";

        @JsonProperty
        private int                  colspan = 1;

        @JsonProperty
        private Node                 content;

        /**
         * The spans per breakpoint, keyed by the {@code GridContainer.Breakpoint} member name in enum order; ABSENT when the cell has none (plan-372 K3a).
         */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Map<String, Integer> spans;

        /**
         * The {@code GridContainer.Breakpoint} member name below which the cell is hidden; ABSENT when it is shown at every width (plan-372 K3a).
         */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String               hiddenBelow;

        /**
         * The {@code GridContainer.Breakpoint} member name from which the cell is hidden; ABSENT when it is hidden at no width (plan-372 K3c).
         */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String               hiddenFrom;

        /**
         * The {@code GridContainer.VerticalAlignment} member name of the cell; ABSENT when the cell asked for none (plan-410 L1).
         */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String               verticalAlignment;

        /**
         * The cell's identity across re-renders (plan-422 S1); ABSENT when the cell has none and is identified by its position. The client uses it as the
         * React key of the cell. STRUCTURAL for the static render, which writes no cell wrapper.
         */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String               identity;

        /**
         * {@code true} when the cell is hidden at every width (plan-422 S2); ABSENT otherwise (written only for {@code true}). STRUCTURAL for the static
         * render, which writes no cell wrapper.
         */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Boolean              hidden;

        public String getIdentity()
        {
            return this.identity;
        }

        public CellNode setIdentity(String identity)
        {
            this.identity = identity;
            return this;
        }

        public Boolean getHidden()
        {
            return this.hidden;
        }

        public CellNode setHidden(Boolean hidden)
        {
            this.hidden = hidden;
            return this;
        }

        public String getVerticalAlignment()
        {
            return this.verticalAlignment;
        }

        public CellNode setVerticalAlignment(String verticalAlignment)
        {
            this.verticalAlignment = verticalAlignment;
            return this;
        }

        public String getHiddenFrom()
        {
            return this.hiddenFrom;
        }

        public CellNode setHiddenFrom(String hiddenFrom)
        {
            this.hiddenFrom = hiddenFrom;
            return this;
        }

        @Override
        public String getType()
        {
            return this.type;
        }

        public Map<String, Integer> getSpans()
        {
            return this.spans;
        }

        public CellNode setSpans(Map<String, Integer> spans)
        {
            this.spans = spans;
            return this;
        }

        public String getHiddenBelow()
        {
            return this.hiddenBelow;
        }

        public CellNode setHiddenBelow(String hiddenBelow)
        {
            this.hiddenBelow = hiddenBelow;
            return this;
        }

        public int getColspan()
        {
            return this.colspan;
        }

        public CellNode setColspan(int colSpan)
        {
            this.colspan = colSpan;
            return this;
        }

        public Node getContent()
        {
            return this.content;
        }

        public CellNode setContent(Node content)
        {
            this.content = content;
            return this;
        }

    }

    @Override
    public String getType()
    {
        return this.type;
    }

    public String getLocator()
    {
        return this.locator;
    }

    public GridContainerNode setLocator(String locator)
    {
        this.locator = locator;
        return this;
    }

    public List<RowNode> getRows()
    {
        return this.rows;
    }

    public GridContainerNode setRows(List<RowNode> rows)
    {
        this.rows = rows;
        return this;
    }

    public GridContainerNode setUnlimitedColumns(boolean unlimitedColumns)
    {
        this.unlimitedColumns = unlimitedColumns;
        return this;
    }

    public boolean isUnlimitedColumns()
    {
        return this.unlimitedColumns;
    }

}
