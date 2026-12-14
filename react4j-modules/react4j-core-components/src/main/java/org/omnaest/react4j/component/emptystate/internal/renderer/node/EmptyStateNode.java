package org.omnaest.react4j.component.emptystate.internal.renderer.node;

import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.service.internal.nodes.AbstractNode;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Serialized as {@code {"type":"EMPTYSTATE","icon":<Font Awesome key>,"title":...,"text":...,"action":<node>}}. Every field but {@code type} is ABSENT (not null)
 * when unset. The client component {@code EmptyState.tsx} reads exactly this. Has the implicit no-arg constructor the static renderer registry needs to read the
 * {@link #getType() type} it registers under.
 */
public class EmptyStateNode extends AbstractNode implements Node
{
    @JsonProperty
    private String        type = "EMPTYSTATE";

    /**
     * The Font Awesome key of the icon (the mapping lives only in {@code StandardIcon}).
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String        icon;

    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private I18nTextValue title;

    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private I18nTextValue text;

    /**
     * The rendered action component, located under {@code action/component0}.
     */
    @JsonProperty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Node          action;

    @Override
    public String getType()
    {
        return this.type;
    }

    public String getIcon()
    {
        return this.icon;
    }

    public EmptyStateNode setIcon(String icon)
    {
        this.icon = icon;
        return this;
    }

    public I18nTextValue getTitle()
    {
        return this.title;
    }

    public EmptyStateNode setTitle(I18nTextValue title)
    {
        this.title = title;
        return this;
    }

    public I18nTextValue getText()
    {
        return this.text;
    }

    public EmptyStateNode setText(I18nTextValue text)
    {
        this.text = text;
        return this;
    }

    public Node getAction()
    {
        return this.action;
    }

    public EmptyStateNode setAction(Node action)
    {
        this.action = action;
        return this;
    }
}
