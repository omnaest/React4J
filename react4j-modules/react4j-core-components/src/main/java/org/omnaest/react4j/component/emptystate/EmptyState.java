package org.omnaest.react4j.component.emptystate;

import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.UIComponent;

/**
 * An empty state: what a list, a table or a section shows when there is nothing to show yet. The caller states WHAT is shown (an optional icon, a title, an
 * explaining text and an optional action that leads out of the empty state); the framework draws the sizes (the icon is the largest element, the title the next,
 * the text is body text), the muted colours and the centring.
 * <p>
 * It has no surface of its own: it sits inside a {@code Section} or a {@code Card}, which supply the boundary. Every text is translated like the texts of the other
 * components. The icon is decorative (hidden from assistive technology), because the title and the text already say what it shows. A typical empty state tells
 * what is missing in the title ("No pumps yet"), what to do in the text ("Add a pump to start monitoring it.") and offers that step as the action.
 */
public interface EmptyState extends UIComponent<EmptyState>
{
    /**
     * A decorative icon above the title.
     *
     * @param icon
     *            the icon, or {@code null} to unset it
     * @return this
     */
    public EmptyState withIcon(StandardIcon icon);

    /**
     * The headline of the empty state ("No pumps yet").
     *
     * @param title
     *            the text, or {@code null} to unset it
     * @return this
     */
    public EmptyState withTitle(String title);

    /**
     * The sentence under the title that says what to do ("Add a pump to start monitoring it.").
     *
     * @param text
     *            the text, or {@code null} to unset it
     * @return this
     */
    public EmptyState withText(String text);

    /**
     * The one way out of the empty state, usually a primary {@code Button}. A second call replaces the first: an empty state offers one primary way out.
     *
     * @param action
     *            the component, or {@code null}, which is ignored (an action already set stays)
     * @return this
     */
    public EmptyState withAction(UIComponent<?> action);
}
