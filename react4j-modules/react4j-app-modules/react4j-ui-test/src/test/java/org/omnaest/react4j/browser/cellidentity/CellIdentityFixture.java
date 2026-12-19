package org.omnaest.react4j.browser.cellidentity;

import java.util.concurrent.atomic.AtomicBoolean;

import org.omnaest.react4j.domain.GridContainer;
import org.omnaest.react4j.domain.ScrollbarContainer;
import org.omnaest.react4j.domain.UIComponent;
import org.omnaest.react4j.domain.UIComponentFactory;
import org.omnaest.react4j.domain.context.document.Document;
import org.omnaest.react4j.domain.context.document.Document.Field;

/**
 * Plan-422 browser fixture: the screens of {@link CellIdentityBrowserIT}. Every block is one {@code RerenderingContainer}, so a click re-renders that block
 * only, from the server state held here (the same way an application's state drives what is shown).
 * <ul>
 * <li><b>Identified row</b> ({@code identified}) and <b>control row</b> ({@code control}): a row of a first card with a button and a second card with a tall
 * scrollable area of its own. Two buttons of the block remove and re-add the FIRST cell. The only difference between the two rows is that the cells of the
 * identified row carry {@code withIdentity}: the control row is the defect, and shows that the browser test can see it.</li>
 * <li><b>Hidden block</b> ({@code hidden}): a row of a cell with a text input and the buttons that hide and show it with {@code withHidden}, its cell never
 * leaves the row. <b>Removed block</b> ({@code removed}): the same, but the cell is removed from the row instead of hidden (the negative control for the
 * state surviving). <b>Window block</b> ({@code window}): a cell with hiddenBelow(SM) and hiddenFrom(XL), the combination that is shown at the widths in
 * between (the negative control for the display probe).</li>
 * </ul>
 */
public class CellIdentityFixture
{
    public static final int     LINES                  = 400;
    public static final String  MARKER_PREFIX          = "SECOND-MARKER-";

    private final AtomicBoolean identifiedFirstRemoved = new AtomicBoolean(false);
    private final AtomicBoolean controlFirstRemoved    = new AtomicBoolean(false);
    private final AtomicBoolean hiddenCellHidden       = new AtomicBoolean(false);
    private final AtomicBoolean removedCellRemoved     = new AtomicBoolean(false);

    public UIComponent<?> create(UIComponentFactory factory)
    {
        return factory.newComposite()
                      .addNewComponent(f -> this.scrollBlock(f, "identified", true, this.identifiedFirstRemoved))
                      .addNewComponent(f -> this.scrollBlock(f, "control", false, this.controlFirstRemoved))
                      .addNewComponent(f -> this.stateBlock(f, "hidden", this.hiddenCellHidden, true))
                      .addNewComponent(f -> this.stateBlock(f, "removed", this.removedCellRemoved, false))
                      .addNewComponent(f -> this.windowBlock(f));
    }

    private UIComponent<?> scrollBlock(UIComponentFactory factory, String kind, boolean identified, AtomicBoolean firstRemoved)
    {
        return factory.newRerenderingContainer()
                      .withContent(f -> f.newComposite()
                                         .addNewComponent(g -> g.newButton()
                                                                .withName("Remove first " + kind)
                                                                .onClick(() -> firstRemoved.set(true)))
                                         .addNewComponent(g -> g.newButton()
                                                                .withName("Add first " + kind)
                                                                .onClick(() -> firstRemoved.set(false)))
                                         .addNewComponent(g -> g.newGridContainer()
                                                                .addRow(row ->
                                                                {
                                                                    if (!firstRemoved.get())
                                                                    {
                                                                        row.addCell(cell -> this.identify(cell, identified, "first").withColumnSpan(4)
                                                                                                .withContent(g.newCard()
                                                                                                              .withLinkLocator("first-" + kind)
                                                                                                              .withTitle("First " + kind)
                                                                                                              .withContent(g.newParagraph()
                                                                                                                            .addNonTranslatedText("The first card of the "
                                                                                                                                                  + kind + " row."))));
                                                                    }
                                                                    row.addCell(cell -> this.identify(cell, identified, "second").withColumnSpan(8)
                                                                                            .withContent(this.secondCard(g, kind)));
                                                                })));
    }

    private GridContainer.Cell identify(GridContainer.Cell cell, boolean identified, String identity)
    {
        return identified ? cell.withIdentity(identity) : cell;
    }

    private UIComponent<?> secondCard(UIComponentFactory factory, String kind)
    {
        return factory.newCard()
                      .withLinkLocator("second-" + kind)
                      .withTitle("Second " + kind)
                      .withContent(factory.newScrollbarContainer()
                                          .withVerticalBox(ScrollbarContainer.VerticalBoxMode.HALF_VIEWPORT_HEIGHT)
                                          .withContent(this.lines(factory, MARKER_PREFIX + kind)));
    }

    private UIComponent<?> lines(UIComponentFactory factory, String marker)
    {
        org.omnaest.react4j.domain.Composite lines = factory.newComposite()
                                                            .addNewComponent(f -> f.newParagraph()
                                                                                   .addNonTranslatedText(marker));
        for (int i = 1; i <= LINES; i++)
        {
            int line = i;
            lines.addNewComponent(f -> f.newParagraph()
                                        .addNonTranslatedText("line " + line));
        }
        return lines;
    }

    /**
     * A row of a visible cell holding the two buttons, and the cell under test holding a text input in a card: {@code hide} makes it {@code withHidden} (it
     * stays in the row), otherwise the toggle removes it from the row.
     */
    private UIComponent<?> stateBlock(UIComponentFactory factory, String kind, AtomicBoolean state, boolean hide)
    {
        String verb = hide ? "Hide" : "Remove";
        return factory.newRerenderingContainer()
                      .withContent(f -> f.newGridContainer()
                                         .addRow(row ->
                                         {
                                             row.addCell(cell -> cell.withColumnSpan(4)
                                                                     .withContent(f.newComposite()
                                                                                   .addNewComponent(g -> g.newButton()
                                                                                                          .withName(verb + " " + kind)
                                                                                                          .onClick(() -> state.set(true)))
                                                                                   .addNewComponent(g -> g.newButton()
                                                                                                          .withName("Show " + kind)
                                                                                                          .onClick(() -> state.set(false)))));
                                             if (hide || !state.get())
                                             {
                                                 row.addCell(cell -> cell.withColumnSpan(8)
                                                                         .withHidden(hide && state.get())
                                                                         .withContent(f.newCard()
                                                                                       .withLinkLocator("cell-" + kind)
                                                                                       .withTitle("Cell " + kind)
                                                                                       .withContent(f.newForm()
                                                                                                     .withUIContext((form, uiContext) ->
                                                                                                     {
                                                                                                         Document document = uiContext.getFirstDocument();
                                                                                                         Field field = document.getField("typed-" + kind);
                                                                                                         form.attachTo(document);
                                                                                                         form.addInputField(input -> input.attachToField(field)
                                                                                                                                          .withLabel("Typed " + kind));
                                                                                                     }))));
                                             }
                                         }));
    }

    private UIComponent<?> windowBlock(UIComponentFactory factory)
    {
        return factory.newGridContainer()
                      .addRow(row -> row.addCell(cell -> cell.withColumnSpan(12)
                                                             .withHiddenBelow(GridContainer.Breakpoint.SM)
                                                             .withHiddenFrom(GridContainer.Breakpoint.XL)
                                                             .withContent(factory.newCard()
                                                                                 .withLinkLocator("cell-window")
                                                                                 .withTitle("Cell window")
                                                                                 .withContent(factory.newParagraph()
                                                                                                     .addNonTranslatedText("Shown from sm up to, not including, xl.")))));
    }
}
