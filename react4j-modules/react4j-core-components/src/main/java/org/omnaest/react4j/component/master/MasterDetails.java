package org.omnaest.react4j.component.master;

import org.omnaest.react4j.domain.EventHandler;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.support.ComponentAndUIContextConsumer;

public interface MasterDetails extends UIComponent<MasterDetails>
{
    public MasterDetails withMasterContainer(ComponentAndUIContextConsumer<MasterContainer> masterAndUiContext);

    public MasterDetails withDetailsContainer(ComponentAndUIContextConsumer<DetailsContainer> detailsAndUiContext);

    /**
     * The two panes of a master-detail screen.
     */
    public static enum Pane
    {
        MASTER, DETAILS
    }

    /**
     * Below the md breakpoint (a phone) shows only the given {@link Pane}: the other one is hidden ({@code GridContainer.Cell#withHiddenBelow(MD)}). From md
     * upwards both panes are shown side by side, whatever this says. The application chooses the pane from its own state (nothing selected: {@link Pane#MASTER};
     * a record selected: {@link Pane#DETAILS}).
     * <p>
     * Never called (or called with {@code null}), both panes keep showing at every width and the output is byte-identical to what it was before this method
     * existed. Interactive renderer only: a {@code MasterDetails} is a {@code GridContainer} and the static render has no cell wrappers (see
     * {@code GridContainer.Cell#withColumnSpan(int)}).
     *
     * @param pane
     *            the pane a phone shows, or {@code null} for both
     * @return this
     */
    public MasterDetails withActivePane(Pane pane);

    /**
     * A "back" button above the details pane for a phone: a button with the left-chevron icon and the given text, shown only below md ({@code d-md-none}) and
     * only while {@link Pane#DETAILS} is the active pane (see {@link #withActivePane(Pane)}). Its handler is where the application switches the active pane back
     * to {@link Pane#MASTER}. After the round trip the keyboard focus moves to the link of the selected row in the master pane (or, when none is selected, to the
     * first link there), so that a keyboard user does not start again at the top of the page.
     * <p>
     * The text is the application's: it is content ("All partners"), not framework chrome, and is translated like every other text. Never called, nothing is
     * added and the output is byte-identical.
     *
     * @param text
     *            the visible text of the button, not {@code null} or blank
     * @param onBack
     *            the click handler, not {@code null}
     * @return this
     * @throws IllegalArgumentException
     *             naming {@code MasterDetails.withBackAction} for a {@code null} or blank text or a {@code null} handler
     */
    public MasterDetails withBackAction(String text, EventHandler onBack);

    public static interface Container<RT>
    {
        public RT withContent(UIComponent<?> content);

        public RT withColumnSpan(int columnSpan);
    }

    public static interface MasterContainer extends Container<MasterContainer>
    {
    }

    public static interface DetailsContainer extends Container<DetailsContainer>
    {
    }
}
