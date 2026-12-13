package org.omnaest.react4j.component.page.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.page.internal.renderer.PageRenderer;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.component.AbstractUIComponent;
import org.omnaest.react4j.service.internal.component.ComponentContext;

public class PageImpl extends AbstractUIComponent<Page> implements Page
{
    private I18nText             title;
    private I18nText             subtitle;
    private Width                width   = Width.DEFAULT;
    private List<UIComponent<?>> actions = new ArrayList<>();
    private List<UIComponent<?>> content = new ArrayList<>();

    public PageImpl(ComponentContext context)
    {
        super(context);
    }

    private PageImpl(ComponentContext context, PageImpl template)
    {
        super(context);
        this.title = template.title;
        this.subtitle = template.subtitle;
        this.width = template.width;
        this.actions = new ArrayList<>(template.actions);
        this.content = new ArrayList<>(template.content);
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new PageRenderer(this.getTextResolver(), this.title, this.subtitle, this.width, this.actions, this.content, this::getId);
    }

    @Override
    public Page withTitle(String title)
    {
        this.title = title == null ? null : this.toI18nText(title);
        return this;
    }

    @Override
    public Page withSubtitle(String subtitle)
    {
        this.subtitle = subtitle == null ? null : this.toI18nText(subtitle);
        return this;
    }

    @Override
    public Page withWidth(Width width)
    {
        this.width = Optional.ofNullable(width)
                             .orElse(Width.DEFAULT);
        return this;
    }

    @Override
    public Page addAction(UIComponent<?> action)
    {
        if (action != null)
        {
            this.actions.add(action);
        }
        return this;
    }

    @Override
    public Page addAction(UIComponentFactoryFunction factoryFunction)
    {
        return this.addAction(factoryFunction.apply(this.getUiComponentFactory()));
    }

    @Override
    public Page addContent(UIComponent<?> content)
    {
        if (content != null)
        {
            this.content.add(content);
        }
        return this;
    }

    @Override
    public Page addContent(UIComponentFactoryFunction factoryFunction)
    {
        return this.addContent(factoryFunction.apply(this.getUiComponentFactory()));
    }

    @Override
    public Page addSection(Consumer<Section> section)
    {
        Section newSection = this.getUiComponentFactory()
                                 .newSection();
        section.accept(newSection);
        return this.addContent(newSection);
    }

    @Override
    public UIComponentProvider<Page> asTemplateProvider()
    {
        // the lists are copied: a component added to a templated instance must not be added to the page it was templated from
        return () -> new PageImpl(this.context, this);
    }
}
