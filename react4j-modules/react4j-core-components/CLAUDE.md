# react4j-core-components

The component and form model of React4J (`org.omnaest.react4j.component`): `Form` and its field elements,
the `UploadChannel`/`UploadContent`/`UploadReceipt` upload extension point, and the node types
(`org.omnaest.react4j.component.form.internal.renderer.node`) serialized to the client.

## Build

```cmd
mvn clean install
```

## The upload extension point

`UploadChannel` is the pluggable sink an application implements to receive an uploaded file; ships with
`ByteArrayChannel` (in memory) and `FileChannel` (streamed to a server-controlled path). Neither the
`UploadChannel` interface nor `UploadContent` know anything about which HTTP transport delivered the bytes -
that is `react4j-core`'s (`FileUploadController`'s) concern, not this module's.

### `Form.FileUploadFormElement#withUnbufferedTransport()`

Opt-in per upload element. See `react4j-core`'s `CLAUDE.md` for the full mechanism and the finding that
motivated it (the default multipart transport writes a plaintext temporary file per part, via the servlet
container, before any `UploadChannel` ever runs). What lives in *this* module:

- `Form.FileUploadFormElement#withUnbufferedTransport()` - the builder method. Default is `false`; calling it
  is the only way an element's behaviour changes.
- `FormFileUploadNode#isUnbufferedTransport()` - the rendered flag the client branches on to decide which
  request shape to send. `FormFileUploadNode#getUploadUrl()` already reflects the choice too
  (`ui/upload` vs `ui/upload/raw`), computed in `FileUploadFormElementImpl#renderNode`.

Both are additive fields with a default that reproduces today's behaviour exactly, so no existing consumer's
rendered node - or wire contract - changes by not calling the new method.

## Standing policy: additive public API on a published React4J component (plan-261 Cliff C5)

Generalises the reasoning above into a four-part admissibility test, so the same question is not
re-litigated per card. A new method on a published React4J component interface is **admissible without a
design cliff** when all four hold:

1. **Purely additive** - no existing method's signature or semantics change.
2. **Behaviour-preserving default**, in two limbs that are deliberately *not* the same claim. For a
   consumer that never calls the new method:
   - **(2a) the rendered OUTPUT is byte-for-byte identical, on *every* renderer the component registers.**
     This is the limb that bites and the limb that is mechanically assertable. The "on every renderer"
     clause is what catches a field added to one renderer and left out of a second - a component with more
     than one render surface (a client `.tsx` **and** a `NodeRenderType.HTML` static renderer) must have the
     new field reach both, or the default case is unpinned on the one left out.
   - **(2b) the serialized NODE may gain a field, provided its default is one every renderer already
     ignores.** It need not be byte-identical, and requiring that would be wrong here.

   **Corrected 2026-09-26, during the very slice that introduced this policy - recorded rather than quietly
   fixed, because the error was in the criterion and not in the code it judged.** This criterion first read
   "the rendered **node** is byte-for-byte identical", full stop. That is violated by
   `Modal.withFullscreen(boolean)` itself: `ModalNode.fullscreen` is a primitive `boolean` `@JsonProperty`
   alongside `visible` and `centered`, so it is *always* serialized and **every** `MODAL` node in every
   React4J application's `/ui` JSON now carries `"fullscreen":false`. As originally worded the criterion
   would have rejected the conventional shape and pushed the next author toward a boxed `Boolean` or an
   optional field purely to satisfy a sentence - inconsistent with every sibling field on the same node, and
   for no behavioural gain, since a client that does not read the field cannot be affected by it. Note that
   the two fields this policy shipped with are legitimately *different* on this point and both are correct:
   `DiagramViewerNode.height` is a `String` that stays absent when unset (so its node genuinely is
   byte-identical), while `ModalNode.fullscreen` follows `centered`'s primitive-boolean convention (so its
   node is not). Splitting the criterion is what makes both readable as conformant.
3. **No partial vocabulary widening** - no new enum member whose token mapping is non-total (cf.
   `Modal.Size.toBootstrapToken()`, which would have to return `null` for a hypothetical `FULLSCREEN`
   member).
4. **No foreign vocabulary exported as API** - no raw CSS class / Bootstrap token escape hatch.

Failing any one makes it a cliff requiring an option evaluation (R15) before proceeding.

**Worked applications** (all four hold, no cliff needed):

- `Form.FileUploadFormElement#withUnbufferedTransport()` - see above.
- `Modal.withFullscreen(boolean)` - additive; the node gains an always-serialized `"fullscreen":false`
  (criterion 2b, following `centered`'s primitive-boolean convention) while the rendered output is unchanged
  because `Modal.tsx` passes `undefined` rather than `false` to react-bootstrap, so no class is emitted
  (criterion 2a). `Modal` registers no `NodeRenderType.HTML` renderer at all
  (`ModalImpl.manageNodeRenderers` has an empty body), so 2a has only one render surface to satisfy here.
  Independent of `Modal.Size`, so criterion 3 is untouched.
- `DiagramViewer.withHeight(String)` - additive; default (unset/`null`) reproduces today's
  `DiagramViewerNode` exactly, and criterion 2's "on every renderer" clause is exactly what is doing real
  work here: `DiagramViewerImpl` registers **two** render surfaces (the client component and a
  `NodeRenderType.HTML` renderer emitting `width`/`max-height` inline), so the new field had to reach both,
  and the HTML renderer must omit the `height:` declaration entirely when unset rather than emit an empty
  or null one.
- `Breadcrumb.BreadcrumbEntry#onClick(EventHandler)` / `Breadcrumb.withLinkLocator(String)` (card `ad16d6a9`,
  plan-262 S1) - shipped. `onClick` lives on `BreadcrumbEntry`, not on `Breadcrumb` itself (C3): a trail needs
  one handler per entry, so `BreadcrumbEntry` was promoted out of `BreadcrumbImpl` into its own
  `BreadcrumbEntryImpl` (`extends AbstractUIComponent<BreadcrumbEntry>`, own `Location`/`Target`, own
  `manageEventHandler`), mirroring `PaginationItem`/`PaginationItemImpl` exactly (C1) - forced, not chosen:
  `AbstractUIComponent<UIC>` is bounded `UIC extends UIComponent<?>`, so a bare `BreadcrumbEntry` interface
  could not be the type argument. Criterion 2a's "on every renderer" clause bit exactly as flagged:
  `BreadcrumbImpl` registers both a `NodeRenderType.HTML` renderer and the client `.tsx`, so `withLinkLocator`
  had to reach both (the HTML renderer emits the locator as the `<nav>`'s `id` attribute, omitted entirely
  when unset - the `DiagramViewer.height` shape) while `onClick` deliberately reaches the interactive client
  renderer only, written down on the method's own javadoc: a `NodeRenderType.HTML` static render has no
  channel back to `POST /ui/event`. `BreadcrumbStaticRenderTest`'s pre-existing assertions pass unchanged
  (verified: temporarily emitting the `id` attribute unconditionally turned the test RED naming the attribute,
  reverting restored GREEN), which is the criterion-2a evidence for this application.

- `Text.withStyle(Text.Style)` with `enum Style { MUTED }` (card `4eee2913`, plan-283 S1) - shipped (Java side; the client `Text.tsx`
  is plan-283 S2). Additive. Criterion 2b: `TextNode` gains a nullable `style` field, `null` when unset and the enum name (`"MUTED"`)
  when set - the enum name verbatim because the client compares it exactly. Criterion 2a: `TextImpl` registers ONE render surface here, the
  `NodeRenderType.HTML` renderer, and it is byte-identical for an unstyled text (pinned BEFORE the change by
  `TextStaticRenderTest.testUnstyledText...`, which compares the complete output); a styled text wraps the same escaped texts in exactly one
  `<span class="...">`. Criterion 3: the one enum member maps totally through the single method `Style.toCssClass()` (`MUTED` -> Bootstrap
  5.3's `text-body-secondary`, a colour utility defined in all three served sheets: modern, stock and Tabler), and
  `TextStyleThemeClassSheetGuardTest` in `react4j-core` fails if a member's class sets no colour in any of them, so a new member cannot be
  a silent no-op on one preset. Criterion 4: no consumer-chosen class; the vocabulary is React4J's own and the mapping is the enum's.
  `withStyle(null)` stores `null` like every sibling `withStyle` and means "unset". Before this method `Text` rendered no element on the
  client and so offered no hook for a muted look (the plan-282 K4 accepted deviation).
- `OrderedList` / `UIComponentFactory#newOrderedList()` (card `d4269b7a`, plan-283 S1) - a new component beside `UnsortedList`, so
  criterion 1 holds trivially (a new type and one new factory method, no existing method or output touched) and criterion 2 has no prior
  output to preserve. Node `ORDEREDLIST` (`{"type":"ORDEREDLIST","elements":[...],"startNumber":N}`, `OrderedListNode` has the no-arg
  constructor and non-empty type `NodeRendererRegistrationKeyGuardTest` demands); HTML renderer `<ol>` with `start="N"` only for N != 1
  (default 1, `withStartNumber(int)` validates nothing: HTML accepts any integer). It exists because `react4j-core`'s
  `MarkdownServiceImpl` dropped a markdown ordered list silently; see that module's "Known defect classes".
- `Text.withEmphasis(Text.Emphasis...)` with `enum Emphasis { BOLD, ITALIC, STRIKETHROUGH }` (card `79ce393f`, plan-284 S2; the client
  `Text.tsx` is plan-284 S3) - additive and cumulative (idempotent per member, `null` ignored). Criterion 2b: `TextNode` gains a nullable
  `emphasis` list, `null` when unset (exactly like `style`) and otherwise the member names in enum order whatever the order of the calls.
  Criterion 2a: `TextImpl` registers ONE render surface, the `NodeRenderType.HTML` renderer, and it is byte-identical for a text without
  emphasis (pinned BEFORE the change by `TextStaticRenderTest.testUnstyledText...`); with emphasis it wraps the same escaped texts in
  `<strong>` / `<em>` / `<del>`, the first enum member outermost, inside the `Style` span when both are set. Criterion 3: the three members map
  totally through `Emphasis.toElementName()`. The mapping is to SEMANTIC ELEMENTS, not to classes, so unlike `Style.toCssClass()` it needs no
  per-stylesheet guard: every sheet's reboot styles `strong`/`em`/`del`. Criterion 4: no consumer-chosen markup. It exists because
  `react4j-core`'s `MarkdownServiceImpl` parsed bold/italic/strikethrough and then dropped them (bold was mapped to a paragraph-wide class that no
  served sheet defines).
- `BlockQuote.addComponent(UIComponent)` / `addComponents(List)` and **the footer element only when a footer was set** (card `79ce393f`,
  plan-284 S2). The children are what lets a quote hold paragraphs with links and emphasis, lists and nested quotes; `BlockQuoteImpl` returns
  them from `getSubComponents` like `ParagraphImpl`/`CompositeImpl`, so traversals (event registration) reach them. Criterion 2b: `BlockQuoteNode`
  gains a nullable `elements`, `null` when no component was added. Criterion 2a: with texts and a footer and no children the HTML render is
  byte-identical (pinned BEFORE the change by `BlockQuoteStaticRenderTest.testQuoteWithTextsAndAFooterRendersAsItAlwaysDid`, compared with the
  line endings normalised because the template is checked in with LF); children render after the texts and before the footer.
  **A deliberate defect fix, recorded as such: the footer is omitted when none was set.** Before, the footer element was always emitted and
  Bootstrap's `.blockquote-footer::before` printed a lone em dash for an empty one. `BlockQuoteNode.footer` is now `null` (it used to be an empty
  `I18nTextValue`, because `LocalizedTextResolverService` turns a null text into an empty one) and the template emits the element only when the
  `footer` key is present. Both known callers (IMBSApplication's `SubHeaderComponent`, MockUI) set a footer, so neither changes; an unknown
  caller without a footer loses the stray dash. A client that dereferences `footer` unconditionally must be updated first (plan-284 S3).
- `Anker.addComponent(UIComponent)` / `addComponents(List)` (card `698a6daa`, plan-286 S1; the client `Anker.tsx` is plan-286 S2) - a formatted
  label, built exactly like `BlockQuote`'s children (cliff C1 = A1, option-evaluated in plan-286 section 2.2: it is the only option that is purely
  additive, follows the precedent, and lets the markdown mapper route a link label through its ONE dispatch). Criterion 2b: `AnkerNode` gains a
  nullable `elements`, `null` when no component was added. Criterion 2a: `AnkerRenderer` registers ONE render surface (the HTML renderer plus the
  client `.tsx`), and the HTML of an anker without children is byte-identical (pinned BEFORE the change by `AnkerStaticRenderTest` in
  `react4j-core`, `AnkerHtmlRenderTest` and `AnkerImplTest` here); the label is the text followed by each rendered child, no added whitespace.
  Children are located with `ChildLocationSupport.indexedChildLocation` in `render` and `getSubComponents` alike (that helper became `public` for
  it: `Anker` lives in another package than the other containers), a `null` list or member is ignored, and `asTemplateProvider` copies the list (the
  anker's text builder is shared with the template, the children must not be). Criterion 3: no enum. Criterion 4: no CSS vocabulary. **Caller
  obligation, written on the method: phrasing content only; never nest a link or button in an anchor** (React4J does not check it; CommonMark cannot
  produce one).
- **Accepted deviation from criterion 2a, user decision 2026-10-06 (card `ee0e2d09`): `Paragraph.withBoldStyle()` now renders bold in the static
  HTML.** `paragraph.html` honours the flag as `<p class="fw-bold">`, where it used to ignore it (and the client emitted the Bootstrap 4 class
  `font-weight-bold`, defined in none of the three served sheets, so the flag was visible nowhere). A paragraph that is not bold is byte-identical
  (pinned BEFORE the change by `ParagraphStaticRenderTest` in `react4j-core`); a caller of `withBoldStyle()` gets what it asked for for the first
  time. The workspace's one app caller is MarkdownServer (`MarkdownDocumentRenderer`, which bolds a whole paragraph for any bold run - finding
  card `3fe56d1c`).
- **Accepted deviation from criterion 2a, user decision 2026-10-19 (card `5f4d3f62`, plan-320 S16): the static HTML `Card` now places its
  title and locator as `Card.tsx` does.** Old default output: every card got `<h5 id="LOCATOR" className="card-header">TITLE</h5>` as its
  first child, so an untitled card showed an empty header bar (`id=""` without a locator) and the locator id lived on that bar. New default
  output: no `h5` and no header bar unless `withHeader` is set (the `div.card-header` of `header` is unchanged); the title, when it renders
  non-empty, is `<h4 class="card-title">TITLE</h4>` in the body, ordered image, featured title, title, sub title, inner body div; the locator
  is an `id` attribute on the root card div, after the class attribute and before `role`/`aria-label`, only when it is non-null and non-empty
  (otherwise no `id` attribute anywhere). The title is the `title` of the node, which `withTitle` sets on a card WITH an image (without an
  image it sets the featured title, which was never affected). Why: React is the reference renderer and the static output is what a visitor
  sees before React mounts, so the two should agree; criterion 2a would otherwise freeze a default that is wrong on the one renderer that
  matters. What callers see: an untitled card loses its empty header bar (a visible change, a few pixels of border and padding), a titled
  image card shows its title inside the body instead of in a bar above it, and a linked card's anchor (`href="#LOCATOR"`) moves from the
  header bar to the card's root, which is the same place on screen for a card whose bar was its first element. Pinned by
  `CardStaticRenderTest` in `react4j-core` (the exact default, the exact all-fields output with and without an image, the locator and title
  placement, escaping of title and locator), shown red against the old template first. The root and body `className=` spelling and the
  classless inner body `div` were left for the next entry (plan-320 S19), which changes the default output once more.
- **Accepted deviation from criterion 2a, user instruction 2026-10-19 (cards `45da782b` and `21da417b`, plan-320 S19): the static HTML `Card`
  now emits the class attributes `Card.tsx` emits.** Old default output: `<div className="card">` as root and `<div className="card-body">` as
  body, both the JSX attribute name, which an HTML parser keeps as an inert `classname` attribute (so a default static card had neither `card`
  nor `card-body`, and a full-height one lacked `card-body`), and a bare `<div>` as inner body unless `adjust` was set. New default output:
  root `class="card"` (`class="card h-100"` with `fullHeight`, unchanged), body `class="card-body"`, inner body `class="card-inner-body"`
  (`class="card-inner-body width-max-content"` with `adjust`, unchanged); the root attribute order (class, id, role, aria-label) and everything
  else is byte-identical. Why: `Card.tsx` is the reference renderer and the static output is what a visitor sees before React mounts. Done as
  ONE template change so that the default output changes once. What callers see: `card` and `card-body` are Bootstrap's own classes, defined in
  all three served sheets, so a static card gains its border and body padding before React mounts, and it now matches the mounted card.
  **`card-inner-body` is not styled by any React4J sheet** (`Card.css` has one rule, `.card.h-100 > .card-body`): it is a structural hook that
  applications select on (KanbanBoardServer `color.css` `#kanban-board .column .card .card-inner-body`) and browser tests select on
  (`TablerLookIT`, react4j-ui-test), which is why the static side must carry it. Pinned by `CardStaticRenderTest` in `react4j-core` (the exact
  default, full-height, adjusted and both all-fields outputs, and `testNoRenderedCardContainsClassNameInAnySpelling`), shown red against the old
  template first.
- **Accepted deviation from criterion 2a, user decisions 2026-12-13 ("the team can fix the defects", then Q16 = option A: "subtle style for all badges,
  DARK stays solid", chosen over solid `text-bg-*`, emphasis fills and a dot marker after a measured side-by-side on MODERN and TABLER, light and dark;
  card `2340d202`, plan-372 R4-F and §19): `Badge` now pairs its background with the text colour that reads on it, on both renderers. This is a
  visible change of the default look for every existing caller.** Old output for every style: `<span class="badge bg-<style>">` (static) and
  the same classes through react-bootstrap (client), so the text stayed `.badge`'s white on every style: `LIGHT` was white on a light background
  (contrast 1.05:1 on MODERN), `WARNING` 1.63:1, `INFO` 1.96:1. New output: **`SUCCESS`, `SECONDARY`, `PRIMARY`, `DANGER`, `WARNING`, `INFO` and `LIGHT`
  emit `badge bg-<style>-subtle text-<style>-emphasis border border-<style>-subtle`, and `DARK` emits `badge text-bg-dark`** (every style changed; none is
  byte-identical). Why this pairing and not the obvious `text-bg-<style>` for all: Tabler hard-codes `color:#fff` in its `.text-bg-*` helpers, which
  measures 2.74:1 on success, 2.13:1 on warning, 3.05:1 on info (light and dark) and 2.52:1 on secondary in dark mode; Bootstrap 5.3's subtle pair is
  defined on all three served sheets and measures 7.2 to 13.3:1 on every style except `DARK` on Tabler in light mode (4.11:1), which is why `DARK` alone
  keeps the solid helper (15:1 everywhere). The mapping is written once per renderer (`BadgeImpl#toClassTokens` for the static render, `Badge.tsx` for the
  client) and pinned on both (`BadgeStaticRenderTest`, `Badge.test.tsx`); the contrast of every style is measured in a real browser on MODERN, TABLER and
  stock, light and dark (`BadgeContrastChecks`, five ITs in `react4j-ui-test`, shown red on `bg-<style>`: LIGHT 1.05:1 on MODERN). What callers see: solid
  coloured pills became soft pastel pills with a thin border (a dark pill stays solid). No node field changed, so the parity golden is unchanged.
- **Accepted deviation from criterion 2a, user decision Q15 B, 2026-12-13 (card `95a4223c`, plan-372 R5-T): an unstyled `Text` now renders its own
  `<span>` on both renderers.** Old output: a `Text` with no style and no emphasis was a bare text run (no element), so two Texts inside a flex container
  (`Stack`, `Page` actions) merged into ONE anonymous flex item and the `Stack` gap never applied between them (measured: "one" and "IN2" rendered as
  "oneIN2"). New output: static `TextImpl` HTML renderer `<span>Hello A &amp; B &lt;x&gt;</span>` (was `Hello A &amp; B &lt;x&gt;`), client `Text.tsx` the
  same plain classless `<span>`. **Byte-identical, pinned before the change: a styled Text (`<span class="text-body-secondary">...`) and any Text with
  emphasis (`<strong>`, `<em>`, `<del>`, alone or inside the style span): an emphasised Text already is one element, so it keeps its output and no second
  span is nested.** `Stack` and `Composite` are unchanged (a Composite renders no element, so the span is what makes each Text a flex item). A span in
  normal flow renders like the bare text it replaces: the text positions in a card body are identical to the pixel (`TextFlexItemIT`, pinned before the
  change). What callers see: the gap of a `Stack` now applies between Texts, and a Text directly inside a flex or `vstack` container (`Page` content and
  actions, a `ScrollbarContainer` in a vertical-flow or fill-remaining-height mode, a `Modal` footer) is its own item. Every static render test that holds
  a Text child changed its expected string by the same `<span>` (`TextStaticRenderTest`, and the Card, Anker, BlockQuote, GridContainer, Jumbotron,
  OrderedList, Page, Paragraph, PushComponents, ScrollbarContainer, Table and UnsortedList ones in `react4j-core`, plus the golden
  `location/pin/index.html`). No node field changed, so the parity golden is unchanged.
- **Defect fix, `ProgressBar` with a minimum other than zero (card `998bb624`, plan-372 R4-F):** the width of both renderers is now
  `(value - min) / (max - min)`; it was `value / (max - min)` (min=10, max=20, value=15 drew 150%). `withRatioText()` uses the same formula. A bar with the
  default minimum 0 is byte-identical (pinned by `ProgressBarStaticRenderTest` and `ProgressBar.test.tsx`, written before the change).
- `StreamingText` / `PushRerenderingContainer` and the `org.omnaest.react4j.push` API (`ServerPush`, `PushView`) (plan-363 S1) - new types and
  two new factory methods, so criterion 1 holds trivially and criterion 2 has no prior output. Nodes `STREAMINGTEXT` (`name`, `text`; static HTML
  `<span>` + the escaped initial text, no class) and `PUSHRERENDERINGCONTAINER` (`name`, `content`, `target`; registers as a rerendering node like
  `IntervalRerenderingContainer`; static HTML is its content, no element of its own). Both throw at render naming `@EnableReactUIServerPush` when
  `ComponentContext#isServerPushEnabled` is false, and when no name is set (`ServerPushRequirement`). The server half lives in `react4j-core`
  ("Server push" in its `CLAUDE.md`).
- `Page` / `UIComponentFactory#newPage()` (plan-372 slice B1, kanban `a4b06cf9`) - the opt-in content container: a contained, padded, centred
  column with an optional header (title, subtitle, actions) and spaced content. Package `component.page` (public `Page`), `component.page.internal`
  (`PageImpl`) and `...internal.renderer` (`PageRenderer`, node `PageNode`), the layout of `component.anker`. Criterion 1: a new type and one new factory
  method, nothing existing touched. Criterion 2: no prior output (an application that never calls `newPage()` renders exactly as before; the
  walking-skeleton screen in `react4j-ui-test` is profile-gated). Node `PAGE`: `{"type","title","subtitle","width","actions","content"}` with `title`,
  `subtitle` and `actions` null when unset and `content` an empty list when nothing was added; the node is the contract of `Page.tsx` in `react4j-core-ui`.
  Criterion 3, the case the criterion was written for: `Page.Width { NARROW, DEFAULT, WIDE, FULL }` maps TOTALLY to the class token
  `react4j-page-width-<lower-case name>` through ONE method, `PageRenderer.toWidthClass` (internal, so no CSS vocabulary on the public enum), pinned by
  `PageRendererTest` over `Width.values()`. Criterion 4: no consumer-chosen class; the template (`page.html`) emits exactly the classes `Page.tsx` emits (markup
  contract revision 2, plan-372 section 8b): the unstyled structural hook classes `react4j-page*` plus Bootstrap utilities (`w-100 mx-auto px-3 px-md-4 py-4` on the
  root, `d-flex flex-wrap align-items-end justify-content-between gap-3 mb-4` on the header, `fs-3 m-0 p-0` on the title, `text-body-secondary mt-1 mb-0` on the
  subtitle, `d-flex flex-wrap gap-2` on the actions, `vstack gap-4` on the content). Custom CSS is limited to the reasoned rules in `custom.css` (the three
  `react4j-page-width-*` max widths and the two Page-scoped Form rules); the user's standing constraint is to avoid custom CSS. Pinned by
  `PageStaticRenderTest`, which compares the complete markup. Null handling is the siblings': a null text unsets, a null component is ignored, a null width is the default.
  **Two child lists, so two location segments**: a child is located under `actions/componentN` or `content/componentN` (`PageRenderer.childLocation`, used
  identically by `render` and `getSubComponents`), because one shared index would give the first action and the first content block one `Target` and route the
  click of one to the other. Tests: `PageImplTest` (node JSON, locations, templating, no Spring), `PageRendererTest`, `PageStaticRenderTest` and
  `PageEventSeamEndToEndTest` in `react4j-core` (complete markup of the static renderer; real `GET /ui` + `POST /ui/event` with a button in each list),
  the parity cases `PageNode#title|subtitle|width` (`actions` and `content` are STRUCTURAL), and in `react4j-ui-test` `PageWalkingSkeleton*IT` and
  `PageProviderProfileExclusivityTest`. **Trap recorded by the event seam test:** a `Button` registers its handler while it RENDERS (`HandlerEmitter`), so
  omitting a child list from `getSubComponents` does NOT make a button test red; the walk matters for a child that registers only in `manageEventHandler`
  (a `DropTarget`), which is why that test has a drop target case beside the button one.

- `Section` / `UIComponentFactory#newSection()` / `Page#addSection(Consumer<Section>)` (plan-372 slice K10a, kanban `0cb23ff2`) - one structural block of
  information: the caller states title, subtitle, header actions and content, the framework draws boundary, padding, content gap and heading. Package
  `component.section` (public `Section`), `component.section.internal` (`SectionImpl`) and `...internal.renderer` (`SectionRenderer`, node `SectionNode`), the
  layout of `component.page`. Criterion 1: a new type, one new factory method and one additive method on `Page` (`addSection`, which creates the section with
  the page's factory, hands it to the consumer and adds it as content; a null consumer throws), nothing existing changed. Criterion 2: no prior output (a screen
  that never calls `newSection()`/`addSection` renders exactly as before; `SectionRenderingTest#testAPageThatNeverCallsAddSectionRendersExactlyAsBefore`
  pins a Page byte for byte). Node `SECTION`: `{"type","level","headingId","title","subtitle","actions","content"}` with `level` an int (1 plus the number of
  enclosing sections), `headingId` null without a title, `title`/`subtitle`/`actions` null when unset and `content` an empty list when empty; the node is the
  contract of `Section.tsx`. **The level is derived server-side from the render `Location`** (hypothesis verified by `SectionRenderingTest` through the real
  `RenderingProcessorImpl`, which hands a renderer `parentLocation + its own id`): every section has the id `SectionRenderer.SEGMENT` ("section"), so
  `SectionRenderer.levelOf(location)` counts those segments; only sections count (a Card, Composite or Page between two sections adds nothing). K10a rendered the
  level 1 look at every level and carried the true level as `data-level`; K10b (next entry) draws levels 2 and 3 and clamps deeper ones, `withRole` is K10c. `SectionRenderer.headingIdOf(location)`
  (the location joined and sanitised, never a fixed string) is the heading id and the `aria-labelledby` target. **A section does not call `registerParent`**, so
  no UI context id changes when a form is wrapped in one (`SectionRenderingTest#testWrappingAFormInASectionChangesNoUiContextId`, shown red by a mutation that
  registers the section as parent: `section.formimpl` against `formimpl`). Criterion 3: no enum. Criterion 4: no consumer-chosen class; the markup is
  Bootstrap utilities (`card`, `card-body p-3 p-md-4`, `d-flex flex-wrap`, `fs-5 fw-semibold`, `vstack gap-3`, each child in its own `react4j-section-item` block)
  plus unstyled `react4j-section*` hooks, written once in `section.html` and once in `Section.tsx` and pinned on both (`SectionRenderingTest`, `Section.test.tsx`,
  the parity cases `SectionNode#title|subtitle|headingId|level`; `actions` and `content` are STRUCTURAL). **Two custom rules** in `custom.css` (user decision of
  K10a, scoped to a direct structure of a section item, each with its reason in the file): `.react4j-section-item > :last-child` and
  `.react4j-section-item > .table-responsive > .table` / `> .table` zero the reboot `margin-bottom` of a paragraph or table so the gap equals the section gap and
  the last block leaves no extra room below it (measured 32px against 16px without them; `SectionLayoutChecks`). Template trap respected: `section.html` starts
  with literal text.
- `Section.addSection(Consumer<Section>)` and the level 2 and 3 looks (plan-372 slice K10b, kanban `0cb23ff2`) - additive: one new method on `Section`
  (creates the nested section with the factory of the section, hands it to the consumer, adds it as content; a null consumer throws), exactly
  `Page.addSection`'s shape, and the same as `addContent(newSection())` with the section filled first (`SectionRenderingTest#testNestingThroughAddSectionAndThroughAddContentGivesTheSameMarkup`). Criterion 1: nothing existing changed. Criterion 2a, the case this entry exists for: **level 1 output is
  byte-identical** (the K10a pins `testAFullSectionRendersTheContractedMarkup`, `...ContentOnly...`, `...Empty...` pass unchanged; the section.html
  template only gained variables), while a section reached at level 2 or deeper, which K10a drew as a level 1 card, now draws its own look: this is the
  announced K10b change, opt-in (only a nested section is affected) and recorded as such here. Criterion 2b: the node is unchanged (`level` already carried
  the true depth). **Criterion 3, the one that applies: the level-to-look mapping is ONE total function per renderer** - `SectionRenderer.Look.of(level)`
  (enum `CARD`, `PANEL`, `DETAIL_GROUP`; `Look.of` clamps every level above 3 to `DETAIL_GROUP` and every level below 1 to `CARD`) and `lookOf(level)` in
  `Section.tsx` - pinned on both (`SectionLookTest` totality and clamp over -2..12 and the extremes, `Section.test.tsx` `lookOf`, the markup tests below); a
  fourth look cannot be added without making both mappings say what a fourth level is. Looks: level 1 `section.card` + `card-body p-3 p-md-4` + `vstack gap-3` +
  `h2 fs-5 fw-semibold`; level 2 `section.bg-body-tertiary.rounded` (an inset surface, no second border inside the card) + `p-3` + `gap-2` + `h3 fs-6 fw-semibold`
  with the hook class `react4j-section-title-level-2`; level 3 and deeper `div[role=group].border-start.border-2.ps-3` + `gap-1` + `h4 fs-6 text-body-secondary`
  with `react4j-section-title-level-3`, labelled by its heading. The heading element is the OUTLINE (h2, h3, h4; clamped at h4), its size is the utility on
  Bootstrap's scale (level 2 and 3 are both 16px there, set apart by weight and by colour; plan-372 section 22, decided with the user-approved section 17 table)
  and the hook class on Tabler's, which redefines `fs-N` (`react4j-tabler.scss` sizes them from its own `$h3` / `$h4`). Criterion 4: no consumer-chosen class;
  every class is a Bootstrap utility or an unstyled `react4j-section*` hook, written once in `section.html` (all variables come from `Look`) and once in
  `Section.tsx`. Tests: `SectionImplTest` (depths 1 to 5 through both routes, the true level kept at depth 5), `SectionLookTest`, `SectionRenderingTest`
  (complete markup of level 2, level 3, the clamp, ids and labels at every level), the parity case `SectionNode#level` (now three deep: a `div.border-start`
  group on both renderers, one deep a card) and in `react4j-ui-test` `SectionLevelsChecks` / `SectionClampChecks` (computed padding, gap, surface, rule and
  heading sizes per level).
- `Section.withRole(Section.Role)` with `enum Role { GROUP, SUMMARY, DETAIL, ASIDE, WARNING, NOTE }` (plan-372 slice K10c, kanban `0cb23ff2`) - additive.
  Criterion 1: one method and one nested enum on `Section`, nothing existing changed. **Criterion 2a (on every renderer):** `Section` registers two render
  surfaces, the static HTML renderer (`SectionRenderer` + `section.html`) and `Section.tsx`; a section without a role, with `GROUP` and with `null` renders
  byte-identically to before on BOTH at every level (pinned BEFORE the change: the complete markup of levels 1, 2, 3 by the K10a/K10b tests and of depth 4 by
  `SectionRenderingTest#testAGroupSectionAtDepthFourRendersTheCompleteLevelThreeLookAsBeforeRoles` and `Section.test.tsx` "depth 4 renders the complete
  level 3 markup"; `testASectionWithTheRoleGroupOrNoRoleRendersTheSameMarkup` and the client twin pin GROUP = none). **Criterion 2b:** `SectionNode.role`
  is the enum name, `@JsonInclude(NON_NULL)`, so it is ABSENT for GROUP (like `FormInputNode.rows`, and unlike `ModalNode.fullscreen`): the node of a section
  that never asked is byte-identical (`SectionImplTest#testASectionWithoutARoleAndOneWithTheRoleGroupHaveNoRoleOnTheNodeAndNoKeyInTheJson`). **Criterion 3,
  the one that applies:** every member maps through ONE total function per renderer, `SectionRenderer.Look.of(level, role)` and `lookOf(level, role)` in
  `Section.tsx`. The table is built once from the level looks by an exhaustive `switch` over the enum (Java: a switch expression, so a new member does not
  compile until it has a look; the client: a `switch` over the `SectionRole` union), pinned over `Role.values()` x levels -2..12 on both
  (`SectionLookTest`, `Section.test.tsx`), plus the clamp per role and that every role keeps the element its level decides. Criterion 4: the public enum
  carries no CSS; the classes are Bootstrap utilities and unstyled `react4j-section*` hooks written once in `Look` and once in `Section.tsx`. Looks: GROUP and
  DETAIL the level look (DETAIL adds `data-role="detail"`, the hook of K3's master-detail); SUMMARY content `row row-cols-2 row-cols-md-4 g-3` with each child
  in `div.col.react4j-section-item`, and at level 1 no `card` and no body padding (the tiles are the surfaces and line up with the sections around); ASIDE the
  level look with the CONTENT `text-body-secondary small` (the heading keeps its level look; not an `aside` element, which would nest a complementary landmark);
  WARNING / NOTE the boundary replaced by `alert alert-warning` / `alert alert-info` + `mb-0` at every level (the root element of the level stays) with the
  title as ONE `p.react4j-section-lead.fw-bold.m-0` that carries the heading id and labels the root, never `react4j-section-title` (the Tabler hook would size
  it as an h2), no `role="alert"`, no icon. Every role but GROUP writes `data-role="<lower-case name>"` on the root. The parity case is `SectionNode#role`
  (BOTH; selector `[data-role="warning"].alert-warning`), the golden was regenerated. Template trap respected: `section.html` line 1 still starts with literal
  text; the new variables are `contentClasses`, `itemClasses` and `dataRole`. **Not done, handed to K3:** an aside moving after the main content below md,
  which needs the grid to know the role (a section cannot move itself inside a grid cell). Tests: `SectionLookTest`, `SectionImplTest`,
  `SectionRenderingTest` (complete markup per role at levels 1 to 3, unique ids and resolving labels with roles), and the browser sheet guards of
  `react4j-ui-test` (`SectionRolesChecks`).
- `SectionStructureLint.findingsIn(String uiJson)` (public, with `SectionLintRule` and `SectionStructureFinding`, package `component.section.lint`) and the
  render-time structure warning of `SectionRenderer` (plan-372 slice K10d, kanban `0cb23ff2`) - additive and advisory. Criterion 1: ONE new public helper type
  with one static method, plus its two value types (the enum `SectionLintRule` with a one-line `remedy()`, the record `SectionStructureFinding(rule, path,
  remedy)`), all in the feature sub-package `component.section.lint` (the section package root keeps its single entry point, P16; React4J has no
  `PackageStructureTest`, so `/java-package-structure` was the authority); nothing was added to `Section`, `Page` or `UIComponentFactory`. **Criterion 2a and 2b:
  no node field and no output changed**: the lint only reads. `SectionRenderer.render` now keeps the node it builds in a local, asks the lint, and returns that
  same node; the warning is a log line, never an exception (the lint body is wrapped so that whatever fails in it is skipped at DEBUG). Pinned by
  `SectionStructureLintOutputPinTest` in `react4j-core`: the node tree and the static markup of a tree that breaks every rule equal goldens
  (`src/test/resources/section/lint/bad-tree.json|html`) captured from the renderer BEFORE the lint existed (regenerate only deliberately, with
  `-Dsection.lint.capture=<dir>`); shown red by a mutation that changed one node field. **The three rules are written once**, as predicates over primitives in
  `SectionStructureRules` (`component.section.internal`): `isCardInSection(childNodeType)`, `isSummaryNotFirst(roleName, indexInParentContent)` and
  `isDeeperThanLevel3(level)`. Both walkers call them and nothing else decides: the render-time warning reads the level `levelOf` computed, its position from its
  own location (the pair `content` / `component<N>` before its own `section` segment, `SectionRenderer.indexInParentContent`; a section in an `actions` list, a
  card, a composite or alone has no position and is never "not first"; only Page and Section locate children under `content`) and the types of the nodes it
  rendered, and the helper reads `level`, `role` and the `content` list from the JSON of `GET /ui` (the document root is `$`, a real body starts `$/root/body/
  elements/0`). The card type string `CARD` is pinned against the real `CardNode` (`SectionStructureRulesTest`), the `SECTION` and `PAGE` strings the helper keys
  on are read from the real node classes in `SectionStructureLintTest`. **Log line**: WARN, `Section structure <RULE> at <location joined by />: <remedy>`, from
  `SectionStructureWarnings` (`internal.renderer`), once per (rule, location) per JVM through a memo of at most 1024 pairs (least recently used forgotten first, a
  forgotten pair is merely logged once more; `forgetAll()` exists for tests). A card is reported at ITS OWN location (the section's `content/component<N>`), the
  other two at the section. Criterion 3: the one new vocabulary, `SectionLintRule`, is a test-helper vocabulary with no mapping to markup. Criterion 4: no CSS, no
  class. Tests: `SectionStructureRulesTest`, `SectionStructureLintTest` (each rule fires for its case and not for the near misses: a Text and a nested Section
  child, SUMMARY at index 0 or in an `actions` list, level 3; malformed JSON throws `IllegalArgumentException`), `SectionStructureWarningsTest` (position and memo);
  in `react4j-core` `SectionStructureLintRenderingTest` (a real log appender through the real pipeline: one WARN per finding, once across two renders, none for a
  clean tree, and the lines agree with the helper's findings), `SectionStructureLintEndToEndTest` (the helper over the real `GET /ui` body, bad screen and
  clean screen) and the shared trees `SectionLintTrees`; in `react4j-ui-test` the dogfood `SectionFixtureLintChecks` subclasses (see that module's CLAUDE.md).
- `Icon.withAriaLabel(String)`, `Button.withIcon(StandardIcon)`, `Dropdown.withIcon(StandardIcon)` / `Dropdown.withAriaLabel(String)`,
  `Form.ButtonFormElement.withIcon(StandardIcon)` and thirty new `StandardIcon` constants (card `710e54b2`, plan-372 K6, section 20). All additive.
  Criterion 2b: the new node fields (`IconNode.ariaLabel`, `ButtonNode.icon`, `DropdownNode.icon` / `ariaLabel`, `FormButtonNode.icon`) are
  `@JsonInclude(NON_NULL)` and carry the Font Awesome key (the mapping lives only in `StandardIcon`), so the JSON of a component that does not use a slot
  is byte-identical (pinned by `ButtonImplTest`, `DropdownImplTest`, `IconImplTest` and `ButtonFormElementImplTest`, which assert the field is absent).
  Criterion 2a: only `Icon` has a static HTML renderer among these components (`Button`, `Dropdown` and the form register none), so the slots
  reach exactly one renderer each, the client; the static markup of the standalone icon is written once, in `IconMarkup` (beside `IconImpl`; the slots have none, so it holds no slot helper), and the client's in
  `renderIconElement` of `Icon.tsx`. Criterion 3: the vocabulary is total and injective (`StandardIconTest`, and the browser glyph guard
  `ShowcaseCoverageChecks#testEveryStandardIconRendersARealGlyphFromTheFontAwesomeFace` over `StandardIcon.values()`). Criterion 4: no consumer-chosen
  class or glyph name. **The icon-only rule** (the user's "icon-only buttons require an aria-label from the app"): a `Button` or `Dropdown` toggle with
  an icon, no visible text and no aria label throws `IllegalStateException` at render naming `withAriaLabel` (`IconMarkup.requireNameWhenIconOnly`); a
  form button has no aria label, so an icon there needs `withText`. **Also fixed:** `ButtonImpl` and `DropdownImpl` templating
  (`asTemplateProvider`) used to drop the aria label; it now keeps it (a templated icon-only button would otherwise fail the rule).
- **Accepted deviation from criterion 2a, plan-372 K6 (card `710e54b2`, user approval round 5 of the K plan): every icon is decorative by default
  and the static icon follows the client.** Old output: client `<i class="fas fa-KEY">&nbsp;</i>`, static `<i class="fa fa-KEY"></i>` (and
  `<i class="fa fa-"></i>` for an icon without a key). New output: client `<i class="fas fa-KEY" aria-hidden="true">&nbsp;</i>`; static
  `<i class="fas fa-KEY" aria-hidden="true">&nbsp;</i>`, i.e. `fa` became `fas`, `aria-hidden="true"` was added, the client's `&nbsp;` was added, and an
  icon without a key renders nothing, as on the client. An icon with `withAriaLabel("x")` renders `role="img" aria-label="x"` instead of
  `aria-hidden` on both. It reaches every icon, because `Paragraph.addText(StandardIcon, ...)`, `UnsortedList.addText(StandardIcon, ...)` and the markdown
  `[ICON:...]` directive all build an `Icon` through `newIcon()`. What callers see: nothing, the visible look is unchanged (`fas` is the style the client
  always used and the `&nbsp;` only restores the space the client already showed); a screen reader no longer announces an icon that text already
  describes. Pinned by `IconStaticRenderTest` (react4j-core, shown red against the old markup), `IconMarkupTest`, and `Icon.test.tsx` on the client.

- `StatTile` / `UIComponentFactory#newStatTile()` and `Text.Style` `LEAD` / `SMALL` (plan-372 slice K1, kanban `fcc6e0b3`, section 24). **StatTile** is a new type plus
  one new factory method, so criterion 1 holds trivially and criterion 2 has no prior output. Package `component.stattile` (public `StatTile`), `...internal`
  (`StatTileImpl`) and `...internal.renderer` (`StatTileRenderer`, node `StatTileNode`), the layout of `component.section`; the template is `stat_tile.html`
  (line 1 is literal text, the template trap). `withLabel`, `withValue`, `withCaption`, `withIcon(StandardIcon)` and `withTone(StatTile.Tone)`; `null` unsets
  a text or the icon, a `null` tone is NEUTRAL; texts are translated like every sibling. Node `STATTILE`: `{"type","label","value","caption","icon","tone"}`, every
  field but `type` `@JsonInclude(NON_NULL)` so ABSENT when unset, `icon` the Font Awesome key and `tone` the member name, absent for NEUTRAL (the K10c `role`
  precedent); the node is the contract of `StatTile.tsx`. **Criterion 3, the one that applies: `enum Tone { NEUTRAL, SUCCESS, WARNING, DANGER, INFO }` maps through ONE
  total function per renderer** - `StatTileRenderer.toneClass(Tone)` (an exhaustive switch expression: a new member does not compile until it has a class) and
  `toneClassOf` in `StatTile.tsx` - NEUTRAL (and an absent tone, and on the client an unknown name) `text-body-secondary`, the others `text-<success|warning|danger|info>-emphasis`,
  the utilities that read on all three served sheets (the Badge Q16 measurements, re-measured per tone by `StatTileChecks` in `react4j-ui-test`: caption and icon at
  least 4.96:1 against the tile on MODERN, TABLER and stock, light and dark). The tone colours the caption and the icon only. Markup, written once in the template and once in
  `StatTile.tsx` and pinned on both (`StatTileRenderingTest`, `StatTile.test.tsx`, the parity cases `StatTileNode#label|value|caption|icon|tone`, all BOTH): root
  `div.react4j-stat-tile.card.h-100` > `div.card-body.p-3.vstack.gap-1`; an optional top row (`d-flex justify-content-between align-items-start gap-2`) with the label
  (`p.react4j-stat-tile-label.text-body-secondary.small.m-0`) and the decorative toned icon (`i.fas.fa-<key>.<tone class>[aria-hidden]`, written by `IconMarkup.decorated` on the
  static side and `renderIconElement(key, null, toneClass)` on the client); the value `p.react4j-stat-tile-value.fs-3.fw-semibold.lh-sm.m-0`; the caption
  `p.react4j-stat-tile-caption.small.m-0.<tone class>`. Each part is emitted only when set. Criterion 4: no consumer class; the `react4j-stat-tile*` hooks are unstyled
  except that `react4j-tabler.scss` sizes the value hook (Tabler's `fs-3` is 1rem against a 14px body). Size property guarded in a browser: value at least 1.4 times the
  body and at most the Page title (a value louder than the page title would invert the hierarchy), label below the body. The tiles of a SUMMARY row are equally high through
  `h-100` in the grid `col` (`SectionRolesChecks`). **`Text.Style` `LEAD` and `SMALL`**: additive enum members, and criterion 3 is the case that needed work: `LEAD` maps to
  `lead react4j-text-lead` and `SMALL` to `small` through the one `Style.toCssClass()` (and `STYLE_CLASS` in `Text.tsx`). Tabler's own `.lead` is `0.875rem` and then
  `font-size: inherit`, exactly the body size, so Bootstrap's class alone would be a silent no-op there; the hook class carries a Tabler-only size rule in
  `react4j-tabler.scss`. `TextStyleThemeClassSheetGuardTest` now declares one INTENDED PROPERTY per member (MUTED sets the colour, LEAD a font size above the body, SMALL one
  below it; the size is the last `font-size` declaration of the classes, as a ratio to `--bs-body-font-size`) and checks it on the three shipped sheets, with synthetic
  controls for each property (shown red first on Tabler: ratio 1.0). A new member without an entry in its `INTENT` map fails. Pinned by `TextStaticRenderTest` and the parity case
  `TextNode#style` (LEAD, now BOTH instead of BASELINE).

- `EmptyState` / `UIComponentFactory#newEmptyState()` (plan-372 slice K5, kanban `b01805a5`, section 26) - a new type plus one new factory method, so criterion 1
  holds trivially and criterion 2 has no prior output. Package `component.emptystate` (public `EmptyState`), `...internal` (`EmptyStateImpl`) and
  `...internal.renderer` (`EmptyStateRenderer`, node `EmptyStateNode`), the layout of `component.section`; the template is `empty_state.html` (line 1 is
  literal text, the template trap). `withIcon(StandardIcon)`, `withTitle`, `withText` and `withAction(UIComponent)`: `null` unsets an icon or a text, a `null`
  action is IGNORED (an action already set stays) and a second `withAction` replaces the first (an empty state offers one way out). Node `EMPTYSTATE`:
  `{"type","icon","title","text","action"}`, every field but `type` `@JsonInclude(NON_NULL)` so ABSENT when unset, `icon` the Font Awesome key and `action` the
  rendered child node; the node is the contract of `EmptyState.tsx`. Criterion 3 and 4 do not apply: no enum, no consumer class. Markup, written once in the
  template and once in `EmptyState.tsx` and pinned on both (`EmptyStateRenderingTest`, `EmptyState.test.tsx`): root `div.react4j-empty-state.d-flex.flex-column.align-items-center.text-center.gap-2.py-4.px-3`
  (no surface of its own: it sits in a Section or a Card), an optional `span.react4j-empty-state-icon.text-body-secondary.fs-2` around the decorative icon
  (`i.fas.fa-<key>.react4j-empty-state-glyph[aria-hidden]`, written by `IconMarkup.decorated` and `renderIconElement(key, null, "react4j-empty-state-glyph")`; the glyph
  class is an unstyled hook that exists only because `decorated` demands a class), `p.react4j-empty-state-title.fs-5.fw-semibold.m-0`,
  `p.react4j-empty-state-text.text-body-secondary.m-0` and `div.react4j-empty-state-action.mt-2`. Each part is emitted only when set. **The action is the one
  child and is located under `action/component0`** (`EmptyStateRenderer.actionLocation`, used identically by `render` and `getSubComponents`, the Page and
  Section two-list precedent): pinned by the real `GET /ui` + `POST /ui/event` test `EmptyStateEventSeamEndToEndTest` (package `emptystateeventseam`, outside the
  `@EnableReactUI` scan), in which the action button and a sibling button each fire their own handler. The same trap as for Page: a `Button` registers its handler
  when it RENDERS, so omitting the action from `getSubComponents` would not turn that test red; the walk matters for an action that registers only in
  `manageEventHandler`. The parity cases are `EmptyStateNode#icon|title|text` (BOTH) and `EmptyStateNode#action` is STRUCTURAL. The static render of an action whose
  component registers no HTML renderer follows `NodeRenderingProcessor` (a `Button` has none), so a static empty state shows the action only for components that
  have a static form. Tabler redefines `fs-N`, so `react4j-tabler.scss` sizes the icon and the title hooks (`EmptyStateChecks` in `react4j-ui-test`).

- `Form.withButtonRow()` and `Form.InputFormElement.withVisibilityToggle()` (plan-372 slice K4, kanban `52b31e80`, section 28). Both additive, no enum, no CSS
  vocabulary on the API (criteria 1, 3 and 4 hold trivially). **`withButtonRow()`**: every button element renders together, in declaration order and with no
  label of its own, at the position of the FIRST button, in `div.react4j-form-buttons.d-grid.gap-2.d-md-flex.justify-content-md-end` (stacked and full width on a
  phone, natural width and right-aligned from md; under column layout the block takes `col-12` and a button's column span no longer pins `w-100`). The framework
  never reorders a caller's buttons ("primary last" is a recipe rule). Inline controls ignore it (an input group is one line already). Criterion 2b: `FormNode`
  gains `buttonRow`, a `Boolean` that is `@JsonInclude(NON_NULL)` and written only when set, so it is ABSENT otherwise (the `FormInputNode.rows` shape; a
  primitive `true`/`false` like `inlineControls` would have changed every form's JSON). Criterion 2a: `Form` registers ONE render surface, the client
  `Form.tsx` (no static HTML renderer), and the markup of a form without the call is pinned byte for byte by `Form.buttonRow.test.tsx` against two strings
  captured from the HEAD `Form.tsx` before the change (plain, and under column layout with `w-100` buttons). **`withVisibilityToggle()`**: for a
  `InputType.PASSWORD` input; the node's `FormInputNode` gains `visibilityToggle` (`true`), `showLabel` and `hideLabel` (`I18nTextValue`), each
  `@JsonInclude(NON_NULL)`, so the input node of an input that never asked is byte-identical (`InputFormElementImplTest`, which also keeps the pre-existing
  pin of the whole serialised input). The two labels are the `FrameworkLabel` members `SHOW_PASSWORD` ("Show password") and `HIDE_PASSWORD` ("Hide password"),
  resolved in `InputFormElementImpl#renderNode` by `FrameworkLabel.resolve` (see "Framework labels"), so a `TranslationProvider` reaches them
  (`FormButtonRowAndVisibilityToggleEndToEndTest` in `react4j-core`: German for `de`, English afterwards, no keys for an input that never asked). **A toggle on
  a non-password input throws `IllegalStateException` at render, naming `withVisibilityToggle`** (the K6 icon-only-rule precedent: a call the framework cannot
  honour is an error, not a silent no-op); the check is at render because the type may be set after the toggle. The toggle itself is client-only: it switches
  the control's `type` in the browser, never calls the server and never touches the value (see "Form button row and visibility toggle" in
  `react4j-core-ui/CLAUDE.md`). Renderer parity: `Form` has no static renderer, so no parity case applies.

- `Form.ButtonFormElement.withDisabledUntilChecked(String)` and `(Document.Field)` (plan-372 section 39, K9 fix round 1, F1). Additive, no enum, no CSS vocabulary on the API (criteria 1, 3
  and 4 hold trivially). The button stays disabled in the browser until the named checkbox of the SAME form is ticked, enabled as soon as it is ticked and disabled again when it is unticked,
  with no round trip; the server side check of the acknowledgement in `onClick` stays as the second line (the gate is a convenience of the client, not a guarantee). Criterion 2b:
  `FormButtonNode` gains `disabledUntilChecked` (a `String`, `@JsonInclude(NON_NULL)`, the field name, absent when the button never asked; `ButtonFormElementImplTest` pins the
  absence and the presence by name and by `Field`). Criterion 2a: `Form` registers ONE render surface, the client `Form.tsx` (no static HTML renderer), and the markup of a form
  that never asks is pinned byte for byte by `Form.gate.test.tsx` against a string captured from the HEAD `Form.tsx` and `FormCheckbox.tsx`. **A gate that names no checkbox of the
  form throws `IllegalStateException` when the form renders** (`FormRendererImpl#requireTheGatingCheckboxes`, the `withVisibilityToggle` precedent: a call the framework cannot
  honour is an error and not a button that never enables); a blank name or a null `Field` throws `IllegalArgumentException` where it is declared. Renderer parity: `Form` has no static
  renderer, so no parity case applies and the parity golden is unchanged. Client side, accessibility and the browser guards: "Form button row and password visibility toggle" in
  `react4j-core-ui/CLAUDE.md` and "Touch targets and the form gate" in `react4j-ui-test/CLAUDE.md`.
- `Table.withDensity(Table.Density)`, `Table.withHover(boolean)`, `Table.withStriped(boolean)` and `Table.Row.withActions(String ariaLabel, Consumer<Dropdown> menu)`
  (plan-372 slice K2, kanban `bcd233e2`, section 29). All additive. **Criterion 2b:** `TableNode.OptionsNode` gains `density` (the enum name, absent for `REGULAR` and unset),
  `hover` and `striped` (`Boolean`, `@JsonInclude(NON_NULL)`, absent unless `true`); `TableNode` gains `rowActionsLabel` and `RowNode` gains `actions`, both NON_NULL and absent
  when no row asked (`TableImplTest` pins every absence). **Criterion 2a, on both renderers** (the static `TableRendererImpl` and `Table.tsx`): a table that never calls the new
  methods renders byte-identically (pinned BEFORE the change by `TableStaticRenderTest` and `Table.test.tsx`, complete markup). **Template trap respected by a second
  template:** `table.html` is untouched (an FTL tag on its line 1 shifts the whitespace of every table), and a table with options or actions renders through
  `table_with_options.html`. **Criterion 3:** `enum Density { REGULAR, COMPACT }` maps through ONE method, `Density.toCssClass()` (`REGULAR` none, `COMPACT` Bootstrap's `table-sm`),
  and `DENSITY_CLASS` in `Table.tsx`; both pinned over every member. Criterion 4: no CSS vocabulary on the API. **Row actions:** adds one last cell `td.text-end` with an
  icon-only Dropdown (MORE icon, the caller's aria label, small outline-secondary toggle) whose menu is filled by the consumer; a header cell `th > span.visually-hidden` with
  `FrameworkLabel.ROW_ACTIONS` ("Actions"); a row without actions in a table that has some gets an empty trailing cell; a null or blank aria label throws, naming
  `Table.Row#withActions`. The menu is positioned with popper's `fixed` strategy through the INTERNAL node flag `DropdownNode.rowActions` (set by
  `DropdownImpl.asRowActionsToggle()`, not public API): `.table-responsive` clips an absolutely positioned menu. The static renderer renders the toggle cell without a menu
  (a static render has no channel back to `POST /ui/event`). The Dropdown is located under `row<N>/actions` (`TableRendererImpl.createActionsLocation`, used by `render` and
  `getSubComponents` alike); `TableRowActionsEventSeamEndToEndTest` in `react4j-core` clicks an item through the real `GET /ui` + `POST /ui/event`. Parity cases
  `TableNode.OptionsNode#density|hover|striped`, `TableNode.RowNode#actions` and `TableNode#rowActionsLabel`, all BOTH.

- `Table.Cell.withLink(String text, EventHandler onClick)` and `Table.Row.withSelected(boolean)` (plan-372 slice K2b, kanban `42e1c8eb`, section 32; the user's information rules: names and rows link to detail, the key attributes stay inline). Both additive.
  **`withLink`** replaces the cell content with a link-styled BUTTON (an action that selects the record, not navigation, so not an anchor): a `Button` of style `LINK`
  that the cell builds itself (`ButtonImpl#asInlineLink`, internal, so `Button` gains no public method) and that carries `p-0 border-0 align-baseline text-start` plus the unstyled hook
  `react4j-inline-link`, so its text sits on the baseline of the cells beside it and on the left edge of its column header (guarded to 1px). A null or blank text throws
  `IllegalArgumentException` naming `Table.Cell#withLink`; a null handler renders a control without one. Criterion 2b: `ButtonNode` gains `inlineLink`, `@JsonInclude(NON_NULL)`, so
  the node of every other button is byte-identical (pinned by `TableImplTest`). Criterion 2a: a `Button` registers no static renderer, so the static table writes the link itself
  (`TableRendererImpl#renderCellContent`, no handler, the text escaped) and `Button.tsx` writes the same five tokens through `INLINE_LINK_CLASS`; a plain button's markup is unchanged
  (`Table.test.tsx`). **Criterion 3 and 4:** no enum, no consumer class. **Client trap, found by the browser guard:** a focused button that becomes `disabled` loses the keyboard
  focus, and `Button` disables itself during its round trip, so after Enter or Space on the link the focus was on `body`. The inline link therefore stays enabled while busy
  (`aria-disabled`, a second click ignored); the general `Button` is unchanged (see Observations of the K2b report).
  **`withSelected`**: the row renders `table-active fw-semibold` and `aria-current="true"`, no class on any cell. The first design drew a primary start border on the first cell with
  `border-start border-3 border-primary`; measured, `border-3` sets the width of all four sides (it is declared after `border-start` in all three sheets), so it drew a box, and a collapsed
  border moves the cell content by half its width, which broke the left-edge guard (1.5px) and failed 3:1 contrast on MODERN dark (2.45:1). The weight is the cue that is not colour
  and moves nothing. `aria-selected` is not used (not allowed on a plain row; axe `aria-allowed-attr`). Criterion 2b: `TableNode.RowNode` gains `selected`, `@JsonInclude(NON_NULL)`, absent
  unless `true`. Criterion 2a: a table with a selected row renders through `table_with_options.html` (two inline `<#if>` on the `tr`, no change for any other table; the default
  `table.html` is untouched and pinned by `TableStaticRenderTest`), `Table.tsx` writes the same classes. Parity case `TableNode.RowNode#selected` (BOTH). Tests: `TableImplTest`,
  `TableStaticRenderTest`, `TableLinkSelectionEventSeamEndToEndTest` (real `GET /ui` + `POST /ui/event`: two links, each fires its own handler, the re-rendered table selects the clicked row only).

- `Form.withContextKey(String)` and `ContextIdConflictLint` (public, package `component.form.lint`, with the record `ContextIdConflict`) (plan-372 e71534a5, user approval Q11: O2 + O3 + O4).
  **`withContextKey`**: additive. The server derives a form's UI context id from the parent chain, and only a `Card` registers itself as a parent, so two forms under one
  parent share an id (`cardimpl.formimpl`, `formimpl`) and the browser keeps one context per id. `withContextKey(key)` sets the id of BOTH the form's `UIContext` (the id of
  `uiContextData`, of fields attached to its `Document`, of the initial data) and its data context (the id of every element that has no document of its own, buttons
  included) to exactly `key`, in either call order relative to `withUIContext`; a template copy (`asTemplateProvider`) keeps the key; a null or blank key throws
  `IllegalArgumentException` naming `Form.withContextKey`. It replaces the documented `withUIContext(.. ctx.withId(..))` plus `attachTo(Document)` workaround. Criterion 2a and
  2b: no node field is added and a form that never calls it renders byte-identically (its ids stay `formimpl` / `cardimpl.formimpl`, which AutonomyCore's
  `DraftingSectionUiTest` asserts; the golden `UnchangedOutputPinTest` in `react4j-core` is unchanged); only the id VALUES of a keyed form differ. Criteria 3 and 4: no enum, no CSS vocabulary.
  **Key rule for callers:** a key is stable for the record and unique on the screen (`"customer-" + id`); the same key twice shares one context, and a record switch is
  a new key, so the browser shows the new record's initial data. **`ContextIdConflictLint.findingsIn(String uiJson)`** is the test helper (the `SectionStructureLint`
  layout: feature sub-package, so the `component.form` root keeps its one entry point `Form`, design principle P16): it reports every context id that two or more
  nodes share while their `uiContextData.data` holds the same key with DIFFERENT values, the one case the client cannot merge (first node wins). Distinct keys and equal
  values are no finding (the client merges the first; the second is the AutonomyCore shape, all forms `formimpl` with the same data). The render-time half is
  `form.internal.ContextIdConflictWarnings` (one WARN per context id per JVM, bounded memo, called from `ReactUIServiceImpl#asNodeHierarchy`, never changes the output).
  Tests: `ContextIdConflictLintTest`, `FormImplTest#testWithContextKeyRefusesANullOrBlankKeyNamingTheMethod` here; `FormContextKeyEndToEndTest` and
  `ContextIdConflictWarningEndToEndTest` in `react4j-core` (real `GET /ui` and `POST /ui/event`); `SharedContextIdIT` in `react4j-ui-test`.

- `GridContainer.Cell.withColumnSpan(Breakpoint, int)`, `GridContainer.Cell.withHiddenBelow(Breakpoint)` and `enum GridContainer.Breakpoint { SM, MD, LG, XL, XXL }`
  (plan-372 slice K3a, kanban `08948b4b`, section 31). All additive; `withColumnSpan(int)` is unchanged and stays the md span. **Criterion 2b:** `GridContainerNode.CellNode` gains
  `spans` (a map from the member NAME to the span, in enum order, `@JsonInclude(NON_NULL)`) and `hiddenBelow` (the member name, NON_NULL), both ABSENT unless the cell asked
  (pinned BEFORE the change by `GridContainerImplTest#testTheSerialisedDefaultCellCarriesNeitherSpansNorHiddenBelow` and the jest pin of the default markup,
  `Cell.test.tsx`). **Criterion 2a:** the interactive renderer builds the classes (`Cell.tsx`: `column`, then `col-<bp>-N` per breakpoint in ascending order with the md class of
  the plain colspan in the md position unless a span for MD replaces it, then `d-none d-<bp>-block`); a cell without them renders `column col-md-N` byte for byte. The static render
  is STRUCTURAL like the plain span (it writes no cell wrappers, and a cell always has a span, so honouring them would change every grid): classified so in
  `RendererFieldParityClassification` with that reason and pinned by `GridContainerStaticRenderTest#testBreakpointSpansAndHiddenBelowDoNotChangeTheStaticOutput`. **Criterion 3,
  the one that applies:** every member maps through ONE total client function (`breakpointToken` in `Cell.tsx`: lower-case infix; an unknown name adds nothing), pinned over all
  members in `Cell.test.tsx`, and `GridContainerImplTest#testTheBreakpointVocabularyIsTheOneTheClientMapsTotally` pins the Java member list so a new member names the client mapping
  as the thing to extend. The public enum carries no CSS. Criterion 4: no consumer class. **Validation:** a null breakpoint or a span outside 1 to 12 throws
  `IllegalArgumentException` naming `GridContainer.Cell.withColumnSpan(Breakpoint, int)`; `withHiddenBelow(null)` shows the cell at every width again. (The brief said
  `withColumnSpan(int)` already validated; it does not, and it was left unchanged because tightening it would alter an existing method's semantics.) Below the smallest
  breakpoint a cell has a span for, the row's cells stack (Bootstrap's `col-<bp>-N` is `min-width`): a cell with only an LG span is full width on a tablet.
- `DescriptionList` / `UIComponentFactory#newDescriptionList()` (plan-372 slice K3b, kanban `08948b4b`, section 31) - a new type plus one new factory method, so criterion 1
  holds trivially and criterion 2 has no prior output. **Package placement (P16):** `component.descriptionlist` (public `DescriptionList`), `...internal` (`DescriptionListImpl`)
  and `...internal.renderer` (`DescriptionListRenderer`, node `DescriptionListNode` with the item node `ItemNode`), the layout of `component.emptystate`: the package root holds
  its one entry point, and the component is a feature of its own, not a part of `domain`, whose root is the older flat layout. `addItem(String term, String description)` and
  `addItem(String term, UIComponent<?> description)`; a null or blank term throws `IllegalArgumentException` naming `DescriptionList.addItem`, a null description is an item with
  an empty `dd`; texts are translated like every sibling (the term and a text description go through `toI18nText`, so a `TranslationProvider` reaches them). Node
  `DESCRIPTIONLIST`: `{"type","items":[{"term","description"?,"content"?}]}`, `description` (text) and `content` (rendered component, located under `item<N>/component0`,
  `DescriptionListRenderer.componentLocation`, used identically by `render` and `getSubComponents`) NON_NULL and absent when unset, `items` an empty list for no items. Markup,
  written once in `description_list.html` (line 1 is literal text) and once in `DescriptionList.tsx` and pinned on both (`DescriptionListRenderingTest`,
  `DescriptionList.test.tsx`): `dl.react4j-description-list.row.mb-0` > per item `dt.col-sm-4.text-body-secondary.fw-normal` + `dd.col-sm-8.mb-2` (Bootstrap's horizontal
  description list: side by side from sm, stacked below). The `dd` is always emitted, empty when the item has no description. Parity cases `DescriptionListNode.ItemNode#term` and
  `#description` (BOTH); `DescriptionListNode#items` and `ItemNode#content` are STRUCTURAL. Event seam: `DescriptionListEventSeamEndToEndTest` (real `GET /ui` + `POST /ui/event`:
  a button in each of two items fires its own handler). Criteria 3 and 4 do not apply: no enum, no consumer class.

- `Table.withStackedBelow(GridContainer.Breakpoint)` (plan-372 slice K3d, kanban `08948b4b`, section 32; reuses K3a's `Breakpoint`). Additive; `null` switches the reflow off. Below the
  breakpoint the client draws each row as one stacked record that keeps every field (see "Table stacked records" in `react4j-core-ui/CLAUDE.md`); at and above it, the table as it always was.
  **Criterion 2b:** `TableNode.OptionsNode` gains `stackedBelow` (the enum name), `@JsonInclude(NON_NULL)`, ABSENT unless asked (`TableImplTest#testStackedBelowIsTheBreakpointNameOnTheNodeAndAbsent...`;
  the options JSON of a table that never asked is still `{"size":"","responsive":true}`). **Criterion 2a, on both renderers:** a table that never calls it is byte-identical on the client
  (`Table.test.tsx`, unchanged) and on the static render. **The static render is STRUCTURAL by design, not a missing field:** the choice of form is made by `window.matchMedia` in the browser, and a
  static HTML page has no media queries and no script, so `TableRendererImpl` always writes the table form (classified with that reason in `RendererFieldParityClassification`, pinned for every
  breakpoint by `TableStaticRenderTest#testStackedBelowDoesNotChangeTheStaticOutput`). Criterion 3: the enum is the K3a one, mapped by the client's `BREAKPOINT_TOKEN` (an unknown name draws the table);
  criterion 4: no CSS vocabulary on the API. The user's layout criterion (plan-372 section 16) ruled out sideways scrolling and clipped columns at 400, which is why this exists.

**Worked rejections** (fail at least one criterion, so each needed - and got - its own option evaluation):

- `Modal.Size.FULLSCREEN` (a new enum member) - fails criterion 3: `toBootstrapToken()` would become
  non-total, forced to return `null` for a member that isn't a size at all. Chosen instead:
  `Modal.withFullscreen(boolean)`, a separate additive boolean field mirroring react-bootstrap's own
  independent `size`/`fullscreen` props.
- `Modal.withDialogClassName(String)` (a raw CSS-class escape hatch) - fails criterion 4: it exports
  Bootstrap's class vocabulary as React4J's own published API, unbounded and reusable for anything, which is
  exactly the escape hatch this module's design has consistently avoided (see the typed-CSS-value reasoning
  on `DiagramViewer`'s own sizing methods).

## Framework labels: `FrameworkLabel` (plan-372 A2, kanban 23676d3c)

The strings the FRAMEWORK shows (as opposed to an application's texts) are localised through one internal enum, `org.omnaest.react4j.service.internal.service.FrameworkLabel`, placed beside
`LocalizedTextResolverService` because that is the package both `react4j-core` (the root frame) and the component renderers in this module already reach. Each member carries its exact English
- `GridContainer.Cell.withHiddenFrom(Breakpoint)` (plan-372 slice K3c, kanban `08948b4b`; approved by the orchestrator through R4, 2026-12-14). Additive, the counterpart of `withHiddenBelow`: the cell is hidden at the breakpoint and wider
  (`d-<bp>-none`). **Criterion 2b:** `GridContainerNode.CellNode` gains `hiddenFrom` (the member name), `@JsonInclude(NON_NULL)`, ABSENT unless asked
  (`GridContainerImplTest#testTheSerialisedDefaultCellCarriesNeitherSpansNorHiddenBelow` now also pins `hiddenFrom`). **Criterion 2a:** the interactive renderer builds the class
  (`Cell.tsx` `cellClassName`, after every other class), a cell that does not ask renders byte for byte as before (`Cell.test.tsx`); the static render is STRUCTURAL like the other
  breakpoint options (no cell wrapper to carry a class), classified so in `RendererFieldParityClassification` and pinned by
  `GridContainerStaticRenderTest#testHiddenFromDoesNotChangeTheStaticOutput`. **Criterion 3:** every `Breakpoint` member maps through the same total client function
  (`breakpointToken`), pinned over all members (`Cell.test.tsx`, `GridContainerImplTest#testHiddenFromIsCarriedByMemberNameForEveryBreakpointAndNullUnsetsIt`); `withHiddenFrom(null)` unsets.
  Criterion 4: no CSS vocabulary on the API. Combined with `withHiddenBelow` at a smaller breakpoint the cell is shown between the two (`d-none d-sm-block d-lg-none`).
- `GridContainer.Cell.withIdentity(String)` (plan-422 S1, kanban `764f2d5a`; cliff C1 option-evaluated in `plan-422`, option O2 chosen: ONE identity for both layers). Opt-in: the identity of a cell across re-renders of a
  row whose cells are added, removed or reordered. **Criterion 2b:** `GridContainerNode.CellNode` gains `identity` (String), `@JsonInclude(NON_NULL)`, ABSENT unless set; `null` unsets
  (`GridContainerImplTest#testIdentityIsOnTheNodeAndAbsentFromTheJsonWhenUnset`). **Location (not a field, but part of the contract):** an identified cell's Location segment is `cell-<identity>` instead of `cell<M>`,
  derived in the ONE method `createCellLocation` that `render` and `getSubComponents` both use, so the kept cell's Targets do not shift when a sibling is removed (`...LocationSegmentIsDerivedFromItsIdentity...`,
  `...DoesNotShiftWhenASiblingInFrontOfItIsRemoved`, and the real `GET /ui` + `POST /ui/event` seam `CellIdentityEventSeamEndToEndTest`, shown red with the derivation reverted to positional: `cell1` became
  `cell0`); an unidentified cell keeps `cell<M>` byte for byte. **Validation:** `[A-Za-z0-9_-]{1,64}` else `IllegalArgumentException` naming `GridContainer.Cell.withIdentity`; two cells with one identity in one row
  throw `IllegalStateException` at render (and in `getSubComponents`). **Criterion 2a:** the client keys each cell of `Row.tsx` by the identity, else by its index (`Row.test.tsx`: the unidentified markup is pinned from HEAD,
  and an unidentified row remounts the kept cell as before: the control that makes the identified case meaningful); the static render is STRUCTURAL (no cell wrapper, no re-render), classified so in
  `RendererFieldParityClassification` and pinned by `GridContainerStaticRenderTest#testIdentityAndHiddenDoNotChangeTheStaticOutput`. **Templating:** the template copy shares the row and cell objects, so the
  identity survives (`GridContainerImplTest#testIdentityAndHiddenSurviveTemplating`, written because the "templating copy drops a field" defect class is unguarded). Criterion 3 and 4: no enum, no CSS vocabulary.
  Browser proof: `CellIdentityBrowserIT` (scroller at 1500 px stays the same element at 1500 across removing and re-adding the first cell; the control row without identities remounts it, scrollTop 0).
  **The class is not closed:** other server-driven child lists (grid rows, Stack, Section/Page content, Composite) still match children by position (see `react4j-core-ui/CLAUDE.md`, Known defect classes).
- `GridContainer.Cell.withHidden(boolean)` (plan-422 S2, kanban `764f2d5a`). Additive: a cell hidden at EVERY width whose content stays mounted (so its client state survives not being shown). **Criterion 2b:**
  `CellNode.hidden` (Boolean), `@JsonInclude(NON_NULL)`, written ONLY for `true` (`false` unsets: `GridContainerImplTest#testHiddenIsAbsentUnlessTrueAndFalseUnsetsIt`). **Criterion 2a:** `Cell.tsx` adds `d-none`
  alone; `hidden` wins over `hiddenBelow` (no `d-<bp>-block`) and makes `hiddenFrom`'s class redundant, so the client omits it (the node still carries it); the default is unchanged (`Cell.test.tsx`); the static
  render is STRUCTURAL like `hiddenFrom`. Browser proof: `CellIdentityBrowserIT` (`display: none` at 400/800/1100/1300/1500 px, content still in the DOM, the very input element and its typed value survive hide and
  show; controls: a cell removed instead of hidden loses the element, a hiddenBelow(SM)+hiddenFrom(XL) cell is displayed at 800 px). Criterion 3 and 4: no enum, no CSS vocabulary.
- `Breadcrumb.BreadcrumbEntry#withAriaLabel(String)` / `#withTooltip(String)` (plan-422 S3, kanban `764f2d5a`; the `Pagination.PaginationItem#withAriaLabel` precedent, except that these are translated). Additive.
  **Criterion 2b:** `BreadcrumbEntryNode` gains `ariaLabel` and `tooltip` (`I18nTextValue`, resolved through the same text resolver as `text`), `@JsonInclude(NON_NULL)`, ABSENT unless set; `null` unsets.
  **Criterion 2a, "every renderer":** `BreadcrumbImpl` registers both surfaces and both got them, on the ANCHOR only (`aria-label` / `title`; an active entry renders no anchor and carries neither, written on
  the javadoc): the static renderer writes the attributes after `href` only when set (unset output pinned byte for byte, `BreadcrumbStaticRenderTest`; there is no FreeMarker template here, the markup is a Java
  string), `Breadcrumb.tsx` passes `aria-label` through `linkProps` and the tooltip as the Item's own `title` prop (react-bootstrap's Item writes `title` AFTER `linkProps`, so a `title` inside `linkProps` is
  silently dropped: found by `Breadcrumb.test.tsx`). Parity: cases `BreadcrumbEntryNode#ariaLabel` and `#tooltip` are BOTH, the golden is regenerated. The javadoc tells the author that an aria label should contain
  the visible text (WCAG 2.5.3). Templating: `BreadcrumbImplTest#testAriaLabelAndTooltipSurviveTemplating` (the entry copy is a constructor call that must list every field). Criterion 3 and 4: no enum, no CSS vocabulary.
- `MasterDetails.withActivePane(MasterDetails.Pane)` with `enum Pane { MASTER, DETAILS }` and `MasterDetails.withBackAction(String text, EventHandler onBack)` (plan-372 slice K3c, kanban `08948b4b`).
  Both additive. `MasterDetails` has no node of its own (it is a facade over a `GridContainer` of one row and two cells), so the node contract is that of the cells. **Criterion 2a and 2b:** a
  `MasterDetails` that never calls either method renders exactly the 6/6 (or `withColumnSpan`) grid it always did: neither cell has `hiddenBelow` or `hiddenFrom`, the details cell holds the
  application's content itself and no `STACK` or `BUTTON` exists (`MasterDetailsEndToEndTest#testNeverCallingTheNewMethodsLeavesTheGridCellsExactlyAsTheyWere`, real `GET /ui`).
  `withActivePane(DETAILS)` gives the MASTER cell `hiddenBelow: "MD"`, `withActivePane(MASTER)` gives it to the DETAILS cell, `null` or never gives it to neither (below md only the active pane
  renders, from md both). `Pane` is total over its two members (pinned by name). **Back action:** while DETAILS is the active pane the details cell holds a vertical `Stack` (gap 0) of one
  single-cell `GridContainer` whose cell has `hiddenFrom: "MD"` (so the button is visible below md only, `d-md-none`) holding a small `Stack` (gap 3) of a `Button` (SECONDARY, left-chevron icon, the application's text) and an empty
  `Text` (the room below the button, which leaves with the cell: a gap between the back row and the details would stay at md, because the row is a flex item even when its only cell is hidden, and pushed the details 16px below the
  top of the list, seen in the first screenshots), followed by the application's details content; with the master active, or without a text, none of it exists. A null or blank text, or a null handler, throws `IllegalArgumentException` naming
  `MasterDetails.withBackAction`. The text is application content, translated like every text. **Internal flag, no public API:** the back button carries `ButtonNode.returnFocusToSelection`
  (`@JsonInclude(NON_NULL)`, set only through `ButtonImpl#asReturningFocusToSelection`, which `Button` does not expose); after its round trip the client moves the keyboard focus to the link of the
  selected row or record of the master pane beside it (see "Master-detail focus return" in `react4j-core-ui/CLAUDE.md`). `MasterDetailsEndToEndTest#testAPlainButtonCarriesNoFocusReturnFlag` pins that
  every other button is unchanged. Interactive renderer only (the static grid has no cell wrappers, see `Cell#withColumnSpan`).
  **Back button look (plan-372 K7a1, approved by the orchestrator through R4, 2026-12-14): the button is `Button.Style.LINK` at its natural width, no longer a filled `SECONDARY` full-width bar.**
  Admissibility: `withBackAction` is a day old (K3c), unpublished and has no consumer outside this epic (`MasterDetailTemplate` and `MasterDetailsEndToEndTest`), so no existing output changes and no API is
  added (criteria 1 and 4 untouched; the details content of a MasterDetails with a back action is the only output that changes). **Natural width needs a wrapper, found by the browser guard:** a direct
  child of a vertical `Stack` (`vstack`, a flex column) stretches to the cell width, so the button sits in a horizontal `Stack` (`hstack`, a flex row) of its own inside the vertical one (gap 0; the empty
  `Text` below it still gives the room). Pinned by `MasterDetailsEndToEndTest` (the node's style is `link`) and in a browser by `MasterDetailTemplateChecks#testAt400...` (narrower than 0.6 of its cell, a
  transparent background) with a negative control; shown red against `SECONDARY` plus the unwrapped stack (320 of 344px, background alpha 1).
- **Selected row and record: the name link takes `text-body-emphasis`** (plan-372 slice K3c; the K3d review finding). The primary link colour measured under 4.5:1 on the stock sheet's selection
  tint (axe serious `color-contrast`, light mode). The link of the SELECTED row (`tr.table-active`) or record (`bg-body-tertiary`) and only that one adds the Bootstrap utility `text-body-emphasis`
  (`Button.tsx` through the client-only `SelectedRowContext` that `Table.tsx` provides around the cells of a selected row; `TableRendererImpl#renderCellContent` writes the same token). No node field
  and no API changed: a table without a selected row, and every link in it, is byte-identical (`Table.test.tsx`, `TableStaticRenderTest#testOnlyTheLinkOfTheSelectedRowTakesTheBodyEmphasisClass`).
  Guarded in a browser on every sheet and mode at 1280 and 400 with a negative control (`TableChecks`, `TableStackedChecks`: contrast at least 4.5:1, measured MODERN, TABLER and stock).
- `Stack.withWrap(boolean)` (plan-410 slice L1, kanban `0a162117`, epic `8c7eb939`; `NodeStudioPoC` plan-404 found no wrapping horizontal container). Additive: a
  horizontal stack lets its children continue on a further line instead of overflowing sideways, for a row of chips, badges or buttons whose number or length is not
  known in advance. **Criterion 2b:** `StackNode` gains `wrap`, a `Boolean` that is `@JsonInclude(NON_NULL)` and written ONLY for `true` (the `setWrap(false)` stores
  nothing), so the node of a stack that never asked, or asked for `false`, is byte-identical (`StackImplTest#testWrapIsAbsentFromTheNodeAndTheJsonUnlessAsked`).
  **Criterion 2a, on both renderers:** the static `StackImpl` HTML renderer and `Stack.tsx` add Bootstrap's `flex-wrap` only for `wrap == true` AND a horizontal stack
  (a vertical stack ignores it on both, written on the javadoc); the default markup is pinned on both (`StackStaticRenderTest#testAStackThatNeverAskedForWrappingRendersAsItAlwaysDid`
  and the new `Stack.test.tsx`, whose default strings were captured from the unchanged `Stack.tsx` before the change). Criterion 3: boolean, no enum. Criterion 4: the class
  is the renderers' own and no class string is exposed. It survives templating (`StackImplTest#testWrapReachesTheNodeAndSurvivesTemplating`); the parity case `StackNode#wrap`
  is BOTH (selector `div.flex-wrap`). Measured in a real browser (`LayoutOptionsChecks`, MODERN, TABLER and stock, 400 wide): twelve badges in a wrapping stack sit on 3 lines
  and the card body does not scroll (`scrollWidth` 366 = `clientWidth` 366), the same stack without the option stays on one line and on MODERN and stock overflows its card body (`scrollWidth`
  759 to 767); on TABLER, whose `.badge` has `overflow: hidden`, the one-line row is squeezed instead and its badge texts are cut (the wrapping stack keeps every badge whole); the page never overflows.
- `Card.withHorizontalScroll(boolean)`, default `true` = today (plan-410 slice L1, kanban `0a162117`). Additive: with `false` the body of the card is not a sideways scroller
  (`.card-body { overflow-x: auto }` in `custom.css` has no recorded rationale and plan-277 kept it because dropping it "changes wide-content scrolling for every app", so the
  default stays). **Criterion 2b:** `CardNode` gains `horizontalScroll`, a `Boolean` `@JsonInclude(NON_NULL)` written ONLY for `false`, so absence means the default `true`
  (`CardImplTest#testHorizontalScrollIsAbsentFromTheNodeAndTheJsonUnlessSwitchedOff`; the card's templating copy used to rebuild through a constructor that drops several
  fields, so the copy now carries this one explicitly, `testHorizontalScrollFalseReachesTheNodeAndSurvivesTemplating`). **Criterion 2a, on both renderers:** `Card.tsx` and
  `card.html` write the framework-owned hook class `react4j-card-no-hscroll` on the card root, only for `false` (after `h-100`, `card.html` keeps its literal first text so no
  whitespace moves); ONE rule in `custom.css` (the tracked copy is `react4j-core-ui/src/main/react/public/css/custom.css`) gives that card's body `overflow-x: visible`
  (`.card.react4j-card-no-hscroll > .card-body`). Pinned by `Card.test.tsx` (default markup captured before the change), `CardStaticRenderTest#testHorizontalScrollFalseAddsTheHookClassAndTheDefaultIsUnchanged`
  and the parity case `CardNode#horizontalScroll` (BOTH). **Known limit, measured and written on the method:** a full-height card (`withFullHeight(true)`) has
  `overflow-y: auto` on its body (`Card.css`), and CSS computes a visible `overflow-x` next to a non-visible `overflow-y` to `auto`, so the option cannot remove that card's
  scroller; `clip` and `hidden` are deliberately not used (no silent clipping). `CardScrollChecks` (MODERN, TABLER, stock, 1280) measured: default body `overflow-x: auto`; with the
  option `visible` and the content really wider than the card (a 2000 pixel wide container: `scrollWidth` 2016 to 2024 in a `clientWidth` of 1230, its content painted beyond the card edge); full height,
  with and without the option, `overflow-x: auto` and `overflow-y: auto`. The dropdown-in-card overlay guards (`ModernThemeIT`, `TablerThemeIT`) and `ContentFitChecks` stayed green.
- `GridContainer.Cell.withVerticalAlignment(GridContainer.VerticalAlignment)` with `enum VerticalAlignment { TOP, CENTER, BOTTOM, BASELINE, STRETCH }` (plan-410 slice L1, kanban
  `0a162117`). Additive; `null` or never calling it places the cell as before. **Criterion 2b:** `GridContainerNode.CellNode` gains `verticalAlignment` (the member name),
  `@JsonInclude(NON_NULL)`, ABSENT unless asked (`GridContainerImplTest#testTheSerialisedDefaultCellCarriesNoVerticalAlignment`). **Criterion 2a:** `Cell.tsx` `cellClassName` adds the
  class after every other one, a cell that does not ask renders byte for byte as before (`Cell.test.tsx`, default pins existed already); the static render is STRUCTURAL like
  `hiddenFrom` (it writes no cell wrapper for the class to sit on), classified so in `RendererFieldParityClassification` with a javadoc-citing reason and pinned for every member by
  `GridContainerStaticRenderTest#testVerticalAlignmentDoesNotChangeTheStaticOutput`. **Criterion 3, the one that applies:** every member maps through ONE total client function
  (`verticalAlignmentToken` in `Cell.tsx`: TOP `align-self-start`, CENTER `align-self-center`, BOTTOM `align-self-end`, BASELINE `align-self-baseline`, STRETCH `align-self-stretch`;
  an unknown name adds nothing), pinned over all members in `Cell.test.tsx`, and `GridContainerImplTest#testTheVerticalAlignmentVocabularyIsTheOneTheClientMapsTotally` pins the Java member
  list so a new member (and a member carried wrongly, by name) fails there. Criterion 4: no CSS vocabulary. **What BASELINE does, measured (decision D-3 of plan-410, by the invoking orchestrator
  through R4):** it aligns the first LINE baseline of each cell; a Bootstrap button carries `.btn { vertical-align: middle }`, so its own text sits about 2 px off that line, while a badge sits on
  it. Text baseline of a badge against that of a button in the next cell at 1280 (`LayoutOptionsChecks`, text range top + `fontBoundingBoxAscent`): without the option 9.6 px MODERN, 12.0 px TABLER (Tabler's 14px button),
  10.0 px stock; with BASELINE on both cells 1.6, 1.5 and 2.0 px. The check asserts the before value is at least 8 px and the after value at most 2.5 px on every sheet; the computed `align-self`
  is `baseline` on every sheet, so Tabler redefines nothing here. No `d-flex` and no further CSS was added to close the last 2 px (an option the orchestrator declined).
- `Dropdown.withScrollableMenu(boolean)` (plan-410 slice L2, kanban `2c94e1ca`, epic `8c7eb939`; `NodeStudioPoC` plan-404: an opened menu with many items ran off the screen). Additive: the
  opened menu gets a maximum height within the viewport and scrolls inside itself, in both presentations (`BUTTON`, `NAV`); `SplitButton` (its own node and `.tsx`) and the table
  row-action menu (a fixed popper) are NOT changed (listed as not done). **Criterion 2b:** `DropdownNode` gains `scrollableMenu`, a `Boolean` `@JsonInclude(NON_NULL)` written ONLY for `true`
  (`setScrollableMenu(false)` stores nothing), so the node of a dropdown that never asked is byte-identical (`DropdownImplTest#testScrollableMenuIsAbsentFromTheNodeAndTheJsonUnlessAsked`); the
  templating copy carries it (`testScrollableMenuReachesTheNodeAndSurvivesTemplating`, both presentations). **Criterion 2a:** `Dropdown` registers ONE render surface, the client `Dropdown.tsx` (no
  `NodeRenderType.HTML` renderer, so the parity guard inventories no `DropdownNode` field and no case applies); `Dropdown.tsx` passes the framework-owned hook class `react4j-dropdown-scroll-menu` as the
  root `className` of react-bootstrap's `DropdownButton` / `NavDropdown` only for `true` (`undefined` otherwise, so the root classes stay exactly `dropdown` and `nav-item dropdown`, pinned by
  `Dropdown.test.tsx` from the unchanged component), and ONE rule in `custom.css` (`.react4j-dropdown-scroll-menu > .dropdown-menu`, tracked copy under `react4j-core-ui/src/main/react/public/css/`) gives the menu
  `max-height: min(24rem, 40vh)`, `overflow-y: auto` and `overscroll-behavior: contain`. The warm-start hypothesis was checked by jest first: both components put the root class on the dropdown root and
  the menu is its direct `.dropdown-menu` child. **Why 40vh:** popper flips a menu that does not fit below its toggle to above it, and a toggle anywhere in the viewport has at least about half of it free on
  one side, so a menu of at most 40% fits on that side. Criterion 3: boolean, no enum. Criterion 4: no class string in the API. Not for a short fixed menu; the javadoc says when to use it. Measured in a real
  browser (`MenuAndHeadingChecks`, MODERN, TABLER and stock, 1280x800 and, in a card, 400x900; 18 items): the menu is 318 to 320px tall at 1280x800 (computed `overflow-y: auto`, `scrollHeight` 800 to 808),
  lies inside the viewport, every edge midpoint is reachable, the last item scrolled to is reachable and clicking it runs its handler; the same control menu without the option is 800 to 808px tall and
  ends 1300px down a 800px viewport. The dropdown-in-card overlay guards (`ModernThemeIT`, `TablerThemeIT`) stayed green.
- `Heading.withVisualLevel(Heading.Level)` (plan-410 slice L2, kanban `2c94e1ca`). Additive: the heading keeps its semantic level (`withLevel(H1)` stays an `h1`) and is drawn like another level through
  Bootstrap's `.h1` to `.h6`; `null` or never calling it means the look of its own level. For a standalone heading whose size must differ from its level; **for the structure of a screen nest `Section`s
  instead of choosing sizes** (the `/react4j-ui` rule, written on the method; the skill itself is user-owned and not edited here). **Criterion 2b:** `HeadingNode` gains `visualLevel`, an `Integer` (1 to 6,
  the member's `level()`) `@JsonInclude(NON_NULL)`, absent unless asked (`HeadingImplTest#testVisualLevelIsAbsentFromTheNodeAndTheJsonUnlessAsked`), carried through the templating copy.
  **Criterion 2a, on both renderers:** `Heading.tsx` (through the exported total function `visualLevelClass`) and the static `HeadingImpl` HTML renderer write `class="h<n>"` only when the field is set; the
  default markup is pinned on both (`Heading.test.tsx`, captured from the unchanged component; `HeadingStaticRenderTest#testAHeadingThatNeverAskedForAVisualLevelRendersAsItAlwaysDid`, every level). The parity case
  is `HeadingNode#visualLevel` (BOTH, selector `h1.h4`). **Criterion 3, the one that applies:** every `Level` member reaches the node as its number and both renderers map the number to its own class
  (`HeadingImplTest#testTheLevelVocabularyIsTheOneTheRenderersMapTotally` pins the member list and fails naming a member that is carried wrongly, `Heading.test.tsx` and
  `HeadingStaticRenderTest#testAVisualLevelAddsTheClassOfEveryLevelMemberAndKeepsTheElement` pin the class per member, naming it). Criterion 4: the class is the renderers' own, no class string in the API.
  **Tabler redefines utilities, so the property was measured on the computed style** (`MenuAndHeadingChecks`, 1280 and 400, all three sheets): the h1 with visual level H4 has the computed font size and weight of a
  plain h4 and differs from a plain h1 (MODERN and stock 24 against 40px at 1280, 21.6 against 28 at 400 through Bootstrap's responsive sizing; TABLER 14 against 24 at both widths).
source text and a camel-case `key()`, and resolves through `LocalizedTextResolverService` against the fixed location `react4j/label/<MEMBER>` (so the translation key, `react4j.label.<MEMBER>.<hash>_...`,
never depends on the screen), with English always the source locale. Members today: `SKIP_LINK`, `TOGGLE_NAVIGATION`, `BUSY` (root frame, resolved in `react4j-core`) and ten `DIAGRAM_*`
(`DiagramViewerImpl`, resolved only for an interactive viewer into `DiagramViewerNode#labels`) and `SHOW_PASSWORD` / `HIDE_PASSWORD` (`InputFormElementImpl`, only for an input with a visibility toggle).

**A future component adds a label like this** (K4 did, with `SHOW_PASSWORD` and `HIDE_PASSWORD` in `InputFormElementImpl`, resolved one by one with `FrameworkLabel#resolve` into `showLabel` / `hideLabel`): (1) add a member to `FrameworkLabel` with the exact English text and a `key()`; (2) resolve it
in the component's renderer, `FrameworkLabel.resolveAll(getTextResolver(), MEMBER, ...)` for a `labels` map on the node (null-safe: a hand-constructed test context has no resolver and yields no map),
or `MEMBER.resolve(resolver)` for one value; (3) add the node field (`@JsonInclude(NON_NULL)`, so a node that never asks is unchanged) and classify it in the parity guard (STRUCTURAL where the
static render has no such control); (4) read it on the client with `I18nRenderer.renderLabel(value, "<English>")` (see `react4j-core-ui/CLAUDE.md`); (5) extend `FrameworkLabelTest` (the pinned English)
and add the string to the German test provider of `FrameworkLabelsGermanProviderEndToEndTest` if it is to be seen translated. **Never hard-code English on the client alone**: a translation provider
could not reach it. Criterion 2a holds: without a translation the value is the English source, so the rendered DOM is byte-identical (pinned by `FrameworkLabelPins.test.tsx`).
This is internal: no new public API. Tests: `FrameworkLabelTest`, `DiagramViewerImplTest` (labels carried per viewer kind, resolved under `react4j/label`).

## Published API and `internal` types (plan-320 S8 and S26, kanban fd9f338f and cdeb180d)

No public type outside an `internal` package names an `internal` type on a public or protected member. `PublicApiInternalTypeExposureTest`
ratchets it: any such mention fails the build unless the mentioned type is on the test's `ALLOWED_EXPOSURES` map (exposed type to a reason
naming the tracking card), and a stale entry fails too. **The allowlist is empty** (plan-320 S26 removed the last nine entries): add an
entry only with a reason that names a tracking card, never to get a build green. With the map empty the stale-entry and reason checks have
nothing to examine on the real data, so three control tests feed the same check functions a synthetic allowlist and show each able to fail.

Moves done by plan-320 (a package move is breaking for an explicit importer or implementor; accepted at 1.0.0-SNAPSHOT because the
guideline gives `internal` importers no compatibility claim; lambda callers are source-compatible):

| Type | From | To |
|---|---|---|
| `EventHandler` (S8) | `service.internal.handler.domain` | `domain` |
| `DataEventHandler` | `service.internal.handler.domain` | `domain` (beside `EventHandler`) |
| `Target`, `EventBody`, `DataWithContext` (the client-event wire model of `POST /ui/event`) | `service.internal.handler.domain` | `domain.raw` (beside `Node`) |
| `Handler`, `UIContextDataNode` | `service.internal.nodes.handler`, `service.internal.nodes.context` | `domain.raw` |
| `I18nTextValue` | `service.internal.nodes.i18n` | `domain.i18n` |
| `LocationAwareTextResolver` (was nested in `LocalizedTextResolverService`) | `service.internal.service` | `domain.i18n`, now a top-level interface |
| `AbstractUploadChannel` | `component.form.upload.internal` | `component.form.upload` (it is the superclass of the public `FileChannel` and `ByteArrayChannel`) |
| `CustomUIComponentFactory` | `domain.support` | `service.internal.component` (beside `ComponentContext`; only `internal` code implements or calls it) |

`ResponseBody` and `TargetNode` stay in `service.internal.handler.domain`. The `@Import` targets of `EnableReactUI`,
`EnableReactUIContentProvider`, `EnableReactUIRepository` and `EnableReactUIDataGridRepository` stay in `internal` on purpose: an annotation
attribute is not a signature a caller names (consumers write `@EnableReactUI`, never the configuration class).

**`Form.FormElement` declares no `render`.** The rendering contract (`render(RenderingProcessor, Location)` returning the internal
`FormElementNode`) lives on `component.form.internal.element.RenderableFormElement`, implemented by `AbstractFormElementImpl`, so every element
the framework creates satisfies it. `FormImpl#add(FormElement)` refuses, at once and with an `IllegalArgumentException`, an element that does
not implement it, and `FormData` stores `RenderableFormElement`, so the form renderer has no cast that could fail. Breaking only for a
hypothetical foreign `FormElement` implementer (none exists in the workspace). Pinned by `FormImplTest` and
`FormRendererImplTest#testRenderRendersEveryStoredElementThroughTheRenderableContractInOrder`.
## NavigationBar dropdowns (plan-277 section 8, kanban bcfd7e44)

`NavigationBar#addDropdown(Consumer<NavigationBarDropdown>)` adds a toggle with a menu of `NavigationBarEntry` items beside the plain
`addEntry` entries; entries and dropdowns share one list in insertion order, and a dropdown's items are the same implementation as
the bar's entries (text, link, linked locator, linked component, active, disabled behave identically). The node contract the client
codes against: `NavigationBarNode.Entry#dropdownEntries` is `null` on a plain entry and a (possibly empty) list on a dropdown, whose
`text`/`active`/`disabled` describe the toggle and whose `link`/`linkedId` are `null`; one level only (an item is a plain entry). The
static HTML template renders a dropdown as `li.nav-item.dropdown > a.nav-link.dropdown-toggle + ul.dropdown-menu > li > a.dropdown-item`;
plain entries render as before. Plan-320 S3a made the static render follow `NavigationBar.tsx` for entries, toggles and items alike: `active` /
`disabled` classes, `target="_blank"` only when the href is the external link (a linked locator wins the href and gives `_self`), and no `href`
attribute when neither is set (the rules are written once on `NavigationBar.NavigationBarEntry`). Tests: `NavigationBarImplTest` (API to node, JSON
shape) and `NavigationBarStaticRenderTest`; the React half is `NavigationBar.test.tsx` in `react4j-core-ui`.

## Testing note

`FileUploadFormElementImplTest` covers the node-rendering contract (algorithmic, zero Spring context, zero
mocks - a fake `UploadChannelRegistry`/`EventHandlerRegistry` in place of Spring beans). The property that
the *unbuffered* transport actually avoids a temp file spill, against a real servlet container, is proven in
`react4j-ui-test` (`UnbufferedUploadTransportEndToEndTest`) rather than here - this module has no embedded
servlet container on its classpath and does not need one for what it owns (the node/builder contract, not the
HTTP transport).

## Known defect classes

Recorded by the orchestrator, keyed by the property that was violated, not the symptom. Look up a new defect here by its property before diagnosing it.

| Class (property) | Occurrences | Guard | Status |
|---|---|---|---|
| A node field is honoured identically by every renderer the component registers (static HTML and React). The two renderers are independent hand-written implementations with nothing comparing them, so a field wired on one side only passes every test. | plan-262 Breadcrumb linkedId (React ignored it); df581d4c NavigationBar linkedId (fixed by plan-277); plan-320 S3 sweep 2026-10-19: Breadcrumb link/linkedId precedence and href="null", NavigationBar active/disabled/target (fixed here); 7 more components with 17 field-level gaps plus 4 undocumented structural ones (kanban card 3277cf97). **Resolved by plan-320 S13 (card 3277cf97), per item (A = static side now honours the field, pinned by a `*StaticRenderTest` in `react4j-core` shown red first and with a pin of the unset output taken before the change; B = written into the public javadoc as structural):** Card featuredTitle/subTitle/header/footer/image/adjust/fullHeight/ariaLabel A; Jumbotron fullWidth A; UnsortedList enableBulletPoints A (second template `unsorted_list_with_bullets.html`); GridContainer unlimitedColumns A (class only, it selects nothing statically) and Cell column span B; ScrollbarContainer announcedUpdates A and scrollToBottomOnUpdate B; Table size A and the wrapper of the DEFAULT options (responsive, no size) B; Anker title A; Pagination.onClick B, Alert.dismissible B, ListView (element rendered once, not per row) B. **Card title placement (card 5f4d3f62), resolved by plan-320 S16 as an accepted deviation:** the static Card put the title in an `h5.card-header` bar carrying the locator id on every card, where `Card.tsx` puts the title in an `h4.card-title` in the body and the locator on the root; the static default was changed to match the React renderer (see the "Accepted deviation from criterion 2a ... card `5f4d3f62`" entry under the standing policy). **Card class attributes (cards 45da782b and 21da417b card.html item), resolved by plan-320 S19 as a second accepted deviation:** the static Card wrote the JSX name `className=` on its root and body (inert in HTML) and no class on the inner body; it now emits `card`, `card-body` and `card-inner-body` as `Card.tsx` does (see the "Accepted deviation ... cards `45da782b` and `21da417b`" entry). The two departures from "all field items are A" are Cell column span and the Table default wrapper: both have no unset state, so honouring them would change the output of every existing grid or table (criterion 2a). | Guarded (plan-320 S28, kanban fb604efe) by `RendererFieldParityGuardTest` in `react4j-core`: every serialised property of every node class with a static HTML renderer is classified BOTH / STRUCTURAL / BASELINE / KNOWN_STATIC_DIVERGENT, a BOTH key has a case (the component built with and without the field plus one selector that must show in the output of the first only), the static half is checked there on the real renderer, and the node JSON of every case is committed as `react4j-core-ui/src/main/react/src/parity/renderer-field-parity-cases.json` for the jest half over the real React renderer. How to classify a new field and the capture command: "Renderer field parity guard" in `react4j-core/CLAUDE.md`. Per-component static render tests and jest remain. Coverage at the change: 29 of 306 properties compared (all of Breadcrumb, NavigationBar entries and Card, the S13 fields except the documented structural ones), 33 STRUCTURAL, 69 BASELINE (the ratchet), the universal ones by rule. | third+ occurrence; guarded for the compared fields, the BASELINE ones are not yet compared; the instances of card 3277cf97 are resolved (plan-320 S13) |
| A component's templating copy (`asTemplateProvider()` -> a multi-arg `*Impl` constructor) carries every field its node writes. A field wired only into the one-arg constructor and `render()` compiles, passes a builder test, and silently reverts to its default when the component is templated (a list-row template). | The memory entry `react4j-impl-thread-builder-field-through-astemplateprovider-constructor` (earlier occurrence); plan-410 L1, 2026-12-18: `CardImpl`'s templating copy drops `fullHeight` and `ariaLabel` (pre-existing, found while carrying `horizontalScroll`; not fixed). | Per field only: each new field gets a `...SurvivesTemplating` test (plan-410 L1/L2 did this for `wrap`, `horizontalScroll`, `verticalAlignment`, `scrollableMenu` and `visualLevel`). There is no guard over all fields. | Second occurrence. A fix-at-the-source slice is proposed and not scheduled (plan-410 F-1): a guard that builds every component with every field set, templates it, and compares the node JSON. |

**Template trap (plan-320 S13).** The static HTML templates under `render/templates/html` go through FreeMarker with its default whitespace stripping,
and an FTL tag or `${}` before the FIRST text of a template changes how the indentation of the `#list` lines below it is stripped (the first list item loses
an extra tab it has with a text-first template). So adding a conditional to line 1 of `unsorted_list.html` or `table.html` changes the whitespace of every
existing list or table, which criterion 2a forbids; those two choose a second template or wrap the rendered string in Java instead. Pin the complete unset
output before touching a template. Also visible there and deliberately left alone: `container_grid.html` writes the glued class `container-fluidpage-content` (kanban 21da417b).
`card.html` obeys the trap: its line 1 still starts with the literal text `<div` (the class is built inside the tag with `<#if fullHeight>`), which is
how plan-320 S19 fixed its `className=` without shifting any whitespace.
  **`Table.withStackedFullWidthColumns(int... columnIndexes)`** (plan-372 K9 fix round 3, kanban `ee9f09a0`, section 39). Additive; **zero-based** column indexes, counted in the order of `withColumnTitles(...)`: column 0 is the record's title line (it already has the full width, so declaring it changes nothing) and the fourth title is index 3. An index outside the table or a negative one is silently ignored, so a one-off index marks the wrong column or none. There is no `withColumnVisible` on `Table`, hence no comparison. Under `withStackedBelow` each listed column's label and value span the whole width of the record (`col-12`) instead of sharing a half-width slot; every other field keeps its slot, and the table form is unchanged. `TableNode.OptionsNode#stackedFullWidthColumns` is STRUCTURAL in `RendererFieldParityClassification` (the static render never stacks). `MasterDetailTemplate` declares its email column. Related, same slice: a SUMMARY section with an odd number of tiles renders the last tile `col-12` (`SectionRenderer.Look#lastItemExtraClasses`, `Section.tsx#lastSummaryItemClass`), and `DescriptionList` uses `row gx-0` with `text-break` terms and values.
