package org.omnaest.react4j.component.descriptionlist;

import org.omnaest.react4j.domain.UIComponent;

/**
 * A description list: the terms of a record and what they are, as the detail of a master-detail view or any other "label and value" block ("Name -
 * Pumpwerk GmbH", "Status - a badge"). The caller states the pairs, in the order they are shown; the framework draws the layout: the term and its description
 * sit side by side from the sm breakpoint upwards and are stacked below it, the terms are muted, and the pairs are spaced evenly.
 * <p>
 * It has no surface of its own: it sits inside a {@code Section} or a {@code Card}, which supply the boundary. Every text is translated like the texts of the
 * other components. It renders a real {@code dl} with one {@code dt} and one {@code dd} per item, so assistive technology reads it as a list of terms and
 * their descriptions.
 */
public interface DescriptionList extends UIComponent<DescriptionList>
{
    /**
     * Adds an item whose description is a text.
     *
     * @param term
     *            the label of the item, not {@code null} and not blank
     * @param description
     *            the text, or {@code null} for an item with an empty description
     * @return this
     * @throws IllegalArgumentException
     *             naming this method, for a {@code null} or blank term
     */
    public DescriptionList addItem(String term, String description);

    /**
     * Adds an item whose description is a component, for a value that is more than text: a {@code Badge}, a link, a few lines.
     *
     * @param term
     *            the label of the item, not {@code null} and not blank
     * @param description
     *            the component, or {@code null} for an item with an empty description
     * @return this
     * @throws IllegalArgumentException
     *             naming this method, for a {@code null} or blank term
     */
    public DescriptionList addItem(String term, UIComponent<?> description);
}
