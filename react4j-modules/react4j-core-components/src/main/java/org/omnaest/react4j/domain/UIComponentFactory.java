/*******************************************************************************
 * Copyright 2021 Danny Kunz
 * 
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You may obtain a copy
 * of the License at
 * 
 *   http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 ******************************************************************************/
package org.omnaest.react4j.domain;

import java.util.List;

import org.omnaest.react4j.component.anker.Anker;
import org.omnaest.react4j.component.ankerbutton.AnkerButton;
import org.omnaest.react4j.component.descriptionlist.DescriptionList;
import org.omnaest.react4j.component.emptystate.EmptyState;
import org.omnaest.react4j.component.form.Form;
import org.omnaest.react4j.component.listview.ListView;
import org.omnaest.react4j.component.master.MasterDetails;
import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.section.Section;
import org.omnaest.react4j.component.stattile.StatTile;
import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.component.treetable.TreeTable;

/**
 * Factory for all UI relevant {@link UIComponent}s like grids, forms, paragraphs, cards, ankers, buttons, etc.
 * 
 * @author omnaest
 */
public interface UIComponentFactory
{
    public Paragraph newParagraph();

    public Button newButton();

    public ClipboardCopyButton newClipboardCopyButton();

    public Anker newAnker();

    public AnkerButton newAnkerButton();

    public BlockQuote newBlockQuote();

    public Card newCard();

    /**
     * A page: the contained, padded, centred content column with a header (title, subtitle, actions), which is how a screen gets its structure.
     *
     * @see Page
     * @return
     */
    public Page newPage();

    /**
     * A section: one structural block of information whose boundary, padding, content gap and heading the framework draws for its level, derived from how
     * deeply sections nest.
     *
     * @see Section
     * @return
     */
    public Section newSection();

    /**
     * A stat tile: one key figure (a value) with its label, an optional caption and icon, and a tone. A row of them is the content of a section with the role SUMMARY.
     *
     * @see StatTile
     * @return
     */
    public StatTile newStatTile();

    /**
     * An empty state: what a list, a table or a section shows when there is nothing to show yet. An optional icon, a title, a text and one action.
     *
     * @see EmptyState
     * @return
     */
    public EmptyState newEmptyState();

    /**
     * A description list: the terms of a record and their descriptions, side by side from the sm breakpoint and stacked below it. The detail of a
     * master-detail view, or any "label and value" block.
     *
     * @see DescriptionList
     * @return
     */
    public DescriptionList newDescriptionList();

    public Table newTable();

    public TreeTable newTreeTable();

    public Composite newComposite();

    public GridContainer newGridContainer();

    public NavigationBar newNavigationBar();

    public Form newForm();

    public Image newImage();

    public Heading newHeading();

    public Jumbotron newJumboTron();

    public UnsortedList newUnsortedList();

    public OrderedList newOrderedList();

    public ImageIndex newImageIndex();

    public VerticalContentSwitcher newVerticalContentSwitcher();

    public ScrollbarContainer newScrollbarContainer();

    public DiagramViewer newDiagramViewer();

    public Draggable newDraggable();

    public DropTarget newDropTarget();

    public Text newText();

    @Deprecated
    public List<UIComponent<?>> newMarkdownText(String markdown);

    /**
     * Returns a {@link List} of {@link UIComponent}s based on the markdown file in the content folder. <br>
     * The suffix of the file has to be '.md' and the identifier represents the file name itself.<br>
     * <br>
     * E.g. to address the 'content/mardown_example.md' file, the identifier has to be 'markdown_example'.
     * 
     * @param identifier
     * @return
     */
    @Deprecated
    public List<UIComponent<?>> newMarkdownTextFromContent(String identifier);

    @Deprecated
    public List<Card> newMarkdownCards(String markdown);

    /**
     * Returns a {@link List} of {@link Card}s based on the markdown file in the content folder. <br>
     * The suffix of the file has to be '.md' and the identifier represents the file name itself.<br>
     * <br>
     * E.g. to address the 'content/mardown_example.md' file, the identifier has to be 'markdown_example'.
     * 
     * @see ContentService
     * @param identifier
     * @return
     */
    @Deprecated
    public List<Card> newMarkdownCardsFromContent(String identifier);

    @Deprecated
    public Card newMarkdownCard(String markdown);

    /**
     * Returns a {@link Card} based on the markdown file in the content folder. <br>
     * The suffix of the file has to be '.md' and the identifier represents the file name itself.<br>
     * <br>
     * E.g. to address the 'content/mardown_example.md' file, the identifier has to be 'markdown_example'.
     * 
     * @param identifier
     * @return
     */
    @Deprecated
    public Card newMarkdownCardFromContent(String identifier);

    public MarkdownComponentChoice newMarkdown();

    public static interface MarkdownComponentChoice
    {
        public MarkdownComponentFactory<List<UIComponent<?>>> texts();

        public MarkdownComponentFactory<List<Card>> cards();

        public MarkdownComponentFactory<Card> card();
    }

    public static interface MarkdownComponentFactory<U>
    {
        public U from(String markdown);

        public U fromContentFile(String identifier);
    }

    public LineBreak newLineBreak();

    public Toaster newToaster();

    public Icon newIcon();

    public PaddingContainer newPaddingContainer();

    public TextAlignmentContainer newTextAlignmentContainer();

    public RerenderingContainer newRerenderingContainer();

    public IntervalRerenderingContainer newIntervalRerenderingContainer();

    /**
     * A text the server can stream into the page. Requires {@code @EnableReactUIServerPush}.
     *
     * @see org.omnaest.react4j.push.ServerPush
     * @return new {@link StreamingText}
     */
    public StreamingText newStreamingText();

    /**
     * A container whose content the server can make the page re-fetch. Requires {@code @EnableReactUIServerPush}.
     *
     * @see org.omnaest.react4j.push.ServerPush
     * @return new {@link PushRerenderingContainer}
     */
    public PushRerenderingContainer newPushRerenderingContainer();

    public ProgressBar newProgressBar();

    public RatioContainer newRatioContainer();

    public IFrame newIFrame();

    public NativeHtml newNativeHtml();

    public SVGContainer newSVGContainer();

    public SizedContainer newSizedContainer();

    public MasterDetails newMasterDetails();

    public ListView newListView();

    public Badge newBadge();

    public Spinner newSpinner();

    /**
     * A block that appears only while the application is waiting for the server - see {@link PendingContent} for
     * why this cannot be expressed as a property the server sets.
     */
    public PendingContent newPendingContent();

    public Placeholder newPlaceholder();

    public Alert newAlert();

    public Breadcrumb newBreadcrumb();

    public Pagination newPagination();

    public Stack newStack();

    public Figure newFigure();

    public Tabs newTabs();

    public Accordion newAccordion();

    public Modal newModal();

    public Offcanvas newOffcanvas();

    public Tooltip newTooltip();

    public Popover newPopover();

    public Collapse newCollapse();

    public ToggleButton newToggleButton();

    public Dropdown newDropdown();

    public SplitButton newSplitButton();

    public Carousel newCarousel();
}
