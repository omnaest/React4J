package org.omnaest.react4j.component.section.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.section.internal.renderer.SectionRenderer;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.component.AbstractUIComponent;
import org.omnaest.react4j.service.internal.component.ComponentContext;

/**
 * A {@link Section}. It does not call {@code registerParent} for anything it holds, so the UI context ids of its content are those the content would have
 * without the section.
 */
public class SectionImpl extends AbstractUIComponent<Section> implements Section
{
    private I18nText             title;
    private I18nText             subtitle;
    private Role                 role;
    private List<UIComponent<?>> actions = new ArrayList<>();
    private List<UIComponent<?>> content = new ArrayList<>();

    public SectionImpl(ComponentContext context)
    {
        super(context);
    }

    private SectionImpl(ComponentContext context, SectionImpl template)
    {
        super(context);
        this.title = template.title;
        this.subtitle = template.subtitle;
        this.role = template.role;
        this.actions = new ArrayList<>(template.actions);
        this.content = new ArrayList<>(template.content);
    }

    /**
     * Every section has the same id: the renderer counts the sections above one by that segment of the location.
     */
    @Override
    protected String newComponentId(Class<?> type)
    {
        return SectionRenderer.SEGMENT;
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new SectionRenderer(this.getTextResolver(), this.title, this.subtitle, this.role, this.actions, this.content, this::getId);
    }

    @Override
    public Section withRole(Role role)
    {
        this.role = role;
        return this;
    }

    @Override
    public Section withTitle(String title)
    {
        this.title = title == null ? null : this.toI18nText(title);
        return this;
    }

    @Override
    public Section withSubtitle(String subtitle)
    {
        this.subtitle = subtitle == null ? null : this.toI18nText(subtitle);
        return this;
    }

    @Override
    public Section addAction(UIComponent<?> action)
    {
        if (action != null)
        {
            this.actions.add(action);
        }
        return this;
    }

    @Override
    public Section addContent(UIComponent<?> content)
    {
        if (content != null)
        {
            this.content.add(content);
        }
        return this;
    }

    @Override
    public Section addSection(Consumer<Section> nested)
    {
        Section newSection = this.getUiComponentFactory()
                                 .newSection();
        nested.accept(newSection);
        return this.addContent(newSection);
    }

    @Override
    public UIComponentProvider<Section> asTemplateProvider()
    {
        // the lists are copied: a component added to a templated instance must not be added to the section it was templated from
        return () -> new SectionImpl(this.context, this);
    }
}
