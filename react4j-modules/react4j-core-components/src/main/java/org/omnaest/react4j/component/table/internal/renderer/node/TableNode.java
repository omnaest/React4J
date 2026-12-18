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
package org.omnaest.react4j.component.table.internal.renderer.node;

import java.util.List;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.service.internal.nodes.AbstractNode;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Builder.Default;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
// The no-arg constructor is what the static node renderer registry instantiates to read this node's type key (NodeHierarchyStaticRenderer): without it the
// Table renderer is registered under the empty key and captures every node of an empty type, e.g. the Tabs content elements (NodeRendererRegistrationKeyGuardTest).
@NoArgsConstructor
@AllArgsConstructor
public class TableNode extends AbstractNode
{
    @JsonProperty
    private final String        type = "TABLE";

    @JsonProperty
    private List<I18nTextValue> columnTitles;

    @JsonProperty
    private List<RowNode>       rows;

    @JsonProperty
    private OptionsNode         options;

    /** The visually hidden header text of the trailing actions column; present only when at least one row has an action menu. */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private I18nTextValue       rowActionsLabel;

    @Data
    @Builder
    public static class OptionsNode
    {
        @JsonProperty
        @Default
        private String        size       = "";

        @JsonProperty
        @Default
        private boolean       responsive = true;

        /** The enum name of a density other than the default; absent for the default. */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String        density;

        /** 	rue for hover rows; absent otherwise. */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Boolean       hover;

        /** 	rue for striped rows; absent otherwise. */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Boolean       striped;

        /** The enum name of the breakpoint below which the rows reflow into stacked records (plan-372 K3d); absent for a table that never asked. */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String        stackedBelow;

        /**
         * The zero-based indexes of the columns that are full width in a stacked record (plan-372 K9 fix round 3); absent when none is declared. A structural
         * difference of the static render, like {@link #stackedBelow}: it only acts in the stacked form.
         */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private List<Integer> stackedFullWidthColumns;
    }

    public static class RowNode extends AbstractNode
    {
        @JsonProperty
        private String         type = "ROW";

        @JsonProperty
        private List<CellNode> cells;

        /** The action menu of the row (a DROPDOWN node); absent for a row without one. */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Node           actions;

        /** True for the selected row; absent otherwise. */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Boolean        selected;

        public Boolean getSelected()
        {
            return this.selected;
        }

        public RowNode setSelected(Boolean selected)
        {
            this.selected = selected;
            return this;
        }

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

        public Node getActions()
        {
            return this.actions;
        }

        public RowNode setActions(Node actions)
        {
            this.actions = actions;
            return this;
        }

    }

    public static class CellNode extends AbstractNode
    {
        @JsonProperty
        private String type = "CELL";

        @JsonProperty
        private Node   content;

        @Override
        public String getType()
        {
            return this.type;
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

    public List<I18nTextValue> getColumnTitles()
    {
        return this.columnTitles;
    }

    public TableNode setColumnTitles(List<I18nTextValue> columnTitles)
    {
        this.columnTitles = columnTitles;
        return this;
    }

    public List<RowNode> getRows()
    {
        return this.rows;
    }

    public TableNode setRows(List<RowNode> rows)
    {
        this.rows = rows;
        return this;
    }

}
