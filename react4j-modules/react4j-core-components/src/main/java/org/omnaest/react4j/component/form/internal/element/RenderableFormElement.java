package org.omnaest.react4j.component.form.internal.element;

import org.omnaest.react4j.component.form.Form.FormElement;
import org.omnaest.react4j.component.form.internal.renderer.node.element.FormElementNode;
import org.omnaest.react4j.domain.Location;
import org.omnaest.react4j.domain.rendering.components.RenderingProcessor;

/**
 * The rendering contract of a {@link FormElement}, kept off the published {@code Form.FormElement} interface because its result type
 * {@link FormElementNode} is an internal wire node. Every {@link FormElement} the framework creates implements it
 * ({@link AbstractFormElementImpl}), and {@code FormImpl#add(FormElement)} refuses any element that does not, so the form renderer can rely on it.
 */
public interface RenderableFormElement
{
    /**
     * The {@link RenderingProcessor}-aware render entry point, threaded down from {@code FormRendererImpl.render(...)} (which already receives it) so a
     * {@link FormElement} can reach the {@link org.omnaest.react4j.domain.rendering.components.HandlerEmitter} instead of registering against an
     * {@code EventHandlerRegistry} field baked in at construction time.
     *
     * @param renderingProcessor
     * @param parentLocation
     * @return
     */
    public FormElementNode render(RenderingProcessor renderingProcessor, Location parentLocation);

    /**
     * Compatibility overload predating the {@link RenderingProcessor}-aware one - renders with no {@link RenderingProcessor}. Every implementation must
     * treat a {@code null} processor the same as a {@link RenderingProcessor} whose {@code handlers()} returns no real
     * {@link org.omnaest.react4j.domain.rendering.components.HandlerEmitter}.
     *
     * @param parentLocation
     * @return
     */
    public default FormElementNode render(Location parentLocation)
    {
        return this.render(null, parentLocation);
    }
}
