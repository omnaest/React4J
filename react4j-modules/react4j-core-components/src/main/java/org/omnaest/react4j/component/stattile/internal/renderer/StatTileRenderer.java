package org.omnaest.react4j.component.stattile.internal.renderer;

import java.util.Optional;
import java.util.stream.Stream;

import org.omnaest.react4j.component.stattile.StatTile;
import org.omnaest.react4j.component.stattile.internal.renderer.node.StatTileNode;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.context.data.Data;
import org.omnaest.react4j.domain.i18n.I18nText;
import org.omnaest.react4j.domain.i18n.I18nTextValue;
import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.domain.rendering.UIComponentRenderer;
import org.omnaest.react4j.domain.rendering.components.LocationSupport;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;
import org.omnaest.react4j.domain.rendering.node.NodeRenderType;
import org.omnaest.react4j.domain.rendering.node.NodeRenderer;
import org.omnaest.react4j.domain.rendering.node.NodeRendererRegistry;
import org.omnaest.react4j.domain.rendering.node.NodeRenderingProcessor;
import org.omnaest.react4j.service.internal.component.IconMarkup;
import org.omnaest.react4j.service.internal.service.LocalizedTextResolverService;
import org.omnaest.utils.functional.Provider;
import org.omnaest.utils.template.TemplateUtils;
import org.omnaest.utils.template.TemplateUtils.PreparableTemplateProcessor;

import lombok.RequiredArgsConstructor;

/**
 * Renders a {@link StatTile} to its {@link StatTileNode} and, statically, to the markup the client component {@code StatTile.tsx} also produces (the element
 * order and the classes are the contract between the two renderers).
 * <p>
 * <b>The tone mapping is ONE total function</b>, {@link #toneClass}: NEUTRAL (and a node without a tone) {@code text-body-secondary}, every other member
 * {@code text-<tone>-emphasis}, the colour utilities that read on all three served stylesheets (plan-372 Q16, the badge measurements). It colours the caption
 * and the icon only. {@code StatTile.tsx} holds the same table.
 */
@RequiredArgsConstructor
public class StatTileRenderer implements UIComponentRenderer
{
    private final LocalizedTextResolverService textResolver;
    private final I18nText                     label;
    private final I18nText                     value;
    private final I18nText                     caption;
    private final String                       iconKey;
    private final StatTile.Tone                tone;
    private final Provider<String>             idProvider;

    /**
     * The text colour class of a tone. Total over the enum: the switch is exhaustive, so a new member does not compile until it has a class here.
     *
     * @param tone
     *            the tone, {@code null} is NEUTRAL
     * @return
     */
    public static String toneClass(StatTile.Tone tone)
    {
        return switch (tone == null ? StatTile.Tone.NEUTRAL : tone)
        {
            case NEUTRAL -> "text-body-secondary";
            case SUCCESS -> "text-success-emphasis";
            case WARNING -> "text-warning-emphasis";
            case DANGER -> "text-danger-emphasis";
            case INFO -> "text-info-emphasis";
        };
    }

    @Override
    public Location getLocation(LocationSupport locationSupport)
    {
        return locationSupport.createLocation(this.idProvider.get());
    }

    @Override
    public Node render(RenderingProcessor renderingProcessor, Location location, Optional<Data> data)
    {
        return new StatTileNode().setLabel(this.resolve(this.label, location))
                                 .setValue(this.resolve(this.value, location))
                                 .setCaption(this.resolve(this.caption, location))
                                 .setIcon(this.iconKey)
                                 .setTone(this.tone == null || this.tone == StatTile.Tone.NEUTRAL ? null : this.tone.name());
    }

    private I18nTextValue resolve(I18nText text, Location location)
    {
        return text == null ? null : this.textResolver.apply(text, location);
    }

    @Override
    public void manageNodeRenderers(NodeRendererRegistry registry)
    {
        registry.register(StatTileNode.class, NodeRenderType.HTML, new NodeRenderer<StatTileNode>() {
            @Override
            public String render(StatTileNode node, NodeRenderingProcessor nodeRenderingProcessor)
            {
                String toneClass = toneClass(node.getTone() == null ? null : StatTile.Tone.valueOf(node.getTone()));
                PreparableTemplateProcessor template = TemplateUtils.builder()
                                                                    .useTemplateClassResource(this.getClass(), "/render/templates/html/stat_tile.html")
                                                                    .add("hasTopRow", node.getLabel() != null || node.getIcon() != null)
                                                                    .add("toneClass", toneClass);
                // the keys stay absent without the value, so that the template emits the element only when there is one
                if (node.getLabel() != null)
                {
                    template.add("label", nodeRenderingProcessor.render(node.getLabel()));
                }
                if (node.getValue() != null)
                {
                    template.add("value", nodeRenderingProcessor.render(node.getValue()));
                }
                if (node.getCaption() != null)
                {
                    template.add("caption", nodeRenderingProcessor.render(node.getCaption()));
                }
                if (node.getIcon() != null)
                {
                    template.add("icon", IconMarkup.decorated(node.getIcon(), toneClass));
                }
                return template.build()
                               .get();
            }
        });
    }

    @Override
    public Stream<ParentLocationAndComponent> getSubComponents(Location parentLocation)
    {
        return Stream.empty();
    }

    @Override
    public void manageEventHandler(EventHandlerRegistrationSupport eventHandlerRegistrationSupport)
    {
        // a tile has no handler and no children
    }
}
