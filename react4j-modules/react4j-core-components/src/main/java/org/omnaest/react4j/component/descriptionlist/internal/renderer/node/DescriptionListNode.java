package org.omnaest.react4j.component.descriptionlist.internal.renderer.node;

import java.util.ArrayList;
import java.util.List;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.service.internal.nodes.AbstractNode;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Serialized as {@code {"type":"DESCRIPTIONLIST","items":[{"term":...,"description":...,"content":<node>}]}}. An item carries {@code description} (a text) or
 * {@code content} (a rendered component), and neither when its description is empty; both are ABSENT (not null) when unset. The client component
 * {@code DescriptionList.tsx} reads exactly this. Has the implicit no-arg constructor the static renderer registry needs to read the {@link #getType() type}
 * it registers under.
 */
public class DescriptionListNode extends AbstractNode implements Node
{
    @JsonProperty
    private String         type  = "DESCRIPTIONLIST";

    @JsonProperty
    private List<ItemNode> items = new ArrayList<>();

    public static class ItemNode
    {
        @JsonProperty
        private I18nTextValue term;

        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private I18nTextValue description;

        /**
         * The rendered description component, located under {@code item<N>/component0}.
         */
        @JsonProperty
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Node          content;

        public I18nTextValue getTerm()
        {
            return this.term;
        }

        public ItemNode setTerm(I18nTextValue term)
        {
            this.term = term;
            return this;
        }

        public I18nTextValue getDescription()
        {
            return this.description;
        }

        public ItemNode setDescription(I18nTextValue description)
        {
            this.description = description;
            return this;
        }

        public Node getContent()
        {
            return this.content;
        }

        public ItemNode setContent(Node content)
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

    public List<ItemNode> getItems()
    {
        return this.items;
    }

    public DescriptionListNode setItems(List<ItemNode> items)
    {
        this.items = items;
        return this;
    }
}
