package org.omnaest.react4j.service.internal.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The classification of {@link RendererFieldParityGuardTest}: every serialised property of every node class with a static HTML renderer is accounted for
 * as exactly one of
 * <ul>
 * <li>{@link Category#BOTH}: compared. A {@link RendererFieldParityCases.ParityCase} with the same key builds the component with and without the field and
 * names what the rendered output must show; the static renderer is checked here and the React renderer by the jest test over the golden file;</li>
 * <li>{@link Category#STRUCTURAL}: not a field one renderer can honour differently from the other, with the reason. The universal properties of every node
 * ({@code type}, and what {@code AbstractNode} declares) are classified once, by rule, in {@link #UNIVERSAL_REASONS}; the rest are listed one by one;</li>
 * <li>{@link Category#BASELINE}: not compared yet. The ratchet: their number is the committed constant {@link #BASELINE_COUNT}, compared for exact equality,
 * so it can only move down, by converting an entry to one of the other categories in the same change;</li>
 * <li>{@link Category#KNOWN_STATIC_DIVERGENT}: compared, and the static renderer is known not to honour the field; with the reason and the card that tracks
 * it.</li>
 * </ul>
 * {@link #problems} is a pure function so that the guard can be shown able to fail on synthetic input, apart from the real population.
 */
final class RendererFieldParityClassification
{
    enum Category
    {
        BOTH, STRUCTURAL, BASELINE, KNOWN_STATIC_DIVERGENT
    }

    /**
     * One classified key. {@code reason} is empty for BOTH (the case is its evidence), {@code card} is only set for KNOWN_STATIC_DIVERGENT.
     */
    static final class Entry
    {
        private final Category category;
        private final String   reason;
        private final String   card;

        Entry(Category category, String reason, String card)
        {
            this.category = category;
            this.reason = reason;
            this.card = card;
        }

        Category category()
        {
            return this.category;
        }

        String reason()
        {
            return this.reason;
        }

        String card()
        {
            return this.card;
        }
    }

    /**
     * The number of BASELINE entries, committed. The guard compares it for exact equality with the number of BASELINE entries in {@link #declared()}: a
     * conversion lowers both in the same change, a new field that is parked as BASELINE raises both and is visible in the diff.
     */
    static final int                 BASELINE_COUNT    = 67;

    static final String              BASELINE_REASON   = "not yet compared: no case builds this field with and without it, so the static and the React renderer are not checked against each other for it";

    /**
     * The properties of every node, classified by rule: the key is the property name, the rule applies to a property that {@code AbstractNode} declares
     * ({@code target}, {@code uiContextIds}, {@code uiContextData}) and, for {@code type}, to every property of that name. A rule that matches no key is stale.
     */
    static final Map<String, String> UNIVERSAL_REASONS = universalReasons();

    private RendererFieldParityClassification()
    {
    }

    private static Map<String, String> universalReasons()
    {
        Map<String, String> reasons = new LinkedHashMap<>();
        reasons.put("type", "the node type string both renderers dispatch on; a renderer cannot honour it differently, it selects the renderer");
        reasons.put("target", "the location the server uses to address the node for events and re-rendering; it is data for the event channel, not rendered output");
        reasons.put("uiContextIds", "the UI contexts the node belongs to, read by the client state handling, not rendered output");
        reasons.put("uiContextData", "the UI context data attached to the node, read by the client state handling, not rendered output");
        return reasons;
    }

    /**
     * @return the explicit classification, by inventory key
     */
    static Map<String, Entry> declared()
    {
        Map<String, Entry> declared = new LinkedHashMap<>();

        // BOTH: one case each in RendererFieldParityCases. Breadcrumb (container and entry), NavigationBar (entry) and every property of Card, then the
        // plan-320 S13 fields outside them.
        both(declared, "BreadcrumbNode#locator", "BreadcrumbEntryNode#text", "BreadcrumbEntryNode#link", "BreadcrumbEntryNode#linkedId",
             "BreadcrumbEntryNode#active", "BreadcrumbEntryNode#ariaLabel", "BreadcrumbEntryNode#tooltip");
        both(declared, "NavigationBarNode.Entry#text", "NavigationBarNode.Entry#link", "NavigationBarNode.Entry#linkedId", "NavigationBarNode.Entry#active",
             "NavigationBarNode.Entry#disabled", "NavigationBarNode.Entry#dropdownEntries");
        both(declared, "CardNode#featuredTitle", "CardNode#title", "CardNode#subTitle", "CardNode#locator", "CardNode#header", "CardNode#content",
             "CardNode#footer", "CardNode#image", "CardNode#adjust", "CardNode#fullHeight", "CardNode#ariaLabel");
        both(declared, "JumbotronNode#fullWidth", "UnsortedListNode#enableBulletPoints", "GridContainerNode#unlimitedColumns",
             "ScrollbarContainerNode#announcedUpdates", "TableNode.OptionsNode#size", "TableNode.OptionsNode#responsive", "AnkerNode#title");
        both(declared, "TableNode.OptionsNode#density", "TableNode.OptionsNode#hover", "TableNode.OptionsNode#striped", "TableNode.RowNode#actions", "TableNode#rowActionsLabel",
             "TableNode.RowNode#selected");
        both(declared, "StackNode#wrap", "CardNode#horizontalScroll", "HeadingNode#visualLevel");
        both(declared, "StreamingTextNode#text");
        both(declared, "PageNode#title", "PageNode#subtitle", "PageNode#width");
        both(declared, "SectionNode#title", "SectionNode#subtitle", "SectionNode#headingId", "SectionNode#level", "SectionNode#role");
        both(declared, "IconNode#icon", "IconNode#ariaLabel");
        both(declared, "TextNode#style");
        both(declared, "StatTileNode#label", "StatTileNode#value", "StatTileNode#caption", "StatTileNode#icon", "StatTileNode#tone");
        both(declared, "EmptyStateNode#icon", "EmptyStateNode#title", "EmptyStateNode#text");
        both(declared, "DescriptionListNode.ItemNode#term", "DescriptionListNode.ItemNode#description");

        // STRUCTURAL: documented as not applicable to the static render (the javadoc is the reason, not this list)
        structural(declared, "documented structural difference of the static render, not a missing field: GridContainer.Cell#withColumnSpan javadoc. The static "
                             + "render writes the cells' content one after the other without the row and column wrappers the span acts on, and a cell always has a span, "
                             + "so honouring it would change the output of every grid",
                   "GridContainerNode.CellNode#colspan");
        structural(declared, "documented structural difference of the static render, not a missing field (plan-372 K3a): GridContainer.Cell#withColumnSpan(Breakpoint, int) and "
                             + "#withHiddenBelow(Breakpoint) javadoc, and (plan-372 K3c) #withHiddenFrom(Breakpoint). They are classes of the cell's column wrapper, which the static render never writes, and the default of "
                             + "a cell is no breakpoint span, so honouring them would add wrappers around every cell of every grid. Pinned by "
                             + "GridContainerStaticRenderTest#testBreakpointSpansAndHiddenBelowDoNotChangeTheStaticOutput and GridContainerStaticRenderTest#testHiddenFromDoesNotChangeTheStaticOutput",
                   "GridContainerNode.CellNode#spans", "GridContainerNode.CellNode#hiddenBelow", "GridContainerNode.CellNode#hiddenFrom");
        structural(declared, "documented structural difference of the static render, not a missing field (plan-422 S1): GridContainer.Cell#withIdentity javadoc. The identity is the "
                             + "React key of the cell's column wrapper (and the server's Location segment, which no static output carries); the static render writes no wrapper and "
                             + "has no re-render, so nothing can be keyed. Pinned by GridContainerStaticRenderTest#testIdentityAndHiddenDoNotChangeTheStaticOutput",
                   "GridContainerNode.CellNode#identity");
        structural(declared, "documented structural difference of the static render, not a missing field (plan-422 S2): GridContainer.Cell#withHidden javadoc. It is the d-none "
                             + "class of the cell's column wrapper, which the static render never writes, and a cell is not hidden by default, so honouring it would add wrappers around "
                             + "every cell of every grid. Pinned by GridContainerStaticRenderTest#testIdentityAndHiddenDoNotChangeTheStaticOutput",
                   "GridContainerNode.CellNode#hidden");
        structural(declared, "documented structural difference of the static render, not a missing field (plan-410 L1): GridContainer.Cell#withVerticalAlignment javadoc. It is the "
                             + "align-self class of the cell's column wrapper, which the static render never writes, and a cell does not ask for one by default, so honouring it would "
                             + "add wrappers around every cell of every grid. Pinned by GridContainerStaticRenderTest#testVerticalAlignmentDoesNotChangeTheStaticOutput",
                   "GridContainerNode.CellNode#verticalAlignment");
        structural(declared, "documented structural difference of the static render, not a missing field (plan-372 K3d): Table#withStackedBelow javadoc. The reflow is chosen by "
                             + "the viewport width through window.matchMedia in the client, and a static HTML page has no media queries and no script, so the static render "
                             + "always writes the table form. Pinned by TableStaticRenderTest#testStackedBelowDoesNotChangeTheStaticOutput",
                   "TableNode.OptionsNode#stackedBelow");
        structural(declared, "documented structural difference of the static render, not a missing field (plan-372 K9 fix round 3): Table#withStackedFullWidthColumns javadoc. The column is "
                             + "full width only inside a stacked record, a form the static render never draws (see TableNode.OptionsNode#stackedBelow: a static HTML page has no media "
                             + "queries and no script, so it always writes the table form). Pinned by TableStaticRenderTest#testStackedFullWidthColumnsDoNotChangeTheStaticOutput",
                   "TableNode.OptionsNode#stackedFullWidthColumns");
        structural(declared, "documented structural difference of the static render, not a missing field: ScrollbarContainer#scrollToBottomOnUpdate javadoc. "
                             + "Scrolling is client side script and a static render is a single snapshot without script",
                   "ScrollbarContainerNode#scrollToBottomOnUpdate");
        structural(declared, "the static render has no script and no event channel, so a click handler has nothing to attach to; the Breadcrumb static href "
                             + "precedence 'link > linkedId' is the documented consequence (BreadcrumbStaticRenderTest, plan-320 S3a property 4, and the Pagination "
                             + "javadoc on the same limit)",
                   "BreadcrumbEntryNode#onClick");
        structural(declared, "ListViewNode re-declares the universal Node#target as a private field of its own; same wire value and the same meaning as "
                             + "AbstractNode#target (the location the server addresses the node by), not rendered output",
                   "ListViewNode#target");
        structural(declared, "the push address of the component (plan-363): the page-local name a server push (PushView.appendText/setText/rerender) is "
                             + "dispatched by on the client. It is an address, not rendered output, so neither renderer shows it; the static render has no push "
                             + "channel at all (StreamingText javadoc: the static HTML shows the initial text only)",
                   "StreamingTextNode#name", "PushRerenderingContainerNode#name");

        structural(declared, "the accessible names of the interactive control band and scroll region (plan-372 A2, FrameworkLabel): an interactive viewer carries them, the static "
                             + "render is a single snapshot without those controls and renders none of them (DiagramViewerNode#interactive is not applicable there either)",
                   "DiagramViewerNode#labels");

        // STRUCTURAL: child composition. The property holds child nodes only; each child is rendered by the renderer registered for its own class and is
        // covered by that class's entries. NOT covered: a renderer that dropped the whole property. Converting one of these to BOTH needs a case that nests a
        // recognisable child in it.
        structural(declared, CHILD_COMPOSITION, "AlertNode#content", "AnkerNode#elements", "BlockQuoteNode#elements", "BreadcrumbNode#entries",
                   "CompositeNode#elements", "DraggableNode#content", "DropTargetNode#content", "GridContainerNode#rows", "GridContainerNode.CellNode#content",
                   "GridContainerNode.RowNode#cells", "ImageIndexNode#entries", "JumbotronNode#content", "ListViewNode#element", "NavigationBarNode#entries",
                   "OrderedListNode#elements", "PaddingContainerNode#content", "PaginationNode#entries", "ParagraphNode#elements", "PendingContentNode#content",
                   "RatioContainerNode#content", "ScrollbarContainerNode#content", "SizedContainerNode#content", "StackNode#content", "TableNode#rows",
                   "TableNode.CellNode#content", "TableNode.RowNode#cells", "UnsortedListNode#elements", "ListViewElementNode#content",
                   "PushRerenderingContainerNode#content", "PageNode#actions", "PageNode#content", "SectionNode#actions", "SectionNode#content", "EmptyStateNode#action",
                   "DescriptionListNode#items", "DescriptionListNode.ItemNode#content");

        // STRUCTURAL: a nested object. The object itself renders nothing; its own properties are inventoried (and classified) under the nested class
        structural(declared, "nested object: the property only holds TableNode.OptionsNode, whose own properties are inventoried and classified under that class", "TableNode#options");

        // BASELINE: not compared yet, the ratchet. Convert an entry by writing its case and moving its key to BOTH, and lower BASELINE_COUNT in the same change.
        baseline(declared, "AlertNode#dismissible", "AlertNode#style", "AnkerButtonNode#link", "AnkerButtonNode#page", "AnkerButtonNode#style",
                 "AnkerButtonNode#text", "AnkerNode#link", "AnkerNode#page", "AnkerNode#text", "BadgeNode#style", "BadgeNode#text",
                 "BlockQuoteNode#footer", "BlockQuoteNode#texts", "DiagramViewerNode#height", "DiagramViewerNode#interactive",
                 "DiagramViewerNode#maxHeight", "DiagramViewerNode#svg", "DiagramViewerNode#width", "DraggableNode#dragId",
                 "DropTargetNode#dragIdFieldKey", "DropTargetNode#dropTarget", "DropTargetNode#relationFieldKey", "GridContainerNode#locator",
                 "HeadingNode#level", "HeadingNode#text", "IFrameContainerNode#allowFullScreen", "IFrameContainerNode#sourceLink",
                 "IFrameContainerNode#title", "ImageIndexNode.Entry#id", "ImageIndexNode.Entry#image", "ImageIndexNode.Entry#title",
                 "ImageNode#image", "ImageNode#name", "JumbotronNode#subTitle", "JumbotronNode#title",
                 "NativeHtmlNode#source", "OrderedListNode#startNumber", "PaddingContainerNode#horizontal", "PaddingContainerNode#vertical",
                 "PaginationItemNode#active", "PaginationItemNode#ariaLabel", "PaginationItemNode#disabled", "PaginationItemNode#label",
                 "PaginationItemNode#onClick", "ParagraphNode#bold", "ParagraphNode#id", "PendingContentNode#appearAfterMillis",
                 "PlaceholderNode#animation", "PlaceholderNode#columns", "PlaceholderNode#size", "PlaceholderNode#style", "ProgressBarNode#max",
                 "ProgressBarNode#min", "ProgressBarNode#text", "ProgressBarNode#value", "RatioContainerNode#ratio",
                 "ScrollbarContainerNode#horizontalBoxMode", "ScrollbarContainerNode#verticalBoxMode", "SizedContainerNode#height",
                 "SizedContainerNode#width", "SpinnerNode#spinnerType", "SpinnerNode#style", "StackNode#direction", "StackNode#gap",
                 "TableNode#columnTitles", "TextNode#emphasis", "TextNode#texts");
        return declared;
    }

    private static final String CHILD_COMPOSITION = "child composition: the property holds child nodes only, each rendered by the renderer registered for its own node class "
                                                    + "and covered by that class's entries; a renderer that dropped the whole property would not be seen here";

    private static void both(Map<String, Entry> declared, String... keys)
    {
        put(declared, new Entry(Category.BOTH, "", null), keys);
    }

    private static void structural(Map<String, Entry> declared, String reason, String... keys)
    {
        put(declared, new Entry(Category.STRUCTURAL, reason, null), keys);
    }

    private static void baseline(Map<String, Entry> declared, String... keys)
    {
        put(declared, new Entry(Category.BASELINE, BASELINE_REASON, null), keys);
    }

    private static void put(Map<String, Entry> declared, Entry entry, String... keys)
    {
        for (String key : keys)
        {
            if (declared.put(key, entry) != null)
            {
                throw new IllegalStateException("classified twice in the declaration: " + key);
            }
        }
    }

    static Entry structural(String reason)
    {
        return new Entry(Category.STRUCTURAL, reason, null);
    }

    static Entry baseline()
    {
        return new Entry(Category.BASELINE, BASELINE_REASON, null);
    }

    static Entry both()
    {
        return new Entry(Category.BOTH, "", null);
    }

    static Entry knownStaticDivergent(String reason, String card)
    {
        return new Entry(Category.KNOWN_STATIC_DIVERGENT, reason, card);
    }

    /**
     * The check, as a pure function of its inputs.
     *
     * @param inventoryKeys
     *            every key of the inventory
     * @param universalKeys
     *            the keys classified by rule, a subset of {@code inventoryKeys}
     * @param universalRulesWithoutAKey
     *            the universal rules that matched no key
     * @param declared
     *            the explicit classification
     * @param caseKeys
     *            the keys that have a case
     * @param committedBaselineCount
     *            the committed number of BASELINE entries
     * @return one line per violation, each naming the key; empty when the classification is complete and consistent
     */
    static List<String> problems(Set<String> inventoryKeys, Set<String> universalKeys, Set<String> universalRulesWithoutAKey, Map<String, Entry> declared, Set<String> caseKeys, int committedBaselineCount)
    {
        List<String> problems = new ArrayList<>();
        for (String key : new TreeSet<>(inventoryKeys))
        {
            boolean byRule = universalKeys.contains(key);
            boolean explicit = declared.containsKey(key);
            if (!byRule && !explicit)
            {
                problems.add("unclassified: " + key);
            }
            if (byRule && explicit)
            {
                problems.add("classified twice: " + key + " is covered by a universal rule and also has an explicit entry");
            }
        }
        for (String key : new TreeSet<>(declared.keySet()))
        {
            if (!inventoryKeys.contains(key))
            {
                problems.add("stale: " + key + " is classified but no node class with a static renderer serialises it any more");
            }
        }
        for (String rule : new TreeSet<>(universalRulesWithoutAKey))
        {
            problems.add("stale universal rule: no inventoried property matches '" + rule + "'");
        }
        int baseline = 0;
        for (Map.Entry<String, Entry> mapEntry : new java.util.TreeMap<>(declared).entrySet())
        {
            String key = mapEntry.getKey();
            Entry entry = mapEntry.getValue();
            if (entry.category() != Category.BOTH && (entry.reason() == null || entry.reason()
                                                                                     .isBlank()))
            {
                problems.add("blank reason: " + key + " is " + entry.category() + " without a reason");
            }
            if (entry.category() == Category.KNOWN_STATIC_DIVERGENT && (entry.card() == null || entry.card()
                                                                                                     .isBlank()))
            {
                problems.add("no tracking card: " + key + " is KNOWN_STATIC_DIVERGENT without a card id");
            }
            if (entry.category() == Category.BASELINE)
            {
                baseline++;
            }
            if (entry.category() == Category.BOTH && !caseKeys.contains(key))
            {
                problems.add("BOTH without a case: " + key + " is classified BOTH but no case builds it with and without the field");
            }
            if (entry.category() == Category.KNOWN_STATIC_DIVERGENT && !caseKeys.contains(key))
            {
                problems.add("KNOWN_STATIC_DIVERGENT without a case: " + key + " has no case that shows the divergence");
            }
        }
        for (String caseKey : new TreeSet<>(caseKeys))
        {
            Entry entry = declared.get(caseKey);
            if (entry == null || (entry.category() != Category.BOTH && entry.category() != Category.KNOWN_STATIC_DIVERGENT))
            {
                problems.add("case without classification: " + caseKey + " has a case but is not classified BOTH or KNOWN_STATIC_DIVERGENT");
            }
        }
        if (baseline != committedBaselineCount)
        {
            problems.add("BASELINE count: " + baseline + " keys are classified BASELINE but the committed constant BASELINE_COUNT is " + committedBaselineCount
                         + (baseline < committedBaselineCount ? " (converted entries: lower the constant in the same change)" : " (new fields parked as BASELINE: raise the constant deliberately)"));
        }
        return problems;
    }
}
