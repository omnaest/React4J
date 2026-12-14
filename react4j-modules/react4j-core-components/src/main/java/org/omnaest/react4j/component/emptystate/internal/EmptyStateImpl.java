package org.omnaest.react4j.component.emptystate.internal;

import org.omnaest.react4j.component.emptystate.EmptyState;
import org.omnaest.react4j.component.emptystate.internal.renderer.EmptyStateRenderer;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.component.AbstractUIComponent;
import org.omnaest.react4j.service.internal.component.ComponentContext;

/**
 * An {@link EmptyState}. It holds at most one other component, the action, which it returns as a sub component of its renderer.
 */
public class EmptyStateImpl extends AbstractUIComponent<EmptyState> implements EmptyState
{
    private StandardIcon   icon;
    private I18nText       title;
    private I18nText       text;
    private UIComponent<?> action;

    public EmptyStateImpl(ComponentContext context)
    {
        super(context);
    }

    private EmptyStateImpl(ComponentContext context, EmptyStateImpl template)
    {
        super(context);
        this.icon = template.icon;
        this.title = template.title;
        this.text = template.text;
        this.action = template.action;
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new EmptyStateRenderer(this.getTextResolver(), this.icon == null ? null : this.icon.get(), this.title, this.text, this.action, this::getId);
    }

    @Override
    public EmptyState withIcon(StandardIcon icon)
    {
        this.icon = icon;
        return this;
    }

    @Override
    public EmptyState withTitle(String title)
    {
        this.title = title == null ? null : this.toI18nText(title);
        return this;
    }

    @Override
    public EmptyState withText(String text)
    {
        this.text = text == null ? null : this.toI18nText(text);
        return this;
    }

    @Override
    public EmptyState withAction(UIComponent<?> action)
    {
        if (action != null)
        {
            this.action = action;
        }
        return this;
    }

    @Override
    public UIComponentProvider<EmptyState> asTemplateProvider()
    {
        return () -> new EmptyStateImpl(this.context, this);
    }
}
