package org.omnaest.react4j.service.internal.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.omnaest.react4j.component.page.Page;
import org.omnaest.react4j.component.table.Table;
import org.omnaest.react4j.component.table.Table.TableSize;
import org.omnaest.react4j.domain.Icon.StandardIcon;
import org.omnaest.react4j.domain.support.UIComponentFactoryFunction;

/**
 * The BOTH cases of {@link RendererFieldParityGuardTest}: for one inventory key, a component built through the real builder API WITH the field and the same
 * component WITHOUT it, and what must be visible in the rendered output of the one and not of the other.
 * <p>
 * What must be visible is either a CSS selector or a text literal, exactly one of them:
 * <ul>
 * <li>a <b>selector</b> must match the output of the variant with the field and must NOT match the output of the variant without it. The grammar is
 * deliberately small (tag, class, id, attribute presence or equality, {@code :not(.class)}, descendant and child combinators), see
 * {@link #SELECTOR_GRAMMAR}, so that jsoup on the Java side and {@code querySelector} in the browser agree on the answer;</li>
 * <li>a <b>text</b> literal must occur in the text content of the output with the field and not without it. It exists for the properties whose rendering is
 * element content, which no tag, class or attribute selector can address (the text of an entry).</li>
 * </ul>
 * All sentinel values are alphanumeric, because the static output is HTML escaped and a sentinel with a special character would then be matched against
 * something else than it was built from.
 *
 * @see RendererFieldParityGuardTest
 */
final class RendererFieldParityCases
{
    /**
     * The only selectors a case may use: compounds of a tag name or {@code *}, classes, an id, attribute presence {@code [name]} or equality
     * {@code [name="value"]} and {@code :not(.class)}, joined by a blank (descendant) or {@code >} (child).
     */
    static final Pattern SELECTOR_GRAMMAR = Pattern.compile("(?:" + compound() + ")(?:(?:\\s*>\\s*|\\s+)(?:" + compound() + "))*");

    private static String compound()
    {
        String part = "(?:\\.[A-Za-z0-9_-]+|#[A-Za-z0-9_-]+|\\[[A-Za-z-]+(?:=\"[A-Za-z0-9_#-]*\")?\\]|:not\\(\\.[A-Za-z0-9_-]+\\))";
        return "(?:(?:[A-Za-z][A-Za-z0-9]*|\\*)" + part + "*|" + part + "+)";
    }

    private RendererFieldParityCases()
    {
    }

    /**
     * One case.
     */
    static final class ParityCase
    {
        private final String                     key;
        private final String                     selector;
        private final String                     text;
        private final UIComponentFactoryFunction with;
        private final UIComponentFactoryFunction without;

        ParityCase(String key, String selector, String text, UIComponentFactoryFunction with, UIComponentFactoryFunction without)
        {
            this.key = key;
            this.selector = selector;
            this.text = text;
            this.with = with;
            this.without = without;
        }

        String key()
        {
            return this.key;
        }

        /**
         * @return the selector, or {@code null} for a case that checks a text literal
         */
        String selector()
        {
            return this.selector;
        }

        /**
         * @return the text literal, or {@code null} for a case that checks a selector
         */
        String text()
        {
            return this.text;
        }

        UIComponentFactoryFunction with()
        {
            return this.with;
        }

        UIComponentFactoryFunction without()
        {
            return this.without;
        }
    }

    static List<ParityCase> all()
    {
        List<ParityCase> cases = new ArrayList<>();

        // --- Breadcrumb: the container and the entry
        cases.add(selector("BreadcrumbNode#locator", "nav[id=\"zqcrumbloc\"]", //
                           factory -> factory.newBreadcrumb()
                                             .withLinkLocator("zqcrumbloc")
                                             .addEntry(entry -> entry.withText("zqentry")),
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry"))));
        cases.add(text("BreadcrumbEntryNode#text", "zqcrumbtext", //
                       factory -> factory.newBreadcrumb()
                                         .addEntry(entry -> entry.withText("zqcrumbtext")
                                                                 .withLink("zqcrumblink")),
                       factory -> factory.newBreadcrumb()
                                         .addEntry(entry -> entry.withLink("zqcrumblink"))));
        cases.add(selector("BreadcrumbEntryNode#link", "a[href=\"zqcrumblink\"]", //
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withLink("zqcrumblink")),
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry"))));
        cases.add(selector("BreadcrumbEntryNode#linkedId", "a[href=\"#zqcrumbanchor\"]", //
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withLinkedLocator("zqcrumbanchor")),
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry"))));
        cases.add(selector("BreadcrumbEntryNode#active", "li.active", //
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withActiveState(true)),
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry"))));

        cases.add(selector("BreadcrumbEntryNode#ariaLabel", "a[aria-label=\"zqcrumbaria\"]", //
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withLink("zqcrumblink")
                                                                     .withAriaLabel("zqcrumbaria")),
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withLink("zqcrumblink"))));
        cases.add(selector("BreadcrumbEntryNode#tooltip", "a[title=\"zqcrumbtip\"]", //
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withLink("zqcrumblink")
                                                                     .withTooltip("zqcrumbtip")),
                           factory -> factory.newBreadcrumb()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withLink("zqcrumblink"))));
        // --- NavigationBar: the entry
        cases.add(text("NavigationBarNode.Entry#text", "zqnavtext", //
                       factory -> factory.newNavigationBar()
                                         .addEntry(entry -> entry.withText("zqnavtext")
                                                                 .withLink("zqnavlink")),
                       factory -> factory.newNavigationBar()
                                         .addEntry(entry -> entry.withLink("zqnavlink"))));
        cases.add(selector("NavigationBarNode.Entry#link", "a[href=\"zqnavlink\"]", //
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withLink("zqnavlink")),
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqentry"))));
        cases.add(selector("NavigationBarNode.Entry#linkedId", "a[href=\"#zqnavanchor\"]", //
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withLinkedLocator("zqnavanchor")),
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqentry"))));
        cases.add(selector("NavigationBarNode.Entry#active", "a.nav-link.active", //
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withActiveState(true)),
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqentry"))));
        cases.add(selector("NavigationBarNode.Entry#disabled", "a.nav-link.disabled", //
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqentry")
                                                                     .withDisabledState(true)),
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqentry"))));
        cases.add(selector("NavigationBarNode.Entry#dropdownEntries", "li.dropdown", //
                           factory -> factory.newNavigationBar()
                                             .addDropdown(dropdown -> dropdown.withText("zqdropdown")
                                                                              .addEntry(entry -> entry.withText("zqitem")
                                                                                                      .withLink("zqitemlink"))),
                           factory -> factory.newNavigationBar()
                                             .addEntry(entry -> entry.withText("zqdropdown")
                                                                     .withLink("zqitemlink"))));

        // --- Card: every property
        cases.add(selector("CardNode#featuredTitle", "div.card-title.h5", //
                           factory -> factory.newCard()
                                             .withTitle("zqfeatured")
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#title", "h4.card-title", //
                           factory -> factory.newCard()
                                             .withImage(image -> image.withName("zqalt")
                                                                      .withImage("zqpic.png"))
                                             .withTitle("zqtitle")
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withImage(image -> image.withName("zqalt")
                                                                      .withImage("zqpic.png"))
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#subTitle", "h6.card-subtitle", //
                           factory -> factory.newCard()
                                             .withSubTitle("zqsub")
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#locator", "div.card[id=\"zqcardloc\"]", //
                           factory -> factory.newCard()
                                             .withLinkLocator("zqcardloc")
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#header", "div.card-header a[href=\"zqcardheader\"]", //
                           factory -> factory.newCard()
                                             .withHeader(factory.newAnker()
                                                                .withLink("zqcardheader")
                                                                .withText("zqhead"))
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#content", "div.card-inner-body a[href=\"zqcardcontent\"]", //
                           factory -> factory.newCard()
                                             .withContent(factory.newAnker()
                                                                 .withLink("zqcardcontent")
                                                                 .withText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#footer", "div.card-footer a[href=\"zqcardfooter\"]", //
                           factory -> factory.newCard()
                                             .withFooter(factory.newAnker()
                                                                .withLink("zqcardfooter")
                                                                .withText("zqfoot"))
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#image", "img.card-img-top", //
                           factory -> factory.newCard()
                                             .withImage(image -> image.withName("zqalt")
                                                                      .withImage("zqpic.png"))
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#adjust", "div.card-inner-body.width-max-content", //
                           factory -> factory.newCard()
                                             .withAdjustment(true)
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#fullHeight", "div.card.h-100", //
                           factory -> factory.newCard()
                                             .withFullHeight(true)
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));
        cases.add(selector("CardNode#ariaLabel", "div.card[aria-label=\"zqcardlabel\"]", //
                           factory -> factory.newCard()
                                             .withAriaLabel("zqcardlabel")
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));

        // --- plan-410 L1: the two container options honoured by both renderers (the third, the cell alignment, is STRUCTURAL)
        cases.add(selector("StackNode#wrap", "div.flex-wrap", //
                           factory -> factory.newStack()
                                             .withDirection(org.omnaest.react4j.domain.Stack.Direction.HORIZONTAL)
                                             .withWrap(true)
                                             .withContent(factory.newText()
                                                                 .addText("zqstackbody")),
                           factory -> factory.newStack()
                                             .withDirection(org.omnaest.react4j.domain.Stack.Direction.HORIZONTAL)
                                             .withContent(factory.newText()
                                                                 .addText("zqstackbody"))));
        cases.add(selector("CardNode#horizontalScroll", "div.card.react4j-card-no-hscroll", //
                           factory -> factory.newCard()
                                             .withHorizontalScroll(false)
                                             .withContent(factory.newText()
                                                                 .addText("zqbody")),
                           factory -> factory.newCard()
                                             .withContent(factory.newText()
                                                                 .addText("zqbody"))));

        // --- plan-410 L2: the visual level of a heading, honoured by both renderers (the scrollable menu of a Dropdown has no static renderer, so no case)
        cases.add(selector("HeadingNode#visualLevel", "h1.h4", //
                           factory -> factory.newHeading()
                                             .withText("zqheading")
                                             .withLevel(1)
                                             .withVisualLevel(org.omnaest.react4j.domain.Heading.Level.H4),
                           factory -> factory.newHeading()
                                             .withText("zqheading")
                                             .withLevel(1)));
        // --- plan-363: the initial text of a StreamingText (the rendering application enables server push)
        cases.add(text("StreamingTextNode#text", "zqstreamtext", //
                       factory -> factory.newStreamingText()
                                         .withName("zqreply")
                                         .withText("zqstreamtext"),
                       factory -> factory.newStreamingText()
                                         .withName("zqreply")));

        // --- plan-372 B1: Page. Without a title there is no heading element at all, without a subtitle no subtitle paragraph, and the unset width is the
        // default, so the narrow class shows only when the width was set
        cases.add(selector("PageNode#title", "h1.react4j-page-title", //
                           factory -> factory.newPage()
                                             .withTitle("zqpagetitle")
                                             .addContent(factory.newText()
                                                                .addText("zqbody")),
                           factory -> factory.newPage()
                                             .addContent(factory.newText()
                                                                .addText("zqbody"))));
        cases.add(selector("PageNode#subtitle", "p.react4j-page-subtitle", //
                           factory -> factory.newPage()
                                             .withTitle("zqpagetitle")
                                             .withSubtitle("zqpagesubtitle")
                                             .addContent(factory.newText()
                                                                .addText("zqbody")),
                           factory -> factory.newPage()
                                             .withTitle("zqpagetitle")
                                             .addContent(factory.newText()
                                                                .addText("zqbody"))));
        cases.add(selector("PageNode#width", ".react4j-page-width-narrow", //
                           factory -> factory.newPage()
                                             .withWidth(Page.Width.NARROW)
                                             .addContent(factory.newText()
                                                                .addText("zqbody")),
                           factory -> factory.newPage()
                                             .addContent(factory.newText()
                                                                .addText("zqbody"))));

        // --- plan-372 K10a: Section. Without a title there is no heading element and no aria-labelledby, without a subtitle no subtitle paragraph, and the
        // level is the derived one: a section inside a section is level 2 on both renderers
        cases.add(selector("SectionNode#title", "h2.react4j-section-title", //
                           factory -> factory.newSection()
                                             .withTitle("zqsectiontitle")
                                             .addContent(factory.newText()
                                                                .addText("zqbody")),
                           factory -> factory.newSection()
                                             .addContent(factory.newText()
                                                                .addText("zqbody"))));
        cases.add(selector("SectionNode#subtitle", "p.react4j-section-subtitle", //
                           factory -> factory.newSection()
                                             .withTitle("zqsectiontitle")
                                             .withSubtitle("zqsectionsubtitle")
                                             .addContent(factory.newText()
                                                                .addText("zqbody")),
                           factory -> factory.newSection()
                                             .withTitle("zqsectiontitle")
                                             .addContent(factory.newText()
                                                                .addText("zqbody"))));
        cases.add(selector("SectionNode#headingId", "section[aria-labelledby]", //
                           factory -> factory.newSection()
                                             .withTitle("zqsectiontitle"),
                           factory -> factory.newSection()));
        // the level selects the look on both renderers: three deep is the detail group (a div with role="group" and a start rule), where one deep is a card
        cases.add(selector("SectionNode#level", "div.border-start[role=\"group\"][data-level=\"3\"]", //
                           factory -> factory.newSection()
                                             .addSection(panel -> panel.addSection(group -> group.addContent(factory.newText()
                                                                                                                    .addText("zqbody")))),
                           factory -> factory.newSection()
                                             .addContent(factory.newText()
                                                                .addText("zqbody"))));
        // plan-372 K10c: the role selects the look on both renderers (a warning is an alert, and marks its root), where a section without a role is a card
        cases.add(selector("SectionNode#role", "[data-role=\"warning\"].alert-warning", //
                           factory -> factory.newSection()
                                             .withRole(org.omnaest.react4j.component.section.Section.Role.WARNING)
                                             .withTitle("zqsectiontitle")
                                             .addContent(factory.newText()
                                                                .addText("zqbody")),
                           factory -> factory.newSection()
                                             .withTitle("zqsectiontitle")
                                             .addContent(factory.newText()
                                                                .addText("zqbody"))));
        // --- plan-372 K6: Icon. Without an icon neither renderer writes an element, and a decorative icon carries no accessible name
        cases.add(selector("IconNode#icon", "i.fa-dna", //
                           factory -> factory.newIcon()
                                             .from(StandardIcon.DNA),
                           factory -> factory.newIcon()));
        cases.add(selector("IconNode#ariaLabel", "i[aria-label=\"zqiconlabel\"]", //
                           factory -> factory.newIcon()
                                             .from(StandardIcon.DNA)
                                             .withAriaLabel("zqiconlabel"),
                           factory -> factory.newIcon()
                                             .from(StandardIcon.DNA)));

        // --- plan-372 K1: Text.Style LEAD (the case that needs the hook class beside Bootstrap's lead) and the five fields of StatTile
        cases.add(selector("TextNode#style", "span.lead.react4j-text-lead", //
                           factory -> factory.newText()
                                             .addText("zqtext")
                                             .withStyle(org.omnaest.react4j.domain.Text.Style.LEAD),
                           factory -> factory.newText()
                                             .addText("zqtext")));
        cases.add(selector("StatTileNode#label", "p.react4j-stat-tile-label", //
                           factory -> factory.newStatTile()
                                             .withLabel("zqlabel")
                                             .withValue("zqvalue"),
                           factory -> factory.newStatTile()
                                             .withValue("zqvalue")));
        cases.add(selector("StatTileNode#value", "p.react4j-stat-tile-value", //
                           factory -> factory.newStatTile()
                                             .withLabel("zqlabel")
                                             .withValue("zqvalue"),
                           factory -> factory.newStatTile()
                                             .withLabel("zqlabel")));
        cases.add(selector("StatTileNode#caption", "p.react4j-stat-tile-caption", //
                           factory -> factory.newStatTile()
                                             .withValue("zqvalue")
                                             .withCaption("zqcaption"),
                           factory -> factory.newStatTile()
                                             .withValue("zqvalue")));
        cases.add(selector("StatTileNode#icon", "i.fa-arrow-up[aria-hidden=\"true\"]", //
                           factory -> factory.newStatTile()
                                             .withValue("zqvalue")
                                             .withIcon(StandardIcon.TREND_UP),
                           factory -> factory.newStatTile()
                                             .withValue("zqvalue")));
        cases.add(selector("StatTileNode#tone", "p.react4j-stat-tile-caption.text-danger-emphasis", //
                           factory -> factory.newStatTile()
                                             .withValue("zqvalue")
                                             .withCaption("zqcaption")
                                             .withTone(org.omnaest.react4j.component.stattile.StatTile.Tone.DANGER),
                           factory -> factory.newStatTile()
                                             .withValue("zqvalue")
                                             .withCaption("zqcaption")));

        // --- plan-372 K5: the three own fields of EmptyState (the action is STRUCTURAL: it holds a child node)
        cases.add(selector("EmptyStateNode#icon", "span.react4j-empty-state-icon i.fa-plus[aria-hidden=\"true\"]", //
                           factory -> factory.newEmptyState()
                                             .withTitle("zqtitle")
                                             .withIcon(StandardIcon.ADD),
                           factory -> factory.newEmptyState()
                                             .withTitle("zqtitle")));
        cases.add(selector("EmptyStateNode#title", "p.react4j-empty-state-title", //
                           factory -> factory.newEmptyState()
                                             .withText("zqtext")
                                             .withTitle("zqtitle"),
                           factory -> factory.newEmptyState()
                                             .withText("zqtext")));
        cases.add(selector("EmptyStateNode#text", "p.react4j-empty-state-text.text-body-secondary", //
                           factory -> factory.newEmptyState()
                                             .withTitle("zqtitle")
                                             .withText("zqtext"),
                           factory -> factory.newEmptyState()
                                             .withTitle("zqtitle")));

        // --- plan-372 K3b: the two text fields of an item of DescriptionList (the component of an item is STRUCTURAL: it holds a child node)
        cases.add(text("DescriptionListNode.ItemNode#term", "zqterm", //
                       factory -> factory.newDescriptionList()
                                         .addItem("zqterm", "zqdescription"),
                       factory -> factory.newDescriptionList()));
        cases.add(text("DescriptionListNode.ItemNode#description", "zqdescription", //
                       factory -> factory.newDescriptionList()
                                         .addItem("zqterm", "zqdescription"),
                       factory -> factory.newDescriptionList()
                                         .addItem("zqterm", (String) null)));

        // --- the plan-320 S13 fields outside those three components
        cases.add(selector("JumbotronNode#fullWidth", "div.jumbotron-fluid", //
                           factory -> factory.newJumboTron()
                                             .withTitle("zqtitle")
                                             .withFullWidth(true),
                           factory -> factory.newJumboTron()
                                             .withTitle("zqtitle")));
        cases.add(selector("UnsortedListNode#enableBulletPoints", "ul:not(.list-unstyled)", //
                           factory -> factory.newUnsortedList()
                                             .addText("zqone")
                                             .enableBulletPoints(true),
                           factory -> factory.newUnsortedList()
                                             .addText("zqone")));
        cases.add(selector("GridContainerNode#unlimitedColumns", "div.unlimited-columns", //
                           factory -> factory.newGridContainer()
                                             .withUnlimitedColumns()
                                             .addRowContent(factory.newText()
                                                                   .addText("zqcell")),
                           factory -> factory.newGridContainer()
                                             .addRowContent(factory.newText()
                                                                   .addText("zqcell"))));
        cases.add(selector("ScrollbarContainerNode#announcedUpdates", "div[role=\"log\"]", //
                           factory -> factory.newScrollbarContainer()
                                             .withAnnouncedUpdates(true)
                                             .withContent(factory.newText()
                                                                 .addText("zqscroll")),
                           factory -> factory.newScrollbarContainer()
                                             .withContent(factory.newText()
                                                                 .addText("zqscroll"))));
        cases.add(selector("TableNode.OptionsNode#size", "div.table-responsive-sm", //
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))
                                             .withSize(TableSize.SMALL),
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))));
        cases.add(selector("TableNode.OptionsNode#responsive", "div.table-responsive-sm", //
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))
                                             .withSize(TableSize.SMALL)
                                             .withResponsiveness(true),
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))
                                             .withSize(TableSize.SMALL)
                                             .withDisabledResponsiveness()));
        // --- plan-372 K2: the options of Table and the row action menu (the static render shows the toggle cell, without the menu)
        cases.add(selector("TableNode.OptionsNode#density", "table.table-sm", //
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))
                                             .withDensity(Table.Density.COMPACT),
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))));
        cases.add(selector("TableNode.OptionsNode#hover", "table.table-hover", //
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))
                                             .withHover(true),
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))));
        cases.add(selector("TableNode.OptionsNode#striped", "table.table-striped", //
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))
                                             .withStriped(true),
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))));
        cases.add(selector("TableNode.RowNode#actions", "td.text-end button.btn-outline-secondary.btn-sm", //
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRow(row -> row.addCellContent(f -> f.newText()
                                                                                     .addText("zqcell"))
                                                               .withActions("zqactions", menu -> menu.addItem(item -> item.withText("zqedit")))),
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))));
        cases.add(selector("TableNode.RowNode#selected", "tr.table-active", //
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRow(row -> row.withSelected(true)
                                                               .addCellContent(f -> f.newText()
                                                                                     .addText("zqcell"))),
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))));
        cases.add(selector("TableNode#rowActionsLabel", "th > span.visually-hidden", //
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRow(row -> row.addCellContent(f -> f.newText()
                                                                                     .addText("zqcell"))
                                                               .withActions("zqactions", menu -> menu.addItem(item -> item.withText("zqedit")))),
                           factory -> factory.newTable()
                                             .withColumnTitles("zqcolumn")
                                             .addRowTextContent(List.of("zqcell"))));
        cases.add(selector("AnkerNode#title", "a[title=\"zqankertitle\"]", //
                           factory -> factory.newAnker()
                                             .withLink("zqanker")
                                             .withText("zqlabel")
                                             .withTitle("zqankertitle"),
                           factory -> factory.newAnker()
                                             .withLink("zqanker")
                                             .withText("zqlabel")));
        return cases;
    }

    private static ParityCase selector(String key, String selector, UIComponentFactoryFunction with, UIComponentFactoryFunction without)
    {
        return new ParityCase(key, selector, null, with, without);
    }

    private static ParityCase text(String key, String text, UIComponentFactoryFunction with, UIComponentFactoryFunction without)
    {
        return new ParityCase(key, null, text, with, without);
    }
}
