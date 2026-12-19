package org.omnaest.react4j.browser;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.provider.VolatileUIState;
import org.omnaest.react4j.domain.provider.VolatileValue;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * The fixture screen of the plan-409 browser ITs ({@link VolatileUIStateBrowserIT}, {@link VolatileUIStateReconnectBrowserIT}): a minimal screen
 * holding one volatile value and one navigational value, so that a browser can tell "gone after a reload" from "kept".
 * <ul>
 * <li>A {@code Modal} titled {@value #DIALOG_TITLE}, shown while the volatile value {@code dialogOpen} is true, opened by the button
 * {@value #OPEN_BUTTON} and closed only by the modal's own close (its handler resets the value).</li>
 * <li>The navigational value {@code selectedItem}: an ordinary application field, set by the button {@value #SELECT_BUTTON} and shown as the text
 * {@code selected:<item>}. The framework must never touch it.</li>
 * <li>Two buttons that make a round trip without closing the dialog: {@value #PING_BUTTON} outside the modal (reachable while it is closed) and
 * {@value #ROUND_TRIP_BUTTON} inside the modal (reachable while it is open, because the modal's backdrop covers everything else). Both count up the
 * text {@code round-trips:<n>}.</li>
 * <li>A {@code StreamingText}, so that the page mounts a push node and opens its stream (the hosting application needs
 * {@code @EnableReactUIServerPush}).</li>
 * </ul>
 * The volatile value is read inside a {@code RerenderingContainer} content function: a root consumer runs once at startup, with no page.
 * <p>
 * Deliberately a plain class and not a Spring bean: each IT that needs it owns an application, and a component here would be picked up by the scan of
 * every sibling IT of this package.
 */
public final class VolatileStateFixtureScreen implements UIComponentFactoryFunction
{
    public static final String            DIALOG_TITLE      = "Volatile dialog";
    public static final String            OPEN_BUTTON       = "Open dialog";
    public static final String            SELECT_BUTTON     = "Select item B";
    public static final String            PING_BUTTON       = "Ping";
    public static final String            ROUND_TRIP_BUTTON = "Round trip";
    public static final String            INITIAL_ITEM      = "item A";
    public static final String            SELECTED_ITEM     = "item B";
    public static final String            PUSH_NODE_TEXT    = "push node";

    private final VolatileValue<Boolean>  dialogOpen;
    private final AtomicReference<String> selectedItem      = new AtomicReference<>(INITIAL_ITEM);
    private final AtomicInteger           roundTrips        = new AtomicInteger(0);

    public VolatileStateFixtureScreen(VolatileUIState volatileUIState)
    {
        this.dialogOpen = volatileUIState.value("dialogOpen", false);
    }

    public static String selectedText(String item)
    {
        return "selected:" + item;
    }

    public static String roundTripsText(int count)
    {
        return "round-trips:" + count;
    }

    @Override
    public UIComponent<?> apply(UIComponentFactory factory)
    {
        return factory.newComposite()
                      .addNewComponent(childFactory -> childFactory.newStreamingText()
                                                                   .withName("pushNode")
                                                                   .withText(PUSH_NODE_TEXT))
                      .addNewComponent(childFactory -> childFactory.newRerenderingContainer()
                                                                   .withContent(this::content));
    }

    private UIComponent<?> content(UIComponentFactory factory)
    {
        return factory.newComposite()
                      .addNewComponent(childFactory -> childFactory.newText()
                                                                   .addNonTranslatedText(selectedText(this.selectedItem.get())))
                      .addNewComponent(childFactory -> childFactory.newText()
                                                                   .addNonTranslatedText(roundTripsText(this.roundTrips.get())))
                      .addNewComponent(childFactory -> childFactory.newButton()
                                                                   .withName(OPEN_BUTTON)
                                                                   .onClick(() -> this.dialogOpen.set(true)))
                      .addNewComponent(childFactory -> childFactory.newButton()
                                                                   .withName(SELECT_BUTTON)
                                                                   .onClick(() -> this.selectedItem.set(SELECTED_ITEM)))
                      .addNewComponent(childFactory -> childFactory.newButton()
                                                                   .withName(PING_BUTTON)
                                                                   .onClick(this.roundTrips::incrementAndGet))
                      .addNewComponent(childFactory -> childFactory.newModal()
                                                                   .withTitle(DIALOG_TITLE)
                                                                   .withVisible(this.dialogOpen.get())
                                                                   .onClose(this.dialogOpen::reset)
                                                                   .withContent(childFactory.newButton()
                                                                                            .withName(ROUND_TRIP_BUTTON)
                                                                                            .onClick(this.roundTrips::incrementAndGet)));
    }
}
