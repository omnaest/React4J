package org.omnaest.react4j.component.stattile.internal;

import org.omnaest.react4j.component.stattile.StatTile;
import org.omnaest.react4j.component.stattile.internal.renderer.StatTileRenderer;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.support.UIComponentProvider;
import org.omnaest.react4j.service.internal.component.AbstractUIComponent;
import org.omnaest.react4j.service.internal.component.ComponentContext;

/**
 * A {@link StatTile}. It holds no other component, so it is no parent of anything.
 */
public class StatTileImpl extends AbstractUIComponent<StatTile> implements StatTile
{
    private I18nText     label;
    private I18nText     value;
    private I18nText     caption;
    private StandardIcon icon;
    private Tone         tone;

    public StatTileImpl(ComponentContext context)
    {
        super(context);
    }

    private StatTileImpl(ComponentContext context, StatTileImpl template)
    {
        super(context);
        this.label = template.label;
        this.value = template.value;
        this.caption = template.caption;
        this.icon = template.icon;
        this.tone = template.tone;
    }

    @Override
    public UIComponentRenderer asRenderer()
    {
        return new StatTileRenderer(this.getTextResolver(), this.label, this.value, this.caption, this.icon == null ? null : this.icon.get(), this.tone,
                                    this::getId);
    }

    @Override
    public StatTile withLabel(String label)
    {
        this.label = label == null ? null : this.toI18nText(label);
        return this;
    }

    @Override
    public StatTile withValue(String value)
    {
        this.value = value == null ? null : this.toI18nText(value);
        return this;
    }

    @Override
    public StatTile withCaption(String caption)
    {
        this.caption = caption == null ? null : this.toI18nText(caption);
        return this;
    }

    @Override
    public StatTile withIcon(StandardIcon icon)
    {
        this.icon = icon;
        return this;
    }

    @Override
    public StatTile withTone(Tone tone)
    {
        this.tone = tone;
        return this;
    }

    @Override
    public UIComponentProvider<StatTile> asTemplateProvider()
    {
        return () -> new StatTileImpl(this.context, this);
    }
}
