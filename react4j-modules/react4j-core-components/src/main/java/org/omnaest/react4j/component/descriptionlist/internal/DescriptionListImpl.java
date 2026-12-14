package org.omnaest.react4j.component.descriptionlist.internal;

import java.util.ArrayList;
import java.util.List;

import org.omnaest.react4j.component.descriptionlist.DescriptionList;
import org.omnaest.react4j.component.descriptionlist.internal.renderer.DescriptionListRenderer;
import org.omnaest.react4j.component.descriptionlist.internal.renderer.DescriptionListRenderer.Item;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.component.AbstractUIComponent;
import org.omnaest.react4j.service.internal.component.ComponentContext;

/**
 * A {@link DescriptionList}. Its items may hold components, which its renderer returns as sub components.
 */
public class DescriptionListImpl extends AbstractUIComponent<DescriptionList> implements DescriptionList
{
    private final List<Item> items = new ArrayList<>();

    public DescriptionListImpl(ComponentContext context)
    {
        super(context);
    }

    private DescriptionListImpl(ComponentContext context, DescriptionListImpl template)
    {
        super(context);
        this.items.addAll(template.items);
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new DescriptionListRenderer(this.getTextResolver(), List.copyOf(this.items), this::getId);
    }

    @Override
    public DescriptionList addItem(String term, String description)
    {
        this.requireTerm(term);
        this.items.add(new Item(this.toI18nText(term), description == null ? null : this.toI18nText(description), null));
        return this;
    }

    @Override
    public DescriptionList addItem(String term, UIComponent<?> description)
    {
        this.requireTerm(term);
        this.items.add(new Item(this.toI18nText(term), null, description));
        return this;
    }

    private void requireTerm(String term)
    {
        if (term == null || term.isBlank())
        {
            throw new IllegalArgumentException("DescriptionList.addItem: the term must not be null or blank");
        }
    }

    @Override
    public UIComponentProvider<DescriptionList> asTemplateProvider()
    {
        return () -> new DescriptionListImpl(this.context, this);
    }
}
