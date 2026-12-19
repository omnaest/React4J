# react4j-core-ui

The browser client of React4J (Maven groupId `org.omnaest.react`; the Java packages are
`org.omnaest.react4j`): the TypeScript/React renderer
(`src/main/react/src/renderer`) and the `Backend`/`InFlightTracker` wrapper around Axios
(`src/main/react/src/backend`) that talks to `react4j-core`'s `/ui`, `/ui/event` and `/ui/upload*`
endpoints. Built as a CRA bundle into this module's own `src/main/resources/public/` and packaged in
this module's jar under `public/` (not into `react4j-core`'s jar); it reaches consumers transitively
through `react4j-core`, which depends on this module.

**That `src/main/resources/public/` tree is a build output and is NOT tracked by git** (kanban 4ac58fe4, plan-320 S22; root `.gitignore`). `mvn clean` deletes it (`maven-clean-plugin` fileset; since plan-372 R3-X the `remove-previous-static-bundles` execution of the same plugin also deletes `src/main/resources/public/static` and `target/classes/public/static` in phase `initialize` of every build, so only the current content-hashed bundle ships) and every build regenerates all of it: `npm run build` writes `src/main/react/build`, which `maven-resources-plugin` `copy-resources` copies into `src/main/resources/public` and `target/classes/public`. Its sources are `src/main/react/src` and the tracked CRA `src/main/react/public` (`index.html`, `custom.css`, Font Awesome, icons, web fonts); the content-hashed `static/**` names are emitted by the build. A fresh clone therefore has no such directory until `mvn package`/`install` runs, and a changed `package.json` needs only a rebuild, no regenerated bundle to commit. Do not edit files under it.

## Build / test

From `src/main/react`:

```cmd
npm test    -- react-scripts test (Jest + React Testing Library)
npm run build -- react-scripts build (also the only real TypeScript compile/type-check in this module)
```

`npm test` in CI mode (`CI=true` env var, or `--watchAll=false`) runs once and exits; interactively it
watches. See the in-repo comment on `react4j-core-ui-jest-use-npm-test-and-run-build-for-tsc` (Jest
memory) for why automocking `Backend`/axios needs an explicit factory mock rather than
`jest.mock(path)` with no factory - axios's real ESM build is not transformable by CRA's default Jest
config.

`mvn install` on this module now runs the jest suite in the Maven `test` phase (`npm test -- --watchAll=false`, execution
`npm test` in the pom); `-DskipTests` or `-Dmaven.test.skip=true` skips it, and a red jest test fails the build.

The Bootstrap stylesheets are **not** in the bundle any more: the `prebuild` npm script (`scripts/build-theme.js`, Sass
1.105) compiles `src/theme/react4j-modern.scss` into `public/css/theme/` (modern plus a stock `bootstrap.min.css`), and
`react4j-core`'s `IndexHtmlController` links one of them (see "Theme" in its CLAUDE.md). `src/main/react/.npmrc` sets
`legacy-peer-deps=true` because `npm install` otherwise aborts with ERESOLVE (react-scripts 5 peers TypeScript 3/4, the
project uses 5); the Maven `npm install` execution relies on it.

The same `prebuild` script also builds `public/css/theme/react4j-tabler.css` (plan-277): Tabler 1.6.1 (`@tabler/core`, exact pin in
`package.json`, MIT) compiled from its **Sass sources only** through the wrapper `src/theme/react4j-tabler.scss` (which also holds the few
React4J adjustments, each with the defect it fixes), then PostCSS renames the custom properties from `--tblr-*` to `--bs-*`
(`postcss-prefix-custom-properties`), autoprefixer runs, and a banner with the MIT notices is prepended. This pipeline is separate from the
modern one, whose output (`react4j-modern.css`, `bootstrap.min.css`) must stay byte-identical. The build **fails** (non-zero exit, no CSS) on:
a Sass source loaded from outside `@tabler/core/scss` and `src/theme` (`assertTablerSourcesOnly`, keeps `dist/libs` and its non-MIT plugins
out); forbidden text in the output (`fonts.googleapis`, `fonts.gstatic`, `apexcharts`, `dist/libs`) or a custom property outside `--bs-`
(`assertTablerOutput`); a Tabler package not declaring MIT. The licences are reproduced in the repository's `THIRD-PARTY-NOTICES.md`, which the
`copy-third-party-notices` execution of this module's pom copies into the jar as `META-INF/THIRD-PARTY-NOTICES.md`. To update Tabler see the
README of the repository ("How to update Tabler"). `public/css/custom.css` is loaded AFTER the theme sheet, so its `.card-body { position:
static }` (equal to Bootstrap's default, needed because Tabler makes `.card-body` `position: relative`) wins on every preset. The same sheet holds .card-body:has(.dropdown-menu.show) { overflow: visible } (plan-277 F1), which lets an open dropdown menu leave its card on every preset.

## Font Awesome Icon stylesheet (plan-277 section 8, kanban bcfd7e44)

`Icon.tsx` emits `<i class="fas fa-<key>" aria-hidden="true">` (or `role="img" aria-label="..."` with a label; plan-372 K6), through the one function
`renderIconElement` that the Button, Dropdown-toggle and form-button icon slots also call (`renderSlotIcon(key, textFollows)`: spaced by `me-2` only when visible text follows, so an icon-only control holds the bare glyph and it sits centred), and which only renders with Font Awesome's own stylesheet. `public/css/fontawesome-free-all.min.css` is the file
`css/all.min.css` of `@fortawesome/fontawesome-free@5.13.0`, byte-identical (SHA-256 `876D023D...D84`, licence and hashes in the repository's
`THIRD-PARTY-NOTICES.md`), linked from `public/index.html` ahead of `color.css`/`custom.css`. It sits directly in `public/css/` so that its
`url(../webfonts/...)` resolves to the shipped `public/webfonts/` (a sub-directory would not resolve). It defines class selectors only (`.fa*`, `.sr-only`,
`.sr-only-focusable`, `:root .fa-flip-*`/`.fa-rotate-*`), `@font-face` and the `fa-spin` keyframes: no element selector and no custom property. Do not edit
it; update it by replacing it with the file of the new package version. Guard: `ShowcaseCoverageChecks.testEveryStandardIconRendersARealGlyphFromTheFontAwesomeFace`
(the face is `loaded`, every `StandardIcon`'s `::before` is a private-use glyph in `Font Awesome 5 Free` with a non-zero rendered width); without the link
the page has no such face at all. Only the stylesheet and the 15 `public/webfonts/` files of Font Awesome ship: the package's unused `svgs/` icon files (1,591) were
removed in plan-277 section 9 (nothing referenced them; the three `fa-*-*.svg` files in `webfonts/` are SVG web fonts, kept).

## File upload: two client-side transports

`FileUpload.tsx` renders one `<input type=file>` regardless of which transport the server rendered for
this element - the element's `FileUploadFormNode.uploadUrl` and `.unbufferedTransport` (mirroring the
server's `FormFileUploadNode`, see `react4j-core-components/CLAUDE.md`) decide which `Backend` method
is called on file selection. See `react4j-core/CLAUDE.md` for the full server-side mechanism and
`react4j-core-components/CLAUDE.md` for the node/builder contract; this file records what the CLIENT
must get right, because both traps below are silent when missed - no compile error, no obvious runtime
error, just a corrupted or (worse) unprotected upload.

- **`unbufferedTransport` absent/false -> `Backend.uploadFile(...)`.** Unchanged: builds a `FormData`,
  posts `multipart/form-data` to `uploadUrl` (`ui/upload`).
- **`unbufferedTransport === true` -> `Backend.uploadFileRaw(...)`.** Posts the raw `File` itself as
  the request body - no `FormData`, no wrapper, no base64 - to `uploadUrl` (`ui/upload/raw`), with
  `X-Upload-Id` and `X-Filename` as headers and the file's own media type as `Content-Type`. Both
  methods increment/decrement the shared `InFlightTracker` around the request, in `finally`, so a
  failed round trip still settles the page-level busy indicator - preserve that if either method is
  ever touched again.

### Trap (a): `Content-Type` must never end up as a form content type

A `File.type` reported by the browser is routinely **empty** for an unrecognised extension. Left
unset, the HTTP client (or the server it talks to) is free to fall back to a default - and
`application/x-www-form-urlencoded` is exactly the one content type Tomcat parses into request
*parameters* even though it never runs its multipart resolver. Any filter or interceptor that reads a
request parameter would then consume the raw body before `FileUploadController#uploadFileRaw` ever
sees it, silently defeating the whole point of the unbuffered transport - the failure is invisible:
no exception, no log line, just an empty/corrupt upload. `Backend.uploadFileRaw` closes this by always
sending an explicit `Content-Type`: `file.type || "application/octet-stream"`, never left to a
default. Pinned by `Backend.uploadFileRaw.test.ts` (empty-`file.type` case).

### Trap (b): percent-encoding and `URLDecoder` disagree about `+`

`FileUploadController` decodes `X-Filename` with Java's `URLDecoder.decode(value, UTF_8)`, which turns
a **literal `+` into a space** - that is `application/x-www-form-urlencoded` decoding semantics, not
generic percent-decoding. `encodeURIComponent` is compatible: it escapes `+` to `%2B` and a space to
`%20`, so both round-trip correctly. **`encodeURI`, or sending the filename raw, is NOT compatible** -
either would leave a literal `+` in the header, and the server would silently turn it into a space,
corrupting any filename containing one. `Backend.uploadFileRaw` always encodes with
`encodeURIComponent(file.name)`. Pinned by `Backend.uploadFileRaw.test.ts` over two filenames: one
containing a space, one containing a literal `+`.

## Server push client (plan-363 S2, opt-in by node)

The browser half of `react4j-core`'s server push (wire and server: "Server push" in `react4j-core/CLAUDE.md`). `src/push/PushClient.ts`
is a page-level singleton that stays dormant until a push component mounts: `StreamingText.tsx` (`STREAMINGTEXT`) and
`PushRerenderingContainer.tsx` (`PUSHRERENDERINGCONTAINER`) call `PushClient.activate()` in `componentDidMount`, which takes the page's view id
from `PageId` (minted once per page, push or not: "Page id on every UI request" below) and opens
ONE `EventSource` on `BackendUri.URI_UI + "/push?view=<id>"`; that view IS the page id, which every UI request carries as `X-React4J-View` (plan-409;
`PushViewHeader` is retired). A page without a push node opens no stream, but its requests carry the header all the same (plan-363's "no header
without a push node" property is superseded).

- **Text** is page-local state in `PushClient`, keyed by name, not component state and not the redux store (the parity jest renders without a
  `Provider`), so it survives a re-mount of the component and of its ancestors. `StreamingText` shows the pushed text of its name, or the node's
  `text` while nothing was pushed for it; the first pushed text replaces the node's text (`appendText` appends to the pushed text, which starts
  empty). Rendered as a text node in a `<span>` with an inline `white-space: pre-wrap` (no class: see the theme-sheet defect class below).
- **Containers** register (name, refresh) while mounted. `rerender(name)` and every heal call `Backend.getUISubNode(target)` and dispatch the node
  with `updateNodeAction`, connected exactly like `IntervalRerenderingContainer`; a failed re-fetch is caught and reported with `console.warn`.
  **Latest re-fetch wins, per container (S2b):** re-fetches of one container can overlap (the intended use rerenders at turn start and at
  turn end) and answer in any order, so each `PushRerenderingContainer` numbers its re-fetches and dispatches a response only while it is
  the most recently started one; an older response arriving last is discarded, and a failed latest re-fetch dispatches nothing (it never
  lets an older one through). Nothing is aborted or skipped, every re-fetch is still sent. The counter is per component instance, so
  containers are independent of each other.
- **Heal** (delivery is at most once): every `open` frame after the first (a reconnect, `seq` restarts) and every `seq` gap re-fetches EVERY
  mounted push container. When the EventSource gives up for good (`readyState` CLOSED, e.g. a 409/503), the client re-opens it with the same id
  after `PUSH_RECONNECT_DELAY_MS` (5 s); its own transient reconnects are left to the EventSource.
- **Trap:** the native "connection opened" event and the server's named `event: open` frame share the event type `open`; only the frame is a
  `MessageEvent` with `data` (`eventSourceStreamFactory`).
- **Tests:** the transport is injected (`PushClient.configureForTests({ streamFactory, viewIdGenerator })`, reset with `resetForTests()`), because
  jsdom has neither `EventSource` nor `crypto`. `push/ServerPush.test.tsx` drives frames through the real `Renderer`, a real redux store and the real
  `Backend` with axios mocked (its S2b block holds each `POST ui` open so the test chooses the order responses arrive in);
  `push/PushClient.test.ts` pins the production factory and the id source. A `StreamingText` in the parity jest opens
  nothing (no id can be minted in jsdom, and the factory answers null without `EventSource`).

## Section client (plan-372 K10a and K10b, kanban 0cb23ff2)

`renderer/components/Section.tsx` (node `SECTION`, dispatched in `Renderer.tsx`) renders the markup of the server's `section.html`: a `section.card` with
`aria-labelledby` (only when titled), `card-body p-3 p-md-4`, an optional header (`h2.fs-5.fw-semibold` with the server-given `headingId`, a muted subtitle, the
actions in a `d-flex flex-wrap gap-2` row) and a `vstack gap-3` content column in which EVERY child sits in its own `div.react4j-section-item`. **The client derives
nothing**: `level` and `headingId` come from the node (the server counts the enclosing sections from the render location, which this client has no notion of);
the level (the true depth, also below 3) is written as `data-level` and selects the look through `lookOf(level)`, the ONE total mapping (plan-372 K10b): level 1 the card
(`section.card`, `h2 fs-5`, `gap-3`), level 2 the inset panel (`section.bg-body-tertiary.rounded`, `p-3`, `gap-2`, `h3 fs-6 fw-semibold`), level 3 and every deeper level
the detail group (`div[role=group].border-start.border-2.ps-3`, `gap-1`, `h4 fs-6 text-body-secondary`); the server's `SectionRenderer.Look` is the same table. Pinned by
`Section.test.tsx` (complete markup per level, the clamp at 4, 5 and 9, `lookOf` totality) and the parity golden (`SectionNode#title|subtitle|headingId|level`, the level
case being a three-deep nesting). **The heading sizes are per level and per sheet:** Bootstrap's scale gives `fs-5` 20px, `fs-6` 16px (level 2 and 3 are both 16px on MODERN
and stock, set apart by weight, colour and boundary, as the user-approved section 17 table has it); Tabler redefines `fs-N`, so `react4j-tabler.scss` sizes the hook classes
`react4j-section-title` (level 1, `$h2`), `-level-2` (`$h3`, 16px) and `-level-3` (`$h4`, 14px, the body size) from its own heading variables, with the doubled-class selector
out-ranking the level 1 rule. The modern and stock sheets are untouched by it (`SectionLevelsChecks`, the heading-size check on MODERN, TABLER and stock: Page title > level 1 >
level 2 >= level 3 >= body, strict between 2 and 3 on Tabler). **Two Section-scoped rules live in `public/css/custom.css`** (each with its reason beside it): they zero the reboot
`margin-bottom` of a paragraph or table that is itself a section item, so the section gap is the only space between blocks; a table nested in a Card inside a
section keeps its margin (`SectionLayoutChecks` in `react4j-ui-test`, MODERN and TABLER).

**Roles (plan-372 K10c).** The node carries `role` (the enum name; absent for GROUP) and `lookOf(level, role)` is the ONE total mapping from (level, role) to the look
(`SECTION_ROLES` lists the names; an unknown name from a newer server renders as GROUP). A role modifies the level look and never replaces the root element, and every role
but GROUP writes `data-role`: SUMMARY flows the content as `row row-cols-2 row-cols-md-4 g-3` with each child in `div.col.react4j-section-item` (at level 1 no `card` and no body
padding); ASIDE adds `text-body-secondary small` to the content; DETAIL only marks the root; WARNING / NOTE swap the boundary for `alert alert-warning|alert-info mb-0` and the
heading for `p.react4j-section-lead.fw-bold.m-0` (no `react4j-section-title`, so Tabler's heading hook does not size it; no `role="alert"`). **One Tabler rule**
(`react4j-tabler.scss`, item 4, scoped to the hook class `.react4j-section.alert`): Tabler draws an alert's text in the variant's accent on a barely tinted surface
(2.03:1 warning and 2.83:1 info in light, 4.47:1 info in dark, measured), so the callout text takes the body colour there; MODERN and stock needed nothing (7.2:1 and
more). Pinned by `Section.test.tsx` (complete markup per role, totality over every role and level -2..12, the clamp per role, GROUP = none = unknown) and the parity case
`SectionNode#role`.

## StatTile client and Text LEAD / SMALL (plan-372 K1, kanban fcc6e0b3)

`renderer/components/StatTile.tsx` (node `STATTILE`, dispatched in `Renderer.tsx`) renders the markup of the server's `stat_tile.html`: `div.react4j-stat-tile.card.h-100` >
`div.card-body.p-3.vstack.gap-1`, an optional top row with the label (`p.react4j-stat-tile-label.text-body-secondary.small.m-0`) and the icon, the value
(`p.react4j-stat-tile-value.fs-3.fw-semibold.lh-sm.m-0`) and the caption (`p.react4j-stat-tile-caption.small.m-0` + the tone class). **The client derives nothing**: every part is
rendered only when the node carries it (the server omits unset fields), and `toneClassOf(tone)` is the ONE total tone mapping (NEUTRAL, an absent tone and an unknown name
`text-body-secondary`; SUCCESS, WARNING, DANGER, INFO `text-<x>-emphasis`; `StatTileRenderer.toneClass` holds the same table). The icon goes through the one `renderIconElement(key,
null, toneClass)`, so it is `aria-hidden`, carries the tone class and has no `&nbsp;` (a spacing class suppresses it). Pinned by `StatTile.test.tsx` (complete markup of the
full, value-only, icon-only and empty tile; the mapping over every member, absent and unknown; the tone reaching only caption and icon; text escaping) and the parity cases
`StatTileNode#label|value|caption|icon|tone`. **One Tabler rule** (`react4j-tabler.scss`, item 6, scoped to the hook class `.react4j-stat-tile-value`): Tabler's `fs-3` is 1rem
against a 14px body, so the value takes Tabler's own h1 size (24px, 1.71x the body and equal to Tabler's Page title); on MODERN and stock `fs-3` is 28px at 1280 and 23.2px at
400 (Bootstrap's responsive font sizing, 1.45x the 16px body), which is why the browser guard asks for at least 1.4x the body and at most the Page title, not more
(a value louder than the Page title inverts the hierarchy the K10a guard protects). `Text.tsx` `STYLE_CLASS` gained `LEAD` (`lead react4j-text-lead`) and `SMALL` (`small`):
Tabler's `.lead` is exactly the body size, so the hook class `react4j-text-lead` carries a Tabler-only `1.125rem` rule (item 5 of `react4j-tabler.scss`); `.small` is `0.875em` on
all three sheets. The server guard is `TextStyleThemeClassSheetGuardTest` in `react4j-core`; the browser guards are `StatTileChecks` in `react4j-ui-test`.

## EmptyState client (plan-372 K5, kanban b01805a5)

`renderer/components/EmptyState.tsx` (node `EMPTYSTATE`, dispatched in `Renderer.tsx`) renders the markup of the server's `empty_state.html`: `div.react4j-empty-state.d-flex.flex-column.align-items-center.text-center.gap-2.py-4.px-3`
holding, each only when the node carries it, `span.react4j-empty-state-icon.text-body-secondary.fs-2` around the decorative icon (`renderIconElement(key, null, "react4j-empty-state-glyph")`,
so `aria-hidden` and no `&nbsp;`), `p.react4j-empty-state-title.fs-5.fw-semibold.m-0`, `p.react4j-empty-state-text.text-body-secondary.m-0` and `div.react4j-empty-state-action.mt-2` around
`Renderer.render(node.action)`. **The client derives nothing**; it has no surface of its own and the Section or Card around it supplies the boundary. Pinned by `EmptyState.test.tsx` (complete markup of
the full, title-only and empty state, each part only when set, escaping) and the parity cases `EmptyStateNode#icon|title|text`. **Two Tabler rules** (`react4j-tabler.scss`, item 7, scoped to the hook
classes `.react4j-empty-state-icon` and `.react4j-empty-state-title`): Tabler's `fs-5` is 0.75rem, which drew the title at 12px UNDER the 14px text beneath it, and its `fs-2` (20px) would not out-size
a 20px title, so the title takes Tabler's `$h2` (20px, 1.43x the body) and the icon its `$h1` (24px). Measured (computed, at 1280 and 400, `EmptyStateChecks`): MODERN and stock icon 32px at 1280 and
24.8px at 400 (Bootstrap's responsive font sizing shrinks `fs-2`), title 20px (1.25x the 16px body), text 16px; TABLER icon 24px, title 20px (1.43x), text 14px; the muted text 7.28 to 4.96:1 (TABLER light the weakest).
The modern and stock sheets needed nothing. The floor "title at least 1.15x the body" is reachable with utilities everywhere (`fs-5` is not shrunk on a phone, unlike `fs-2` to `fs-4`).

## Grid Cell breakpoints and DescriptionList client (plan-372 K3a and K3b, kanban 08948b4b)

`renderer/components/Cell.tsx` builds the class list of a grid cell through the exported `cellClassName(node)`: `column`, then per breakpoint in ascending order `col-<bp>-<span>` from the node's
`spans` (keyed by the server's `GridContainer.Breakpoint` names), with `col-md-<colspan>` of the plain colspan standing in the md position unless `spans` holds an MD entry, then
`d-none d-<bp>-block` when `hiddenBelow` is set. `breakpointToken(name)` is the ONE total mapping (SM, MD, LG, XL, XXL to the Bootstrap infix; an unknown name gives null and adds nothing). Without
`spans` and `hiddenBelow` the class is `column col-md-N`, as it always was (pinned by `Cell.test.tsx`, captured before the change). **Bootstrap's `col-<bp>-N` is `min-width`**: below the smallest
breakpoint a cell has a span for, the cells of a row stack, which is the phone layout. `renderer/components/DescriptionList.tsx` (node `DESCRIPTIONLIST`) renders the markup of the server's
`description_list.html`: `dl.react4j-description-list.row.mb-0` with per item `dt.col-sm-4.text-body-secondary.fw-normal` and `dd.col-sm-8.mb-2` holding the rendered `content`, else the `description`
text, else nothing. The client derives nothing. Pinned by `DescriptionList.test.tsx` and the parity cases `DescriptionListNode.ItemNode#term|description`. **No custom CSS and no Tabler rule was needed**: the
measured term contrast is 4.96:1 (TABLER light) to 7.32:1 and the term is a third of the list at 1280 on every sheet (`ResponsiveLayoutChecks` in `react4j-ui-test`).

**Row keys, `hidden` and the Breadcrumb attributes (plan-422, kanban 764f2d5a).** `renderer/components/Row.tsx` wraps each rendered cell in a keyed `React.Fragment` (no DOM node, markup unchanged): the key is
`id:<identity>` when the cell node carries an `identity` (server `GridContainer.Cell.withIdentity`), else `pos:<index>`, which is the key React always gave a keyless child, so an unidentified row behaves as before
(`Row.test.tsx`: unidentified markup pinned from HEAD, the position-matching defect shown as a control, identified cells keep their DOM node, state and scroll across removal, re-add and reorder; `cellKey` is
exported). H1, checked: nothing between `Row` and the content keys by target (`Renderer.render`, `LocationAttribute` and `Cell` add no key; there is no `key={...target...}` anywhere under `src`), proven in a real
browser by `CellIdentityBrowserIT` in `react4j-ui-test`. `Cell.tsx`: `hidden: true` adds `d-none` ALONE (it wins over `hiddenBelow`'s `d-<bp>-block` and makes `hiddenFrom`'s `d-<bp>-none` redundant, so neither is
added); the content stays mounted. `Breadcrumb.tsx`: `ariaLabel` goes through `linkProps` as `aria-label`, the `tooltip` as the Item's own `title` prop (react-bootstrap's `BreadcrumbItem` spreads `linkProps` BEFORE
its `title`, so a `title` inside `linkProps` is overwritten with `undefined`); an active entry has no anchor, so neither is written. The unset markup is pinned (`Breadcrumb.test.tsx`).

## Stack wrap, Card horizontal scroll and Cell vertical alignment client (plan-410 L1, kanban 0a162117)

Three additive node fields, each absent by default so the markup of a consumer that never asks is byte for byte what it was (pinned by `Stack.test.tsx`, `Card.test.tsx` and `Cell.test.tsx`, default strings captured from the
unchanged components). **`Stack.tsx`**: `wrap === true` on a HORIZONTAL stack passes `className="flex-wrap"` to react-bootstrap's `Stack` (`flex-wrap hstack gap-N`); false, absent and a vertical stack add nothing, as the
static renderer does. **`Card.tsx`**: `horizontalScroll === false` writes the hook class `react4j-card-no-hscroll` (exported as `NO_HORIZONTAL_SCROLL_CLASS`) on the card root after `h-100`; the ONE rule that gives it meaning is
`.card.react4j-card-no-hscroll > .card-body { overflow-x: visible }` in `src/main/react/public/css/custom.css` (the tracked source; `src/main/resources/public/css/custom.css` is a build output), next to the `:has(.dropdown-menu.show)` rule it
follows. A full-height card still computes `overflow-x: auto` (its body has `overflow-y: auto`, `Card.css`), measured on MODERN, TABLER and stock. **`Cell.tsx`**: `verticalAlignment` goes through the ONE total
`verticalAlignmentToken` (TOP `align-self-start`, CENTER `-center`, BOTTOM `-end`, BASELINE `-baseline`, STRETCH `-stretch`; unknown adds nothing) and its class comes last in `cellClassName`. Tabler redefines none of them (computed
`flex-wrap: wrap`, `align-self: baseline`, `overflow-x: visible` measured on all three sheets by `LayoutOptionsChecks` and `CardScrollChecks` in `react4j-ui-test`). The parity cases are `StackNode#wrap` and `CardNode#horizontalScroll`
(BOTH); `CellNode#verticalAlignment` is STRUCTURAL (the static grid has no cell wrapper).

## Dropdown scrollable menu and Heading visual level client (plan-410 L2, kanban 2c94e1ca)

Two additive node fields, absent by default, so the markup of a consumer that never asks is byte for byte what it was (pinned by `Dropdown.test.tsx` and the new `Heading.test.tsx`, default strings captured from the unchanged
components). **`Dropdown.tsx`**: `scrollableMenu === true` passes the hook class `react4j-dropdown-scroll-menu` (exported `SCROLLABLE_MENU_CLASS`) as `className` to react-bootstrap's `DropdownButton` (BUTTON) and `NavDropdown` (NAV), which put it on the
dropdown root (`react4j-dropdown-scroll-menu dropdown`, `react4j-dropdown-scroll-menu nav-item dropdown`) next to the menu as a direct `.dropdown-menu` child; the row-actions branch ignores it. The ONE rule that gives the class meaning is
`.react4j-dropdown-scroll-menu > .dropdown-menu { max-height: min(24rem, 40vh); overflow-y: auto; overscroll-behavior: contain }` in `src/main/react/public/css/custom.css` (the tracked source), and a jest test fails when the
hook name in `custom.css` and in `Dropdown.tsx` drift apart (a renamed class on one side would be a silent no-op). 40% of the viewport because popper flips a menu that does not fit below its toggle, and at most 40% always
fits on one side. **`Heading.tsx`**: `visualLevel` goes through the ONE total `visualLevelClass` (1 to 6 to `h1` to `h6`; anything else, absent included, adds no class) and the class is written on the element of the semantic `level`
(`<h1 class="h4">`), as the static `HeadingImpl` renderer does; a `level` outside 1 to 6 still renders nothing. Tabler redefines none of `.h1` to `.h6` for this purpose: computed sizes equal those of the plain heading
of the visual level on all three sheets (`MenuAndHeadingChecks` in `react4j-ui-test`). The parity case is `HeadingNode#visualLevel` (BOTH); `DropdownNode` has no static renderer, so no case.

## Framework labels client (plan-372 A2, kanban 23676d3c)

`HomePage.tsx` (skip link text, toggle `aria-label`), `BusyIndicator.tsx` (the announced "Working") and `DiagramViewer.tsx` (the control band's and scroll region's names, the Reset text, the
"Whole diagram", "Fit (100%)" and "Custom" options) no longer hard-code their English alone: they read the node's `labels` object (server enum `FrameworkLabel`, see `react4j-core-components/CLAUDE.md`)
through `I18nRenderer.renderLabel(value, englishFallback)`, which returns the label's `DEFAULT` and otherwise today's English (a server that predates the label, a hand-built node, an empty value).
`BusyIndicator` sits outside the node tree, so `App.tsx` reads `root.labels.busy` and passes it as the `label` prop. Percentages and the `+` / `-` glyphs are not words and stay literal.
**A new framework string adds a member on the server and a `renderLabel` call here; the English fallback must equal the member's source text.** Pinned by `FrameworkLabelPins.test.tsx`: the COMPLETE
markup of the root frame (collapsed and expanded), the busy indicator and the interactive and static DiagramViewer, captured before the labels existed (criterion 2a), and the same markup with only
the label texts changed when the node carries German labels, plus the per-label fallback. The browser half is `FrameworkLabelsBrowserIT` in `react4j-ui-test`.

## Form button row and password visibility toggle (plan-372 K4, kanban 52b31e80)

Both are client-only behaviour of `Form.tsx` and `elements/Input.tsx`, driven by additive node fields (server side and admissibility: "`Form.withButtonRow()` and ..." in `react4j-core-components/CLAUDE.md`).

- **Button row** (`FormNode#buttonRow`, absent unless set). With it and without inline controls, `Form.renderButtonRowAt` renders ALL button elements in ONE
  `div.react4j-form-buttons.d-grid.gap-2.d-md-flex.justify-content-md-end` at the position of the first button (the later buttons render nothing where they were
  declared), each through `renderElement(..., inline = true, inButtonRow = true)`: no label, no description, and no `w-100` from a column span. The block's wrapper is
  `col-12` under column layout, classless otherwise. The client never reorders. Without the field every element renders as before, pinned byte for byte by
  `Form.buttonRow.test.tsx` (two strings captured from the HEAD `Form.tsx`).
- **Visibility toggle** (`InputFormNode#visibilityToggle`, `showLabel`, `hideLabel`). `Input` keeps `revealed` in its own state (never in the data context, never sent):
  the control's `type` is `text` while revealed, whatever the node says, and the toggle is `button.input-group-text.react4j-visibility-toggle[type=button]
  [aria-controls=<input id>][aria-pressed]` (Bootstrap's addon class gives it the input's border colour on every preset and colour mode (the `border` utility is translucent on Tabler); the former `btn btn-outline-secondary` border was clearly darker than the
  input's on MODERN, found in the K4 review and guarded by `FormButtonRowChecks#testTheToggleBorderIsTheSameColourAndWidthAsTheBorderOfTheInputBesideIt`, shown red first: toggle 108,117,125 against input 228,231,236) with the K6 `eye` / `eye-slash` icon and the label as `aria-label` (the label of the action: "Show password" while hidden,
  "Hide password" while shown, read through `I18nRenderer.renderLabel` with the English as the fallback). Markup: label, then `div.input-group.has-validation` holding
  the control, the toggle and the validation feedback (Bootstrap's shape: the feedback is the LAST child of the group; `.is-invalid ~ .invalid-feedback` still matches),
  then the description; inside an inline form the toggle joins the existing group. The ids and `aria-describedby` are unchanged. Without the field `Input` renders
  exactly as before (pinned by `Input.rows.test.tsx` and `Input.visibilityToggle.test.tsx`).
- **Trap (found by writing the test, not by the build):** `Form.handleSubmit` (Enter in an input) presses "the form's first enabled button", and a toggle sits in
  front of the form's buttons in the DOM, so Enter would have toggled the password. The selector excludes `.react4j-visibility-toggle`; pinned by
  `Input.visibilityToggle.test.tsx` "Enter in the form presses the form's first button, never the visibility toggle" (shown red without the exclusion).
- **Browser guard:** `FormButtonRowChecks` in `react4j-ui-test` (MODERN, TABLER, stock, light and dark): see that module's `CLAUDE.md`.

- **The gate (plan-372 section 39, K9 fix round 1, F1)** (`ButtonFormElement#disabledUntilChecked`, the field of a checkbox of the same form, absent unless asked; server side and admissibility: "`Form.ButtonFormElement.withDisabledUntilChecked`" in `react4j-core-components/CLAUDE.md`). `Form.gateOf` finds the checkbox element of this form whose `field` the button names; the button's `disabled` is `element.disabled === true || !gateOpen`, where `gateOpen` reads the box's value from the data context (`"true"`) in the same render that draws the button, so a tick re-renders the form (`handleInputChange` bumps `updateCounter`) and enables it with no round trip. The attribute is the NATIVE `disabled`: not focusable, never pressed by Enter (`handleSubmit` skips `button[disabled]`), and React does not even call its `onClick` while the prop is true (so removing the attribute in the page, as a hand-made test would, does not press it either: the server side check is proven by replaying the event on the wire, see `FormGateChecks`). While it is disabled the button's `aria-describedby` also names `<checkbox field>_label`, the id `Form` asks `FormCheckbox` for (prop `labelId`, only for a checkbox that gates a button) to put on a `span` INSIDE the checkbox's label around the label text: a screen reader announces why, a click on the text still ticks the box, and a checkbox that gates nothing renders byte for byte as before (`Form.gate.test.tsx` pins that markup, captured from HEAD). Once enabled the description is dropped. A gate naming a field that is no checkbox of the form leaves the button as it was (the server refuses that when the form renders).
## Table options, row actions and the Dropdown (plan-372 K2, kanban bcd233e2)

`renderer/components/Table.tsx` reads the options `density`, `hover` and `striped` (`DENSITY_CLASS`, the ONE total mapping, `COMPACT` -> `table-sm`; an absent or unknown name adds nothing;
`tableClassName(options)`) and the row actions (server side and admissibility: "`Table.withDensity` ..." in `react4j-core-components/CLAUDE.md`). With actions in any row it renders a trailing
`th` holding `span.visually-hidden` (`I18nRenderer.renderLabel(node.rowActionsLabel, "Actions")`) and per row `td.text-end` around `Renderer.render(row.actions)` (empty when that row has none).
Without the fields the markup is byte-identical, pinned by `Table.test.tsx` against a string captured before the change. `Dropdown.tsx` has one added branch: a node with `rowActions`
renders the composed `Dropdown` + `Dropdown.Toggle` (outline-secondary, small) + `Dropdown.Menu popperConfig={FIXED_POPPER_CONFIG}` (react-bootstrap's `DropdownButton` passes no popper config);
every other Dropdown renders as before. **Trap (measured, red first by `TableChecks#testTheOpenRowMenuIsVisible...`):** with `strategy: "fixed"` alone the menu of a lower row sat
hundreds of pixels from its toggle at 1280 wide (popper measured once, when the menu mounted, and never again), so `FIXED_POPPER_CONFIG` also carries a `react4jSettle` modifier that
re-measures two frames after opening and `computeStyles: { adaptive: false }`; the `OverlayProbes` visibility probe alone stayed green, so the check now also asserts the menu sits at its toggle.
`DropdownItem.tsx` (card 8fbafc2a): react-bootstrap's `useDropdownItem` writes `aria-selected`, which is not allowed on `role="button"` (axe `aria-allowed-attr`, critical, on every open menu);
the item is rendered through `DropdownItemElement`, which drops `aria-selected` and writes `aria-current="true"` for the active item (pinned by `Dropdown.test.tsx` and, in a browser, by
`TableChecks#testAxeFindsNoAriaAllowedAttr...`, shown red first). Browser guards and the fixture: "Table fixture" in `react4j-ui-test/CLAUDE.md`. **One reasoned custom rule** in `custom.css`,
next to the K10a Section rules: `.react4j-section .table { --bs-table-bg: transparent; }` (a Table in a Section takes the Section's surface; Sections only; Tabler already paints its
body cells transparent, so the rule changes MODERN and stock, and Tabler's own tinted header strip stays).

**Name link and selected row (plan-372 K2b, kanban 42e1c8eb).** `Table.tsx` writes `table-active fw-semibold` and `aria-current="true"` on a row whose node says `selected` (never `aria-selected`, never a cell
class; `SELECTED_ROW_CLASS`), pinned by `Table.test.tsx` (complete markup, an unselected row byte-identical). A BUTTON node with `inlineLink` (the server's `Table.Cell#withLink`) takes `INLINE_LINK_CLASS` in
`Button.tsx` (`p-0 border-0 align-baseline text-start react4j-inline-link` on top of `btn btn-link`) and stays ENABLED (`aria-disabled`, clicks ignored) while its round trip runs, because a focused button that
becomes disabled drops the keyboard focus (`Button.test.tsx`, with a control that an ordinary button is still disabled). **One Tabler rule** (`react4j-tabler.scss`, item 8, scoped to the hook `.react4j-inline-link`,
approved by the invoking orchestrator, for the user's veto): `{ min-height: 0; }`. Tabler's `.btn` is `inline-flex` with a 40px minimum height, which put the link text 5px below the baseline of its row and grew
every COMPACT row to 49px; MODERN and stock measured 0.0px. Guards: `TableChecks` (see "Table fixture and guards" in `react4j-ui-test/CLAUDE.md`).

## Table stacked records (plan-372 K3d, kanban 08948b4b)

`Table.tsx` reads `options.stackedBelow` (the server's `GridContainer.Breakpoint` name, from `Table.withStackedBelow`; absent for a table that never asked, which then renders byte for byte as before:
`Table.test.tsx` is unchanged). With it the table renders through `StackedTable`, a function component that picks ONE of two DOMs, so no id and no handler exists twice (the unique-id defect class):
at and above the breakpoint exactly today's table (the same `Table` class with `stackedBelow` dropped), below it `div[role=list]` holding one `div.react4j-table-record.border-bottom.py-2.d-flex.align-items-start.gap-2[role=listitem]`
per row: a `dl.row.gx-2.mb-0.flex-grow-1` of `dt.col-5.text-body-secondary.fw-normal` (the column title) and `dd.col-7.mb-1.text-break` (the cell) pairs in column order, so every field is kept, and the row menu
in a `div.flex-shrink-0` AFTER the `dl` (the top right of the record). A link cell stays its BUTTON node (the K2b link); a selected row's record adds `bg-body-tertiary fw-semibold` and `aria-current="true"` (never
`aria-selected`). `gx-2` is the one addition to the spec's `dl.row`: Bootstrap's default gutter gives a `.row` a negative 0.75rem side margin that, with no padded container around the record, pushed the list
0.75rem past the viewport edge. **The switch** is `window.matchMedia("(min-width: <px>px)")`, with the width read from the served sheet's `--bs-breakpoint-<bp>` custom property
(`stackedBelowWidth`; **all three shipped sheets define it**, `--bs-breakpoint-md: 768px`, so the sheet value is what runs) and Bootstrap's documented value (sm 576, md 768, lg 992, xl 1200, xxl 1400) only when the property
is absent. The initial state is read synchronously (no flash of the wrong form) and a `change` listener switches it; a browser or test renderer without `matchMedia`, and an unknown breakpoint name, draw the table.
An open row menu is part of the removed DOM, so it closes with the switch; nothing holds the focus. Pinned by `Table.stacked.test.tsx` (complete markup of the records, the query and the width mapping, `matchMedia` mocked
both ways, a switch in both directions, links, row menus and the selected row), the real-browser guard `TableStackedChecks` (see "Table fixture and guards" in `react4j-ui-test/CLAUDE.md`) and the static classification
(STRUCTURAL: `react4j-core-components/CLAUDE.md`). **No new custom CSS and no Tabler rule**: the records use Bootstrap utilities only, and MODERN, TABLER and stock all measured green. **The record markup described in this section (the `dt.col-5` / `dd.col-7` pairs and the menu beside the list) was replaced by plan-372 section 39: see "Stacked records reshaped and the 44px touch-target floor" below; the switch, the breakpoint and the other behaviour stand.**

## Stacked records reshaped and the 44px touch-target floor (plan-372 section 39, K9 fix round 1, F1)

**Stacked records (phone).** `StackedTable` now draws a record as `div.react4j-table-record.border-bottom.py-2.px-2[role=listitem]` (`px-2` since K9 fix round 2: the text of a selected record stood 0px from the edge of its tint, which the rubric check C1 flags; the inset keeps selected and unselected text aligned, guard `TableStackedChecks#testAtPhoneWidthTheTextOfEveryRecord...`) holding (1) `div.react4j-table-record-head.d-flex.align-items-center.gap-2`: the TITLE LINE, `div.react4j-table-record-title.flex-grow-1.text-break` around the FIRST column's cell (the entry's name, the K2b link button when the cell is a link) and, when the row has actions, the row menu in `div.flex-shrink-0` at the top right; then (2) `dl.row.row-cols-2.gx-2.gy-0.mb-0.mt-1` with one `div.col` per remaining column holding `dt.small.lh-base.text-body-secondary.fw-normal` (the column title, small and muted, ABOVE the value) and `dd.mb-0.lh-base.text-break` (`lh-base` on label and value since K9 fix round 2, with the row gap `gy-0` to keep the record no taller than the old shape: with `lh-sm` the text boxes of the label and the value overlapped by 1.5px, and the lines of a wrapped value by 1px on MODERN and 3px on TABLER, because the font's content area is taller than a 1.25 line; measured by `TableStackedChecks#testAtPhoneWidthNoTwoBoxesWithinARecordOverlap` and `...WhenTheValuesWrapOntoSeveralLines`) (the cell): two fields per line. Every field stays present; the one column title not drawn is the first, because the title line IS that field. The selected record keeps `bg-body-tertiary fw-semibold` and `aria-current`, and the whole record sits in the `SelectedRowContext` so the link takes `text-body-emphasis`. Pinned by `Table.stacked.test.tsx` (complete markup, a five-field record, a one-column record) and in a browser by `TableStackedChecks` (shape, record height against the old shape: `react4j-ui-test/CLAUDE.md`). The old markup (`dl.row` of `dt.col-5` / `dd.col-7` pairs and the menu beside the list) is gone; nothing outside this module read it.

**The 44px floor.** `public/css/custom.css` (loaded after every theme sheet) holds the rules, with the reason as a comment (WCAG 2.5.5 target size, approved by the user 2026-12-17, plan-372 section 39): `min-height: 44px` on `.btn:not(.react4j-inline-link)` (every button size and variant; `display:inline-flex; align-items:center; justify-content:center` so the text stays centred in the taller box), `.form-control` (text, password and other inputs), `.form-select`, `.input-group-text` (the password toggle included) and `.dropdown-item` (`display:flex; align-items:center`); for a checkbox or switch the LABEL is the target: `.form-check { min-height: 44px }`, `.form-check-label { display:flex; align-items:center; width:fit-content; min-height:44px }` and `.form-check .form-check-input { margin-top: calc((44px - 1em) / 2) }` centres the 1em control on it; and `.react4j-table-record .react4j-inline-link` (the name link of a stacked record) `min-height:44px; display:inline-flex`. **Width too (K9 fix round 2, R2-F):** a control with no text of its own (the row menu toggle, the password toggle, an icon button) is as wide as its icon and measured 34.8px wide in round 1, so `min-width: 44px` sits on `.btn:not(.react4j-inline-link)` and on `.input-group-text` (guard: `TouchTargetChecks#testEveryIconOnlyControlIsAtLeast44PixelsWideAndHigh...`). **Deliberately not padded: the name link of a desktop table cell** (`.btn:not(.react4j-inline-link)` leaves it alone; `TouchTargetChecks` pins that the link stays under the floor and the cell keeps its compact padding), and the range slider (`.form-range`, not a button, input box or label: a candidate). Measured heights per kind and the before values: "Touch targets" in `react4j-ui-test/CLAUDE.md`. Tabler's own 40px `.btn` floor and 28px `btn-sm` are lifted by the same rules (equal specificity, later sheet).
## `src/main/react/src/parity/`: generated renderer parity golden (plan-320 S28)

`parity/renderer-field-parity-cases.json` is **generated by `react4j-core`** (`RendererFieldParityGuardTest`) and tracked here so that jest can read it:
per case, the node JSON `GET /ui` answers with and without one node field, and the selector or text that must show in the rendered output only with the field.
Never edit it by hand; regenerate with the capture command in "Renderer field parity guard" in `react4j-core/CLAUDE.md`. A change to a node class or to a
## Master-detail focus return and the selected link (plan-372 K3c, kanban 08948b4b)

- **`Cell.tsx`** reads `hiddenFrom` (a `GridContainer.Breakpoint` name) and adds `d-<bp>-none` after every other class, through the same total `breakpointToken`; absent or unknown adds nothing.
- **Focus return after "back"** (`Button.tsx`, `prepareFocusReturn`): the back button of `MasterDetails.withBackAction` carries the internal node flag `returnFocusToSelection`. After its round trip the keyboard focus moves
  to the link (`.react4j-inline-link`) of the `[aria-current="true"]` row or record in the master pane BESIDE the button (the first link of that pane when none is selected); no other part of the document is searched
  (the navigation's `aria-current="page"` never matches). **Two steps, found by the first browser run:** the back button exists only while the details are active, so the server's re-render REMOVES it before its round trip
  resolves; the structure (the row that holds the two panes, found by walking up to the first `.column` that has a sibling `.column`) is therefore read at the click, and the retry after the round trip reads the
  panes of that remembered row again. The pane is still `display: none` until the re-render is committed and a hidden element takes no focus, so each animation frame tries `focus()` and checks `document.activeElement`,
  at most `FOCUS_RETURN_MAX_FRAMES` (60, about one second) times, then gives up silently. Tests: `Button.test.tsx` (selected link, not the row menu, not the navigation, first link without a selection, no flag no move,
  a removed button, the bounded retry) and the browser checks of `MasterDetailTemplateChecks`.
- **The selected link's colour:** `SelectedRowContext` (`renderer/support`) is `true` inside the cells of a selected row or record (`Table.tsx` provides it); `Button.tsx` adds `text-body-emphasis` to the inline link only
  there (`SELECTED_LINK_CLASS`). The primary link colour measured under 4.5:1 on the stock sheet's selection tint. **Not `link-body-emphasis`:** that first choice does not exist in the Tabler sheet (it builds no link helpers), so on TABLER the link
  stayed at 3.7:1 AT REST (a hovered link measured fine, which hid it until the browser guard moved the pointer away); `text-body-emphasis` is defined with `!important` on all three sheets and beats `.btn-link`'s colour.
case makes `react4j-core`'s build fail until it is regenerated and committed.

**The jest half is `parity/RendererFieldParity.test.tsx`** (checks and reconciliation in `rendererFieldParityChecks.ts`, whose own synthetic tests are
`rendererFieldParityChecks.test.ts`): for every case it renders `.root.navigation` and `.root.body` of both variants through the real `Renderer` and requires the
case's selector (or text) to be visible with the field and not without; a render that reaches Renderer's "Invalid node" branch fails the case. It also asserts the
number of evaluated cases equals the golden's (and is non-zero). The golden is imported by test code only, so the production bundle does not change.

- **When a case goes red** (`each golden case ... > <key>`): the message shows the selector/text and the rendered DOM. That is a real difference between the static
  renderer and the React component for that field. Fix the component (preferred), or record it as a known divergence.
- **Known divergence:** add `"<case key>": "<why React differs>, <8-hex kanban card id>"` to `KNOWN_DIVERGENCES` at the top of the test. The reason must be non-blank
  and name a card id. The test fails on a map key that is not a golden case, on a blank/card-less reason, and on an entry whose case now passes (stale: delete it).
- A new golden case that fails for a reason in the test's own rendering (a node that needs a store/context) is a test-harness problem, not a divergence: fix `renderVariant`.

## Known defect classes

Recorded by the orchestrator, keyed by the property that was violated, not the symptom (full-stack-engineer step 13c). Look up a new
defect here by its property before diagnosing it.

| Class (property) | Occurrences | Guard | Status |
|---|---|---|---|
| An absolutely positioned overlay (dropdown menu, toast container) must not be clipped by an ancestor's `overflow`. React4J's global `custom.css` gives `.card-body` `overflow-x:auto` | plan-277 T4: dropdown menus clipped on MODERN (pre-existing) and TABLER; toast clipped on TABLER once Tabler made `.card-body` `position:relative` | Both presets, one source each: `custom.css` rule `.card-body:has(.dropdown-menu.show) { overflow: visible }` (plan-277 F1, replaces the Tabler-only copy in `react4j-tabler.scss`) and `custom.css` `.card-body { position: static }` (toast). Pinned by `ModernThemeIT` and `TablerThemeIT` dropdown tests (standalone and SplitButton, centre of the last item AND every edge midpoint of the menu), `TablerThemeIT.testToastIsNotClippedByItsCard` and `ModernShowcaseCoverageIT` / `TablerShowcaseCoverageIT.testNavDropdown...` (NAV presentation) and `...testNavigationBarDropdownOpensUnclippedAndItsItemNavigatesToItsLocator` (the dropdown inside the expanded NavigationBar, which sits in `.body-top` with `overflow-y: hidden`: `NavigationBar.tsx` gives its menu popper's `strategy: "fixed"`, and with that one prop removed both presets fail on the last item and the edge midpoints), all through `OverlayProbes`. Shown red: with the custom.css rule absent the MODERN and TABLER dropdown tests fail, and on committed code the MODERN ones failed | guarded on both presets (needs `:has()`, which a browser without it lacks and then keeps the old clipping) |
| A visibility/clipping assertion must sample the overlay's edges, not only its centre: a centre probe stays green while the edges are cut | plan-277 T4 gap G1 (`testToastIsNotClippedByItsCard` stayed green without its fix); workspace class testing P13 (tests unable to fail), also guarded in plan-274 | Lifted (plan-277 F1) into the shared `OverlayProbes.assertEveryEdgeMidpointReachable` (package `browser.theme` of `react4j-ui-test`); users: the toast check, every dropdown menu check (`ThemeBrowserSupport.assertShowcase...MenuIsVisibleAndUnclipped`, `ModernThemeIT`, `TablerThemeIT`) the NAV dropdown check and the NavigationBar dropdown check (`ShowcaseCoverageChecks.testNavigationBarDropdownOpensUnclippedAndItsItemNavigatesToItsLocator`, plan-277 section 8). Shown to bite alone: with the item-centre probe removed the MODERN dropdown tests still fail on the edge midpoints | guarded |
| An absolutely positioned overlay (the collapsed-menu hamburger, `.navbar-menu-icon-container`) must not cover in-flow content: the space reserved for it must be at least as large as the overlay. `HomePage.tsx` plus `custom.css` position it `absolute; top:10px; left:0` (56px tall under MODERN, 32px under TABLER) while the body starts after a 30px spacer, so the first element of every app with a NavigationBar and left-aligned content sits under it | plan-277 F3 measurement at viewport 1280x900, "Component Showcase" `h2` (0,30)-(1280,68.4) MODERN / (0,30)-(1280,58) TABLER: container (0,10)-(56,66) MODERN / (0,10)-(32,66) TABLER, overlap with the `h2` 56x36px MODERN / 32x28px TABLER (the `.navbar-toggler` alone: 56x28 / 32x16) | Fixed (plan-277 section 8, kanban 66fb08de): `HomePage.tsx` wraps the collapsed state in `.body-with-menu-icon` (a flex column) and `custom.css` puts `.navbar-menu-icon-container` IN FLOW above the scrolling `.body-full` (no absolute position, no fixed spacer), so the reserved space is the container's own box on every preset; the expanded state is wrapped in `.body-with-navbar { display: contents }` and lays out as before, and an app without a NavigationBar renders as before. Pinned by `ModernShowcaseCoverageIT` / `TablerShowcaseCoverageIT.testHamburgerDoesNotCoverTheFirstBodyElementAtDesktopWidth` and `...AtPhoneWidth` (box arithmetic on `getBoundingClientRect` at 1280x900 and 400x900: heading vs container and toggler). Shown red on the old CSS (heading (0,30)-(1280,68.4) vs container (0,10)-(56,66) MODERN, (0,30)-(1280,58) vs (0,10)-(32,66) TABLER), green after (heading starts at y=66, container (0,0)-(56,66) MODERN / (0,0)-(32,66) TABLER) | fixed on both presets |
| Every element id a renderer emits is unique within the document, and every id reference (`htmlFor`, `aria-describedby`, `aria-controls`) names the element it means | plan-372 A1: `Switch.tsx` / `Range.tsx` hard-coded `id="switch"` / `id="range"` (latent: both components are unreachable today; fixed with `useId`); plan-372 D1 (2026-12-12): `FormLabelHelper.determineLabelHtmlId` and `FormDescriptionHelper.determineDescriptionHtmlId` both return `htmlId + "_description"`, so every form row with a description has a label and a description sharing one id, and the input's `aria-describedby` resolves to the LABEL - help text set with `withDescription` is never the accessible description (measured on MODERN and TABLER in `LoginSetupTemplateChecks`); also A1: `aria-controls="navbarContent"` while the target was not rendered (fixed); plan-372 R2-Y (2026-12-12, found in the browser; FIXED in R3-X, same day: `FormDescriptionHelper.renderDescription` renders nothing without description text and `determineAriaDescribedBy` yields no attribute when there is nothing to reference, a null field has no validation ids, an inline control carries no token for a description it does not render; pinned by `Form.ids.test.tsx`): every Form BUTTON emits `aria-describedby="null_description "` plus an empty `<small id="null_description">` because `element.field` is null for buttons, so two buttons in one form duplicate an id, and a text input without a description still points `aria-describedby` at its empty description element | None general yet. The planned axe-core gate (plan-372 slice F, kanban a6e1f547) would detect duplicate ids and broken references on the showcase and templates (rung ii); per-component jest pins for the A1 fixes. The Form id collision is FIXED (plan-372 R2-X, kanban 9d67d0df): the label id is now `htmlId + "_label"` (`FormLabelHelper`), the description keeps `htmlId + "_description"`; pinned by `FormRowIds.test.tsx` (unique ids, `aria-describedby` resolves to the description text, for the text input and the drop down). Every app's ids changed, the look did not; no consumer in the workspace selected the old label id. The standalone `Switch.tsx` / `Range.tsx` the A1 fix touched were deleted in the same slice (the form's own RANGE and checkbox/SWITCH elements stay) | third occurrence (R2-Y); Form label fix and the button / empty-description id fix done, the general fix-at-source (the F gate) is proposed. 4th occurrence, FIXED (plan-372 R3-X found it, kanban e71534a5 fixed it, user approval Q11: O2 + O3 + O4): the server-generated context id `cardimpl.formimpl` is shared by two Card>Form pairs, so `initializeUIContext` kept the first form's data and dropped the second's (RecycleWater's cycle forms). O2: for an id it already holds (or a pre-created empty entry) `initializeUIContext` now copies only the top-level keys of `data` and `internalData` it does not hold, never overwrites a held key (user input survives a re-render) and dispatches only when it added one (pinned by `RenderingSupportHelper.initializeUIContext.test.ts`, shown red on the old guard, and in a browser by `SharedContextIdIT`, shown red: the second form's input was empty); O3: `Form.withContextKey` gives a form an explicit id; O4: `ContextIdConflictLint` and a render-time WARN report the one case O2 cannot merge (the same key with different values on one id, first wins). The showcase slider fixture keeps its inner Card (its ids stay as they were). **5th occurrence, FIXED (plan-372 R4-F, kanban aa7fe0e7): `Collapse.tsx` gave its toggle the fixed `aria-controls="collapse-content"`, which no element carried, and every Collapse on a page emitted the same value. Why the guard missed it: `DomIdProbe` checked duplicate ids and `aria-describedby` only, so a dangling `aria-controls` (or `aria-labelledby`, or label `for`) was invisible. Now each Collapse takes a per-instance id (`collapse-content-<n>`, a module counter, because a static node carries `"target":null` and nothing on the node tells two collapses apart) on its content element and names it in `aria-controls`; pinned by `Collapse.test.tsx`. Guard repaired: `DomIdProbe.idReferenceViolationsInMain` requires every `aria-controls`, `aria-labelledby`, `aria-describedby` token and label `for` inside `main` to resolve to exactly one element of the document, run over the showcase (`ShowcaseAccessibilityIT`, shown red on the old bundle: `button "Toggle details" aria-controls "collapse-content" resolves to 0 elements`) and the login-setup template (`LoginSetupTemplateChecks`), with synthetic controls for a missing target, a duplicated target, each attribute and a clean page. Its stated blind spot (ids inside an inline svg, card 3e380ec8) is unchanged** |
| A CSS class a renderer emits (TSX `className` or a static HTML template) must be defined by every shipped theme sheet (`public/css/theme/bootstrap.min.css`, `react4j-modern.css`, `react4j-tabler.css`) or by `custom.css`; Bootstrap 4 names survived the move to Bootstrap 5 and render as silent no-ops | plan-284 found `Paragraph.tsx` `font-weight-bold` (bold never rendered); plan-286 fixed it (`fw-bold`) and `TextAlignmentContainer.tsx` `text-left`/`text-right` (-> `text-start`/`text-end`) plus its glued class tokens (`align-toptext-left`); still open (kanban 21da417b): `jumbotron`/`jumbotron-fluid`, `navbar-light`, `mb-0N` in `Blockquote.tsx`/`blockquote.html`, `container-fluidpage-content` (`className=` in `card.html`, also on that card, is fixed by plan-320 S19) | Only per-component: `TextStyleThemeClassSheetGuardTest` (react4j-core) for `Text.Style` members; jest pins for the plan-286 fixes. No general guard: a proposed rung-(ii) guard (extract class tokens from core-ui TSX literals and `templates/html`, require each to be defined in all three sheets or `custom.css`, allowlist with a reason per token, computed tokens enumerated from their enums) is `proposed, unscheduled` (plan-286 decision log, kanban 8abb5b8c) | second occurrence; fix-at-source proposed |
| A Bootstrap utility class React4J maps must produce its intended effect on every served sheet; Tabler redefines some (`text-bg-*` hard-codes white text, `fs-N` uses Tabler's own smaller scale) | plan-372 R4-F Badge (kanban 2340d202): `text-bg-*` renders white text on Tabler; plan-372 K10a Section heading (kanban 0cb23ff2): `h2.fs-5` measured 12px under 14px body text and the Page title (`fs-3`) 16px on TABLER, the heading hierarchy inverted (MODERN 28 / 20 / 16 was right); plan-372 K10c Section roles (kanban 0cb23ff2): Tabler colours `.alert` text with the variant accent, so the WARNING and NOTE callouts measured 2.03:1 (warning) and 2.83:1 (info) in light and 4.47:1 (info) in dark, under the 4.5:1 floor. Fixed by the hook-scoped rule `.react4j-section.alert { color: var(--bs-body-color) }` in `react4j-tabler.scss` and guarded by `SectionRolesChecks` (shown red on TABLER before the rule, 9.6:1 and more after; MODERN and stock passed unchanged) | The five BadgeContrast ITs; `SectionWalkingSkeletonChecks.testPageTitleOverSectionHeadingOverBodyTextAsComputedFontSizesAtDesktopAndPhoneWidth` (computed sizes on MODERN and TABLER, light and dark, at 1280 and 400: Page title > Section heading > body, Section >= 1.15x body, Page >= 1.2x Section at 1280 and >= 1.15x at 400, because Bootstrap's responsive font sizing shrinks `fs-3` but not `fs-5` on a phone; shown red on the old tree: TABLER page 16 / section 12 / body 14). Fixed for the Section: `react4j-tabler.scss` sizes `.react4j-page-title` and `.react4j-section-title` from Tabler's `$h1-font-size` / `$h2-font-size` (24px / 20px over 14px), scoped to those two hooks so Tabler's `fs-*` utilities stay as they are; K10b extends it to the level 2 and 3 headings (`fs-6` is 10px on Tabler under a 14px body) through the doubled-class hook rules `.react4j-section-title.react4j-section-title-level-2|3` sized from `tabler.$h3-font-size` / `tabler.$h4-font-size` (`SectionLevelsChecks.testHeadingSizesFallWithTheLevelAtDesktopAndPhoneWidth`, on MODERN, TABLER and stock). No general guard: a proposed rung-(ii) browser guard over every utility React4J maps, asserting the intended relation (contrast, size order) on all three sheets, is `proposed, unscheduled` | fifth occurrence; fix at source proposed (plan-372 K1 added the 4th and 5th: Tabler's `.lead` equals its body size, so `Text.Style.LEAD` was a no-op there, fixed by the hook rule `.react4j-text-lead`; and Tabler's `fs-3` is 1rem, so the StatTile value would not stand out, fixed by the hook rule `.react4j-stat-tile-value`; both found by `TextStyleThemeClassSheetGuardTest` (red on Tabler, ratio 1.0) and `StatTileChecks`. K1 also measured the same class on the OTHER sheets, with no defect: `fs-3` on MODERN and stock shrinks to 1.45x the body below md through responsive font sizing, so the intended property was restated as "at least 1.4x the body and not above the Page title") |
| A fixed-position overlay stays anchored to its trigger: an overlay positioned with `position: fixed` (popper's `strategy: "fixed"`, used so that an overflow container does not clip it) is measured ONCE, when it mounts, and is not re-measured when the layout settles or the page scrolls, so it can sit hundreds of pixels from the control it belongs to while staying inside the viewport, which every visibility and clipping probe accepts | plan-372 K2 (kanban bcd233e2): the row action menu of a lower table row sat far from its toggle at 1280 wide (toggle at y 469, menu at y 732); measured red by `TableChecks`, fixed in `Dropdown.tsx` by the `react4jSettle` popper modifier (re-measures two frames after opening) plus `computeStyles: { adaptive: false }` | `TableChecks#menuDetachedFromToggle` (the open menu must sit beside its own toggle, not just be visible and unclipped, with a negative control), and the existing `OverlayProbes` for visibility and edges. **Not yet covered:** the other fixed-position overlay, the `NavigationBar` dropdown (`NavigationBar.tsx` gives its popper `strategy: "fixed"`), and `OverlayProbes` itself still asks only "visible and unclipped"; follow-up card 51bad6b3 | first occurrence; the guard covers the row menu only (card 51bad6b3 for the rest) |
| A block's content fits inside its container at every supported width: nothing a block paints is wider than the box that holds it, and no two boxes of one block overlap. A Bootstrap `.row` carries a negative margin of half its gutter, so a `row` inside a padded container pushes its first and last column past it unless `gx-0` is set; a long unbroken term or value needs `text-break` | plan-372 K9-R2 T2: `DescriptionList` in a `Section` (`dt.col-sm-4` `scrollWidth` 346 in a `clientWidth` of 334 at 400; fixed in K9 fix round 3 with `gx-0`, `pe-sm-3`, `text-break` in `DescriptionList.tsx` and `description_list.html`) | `ContentFitChecks` (`ContentFit{Modern,ModernDark,Tabler,TablerDark,Stock}IT`, fixture profile `contentFitFixture`, negative controls per probe); the same class guards the stacked-record column and the last-tile rule | first occurrence |
| A server-driven child list keeps each child's identity across a re-render in which siblings are added or removed | NodeStudioPoC plan-421 S1 (`Row.tsx` matched cells by position; removing the navigation cell remounted the table, scrollTop 1500 -> 0) | plan-422: opt-in `GridContainer.Cell.withIdentity` (React key in `Row.tsx` + Location segment `cell-<identity>`), `Row.test.tsx`, `CellIdentityEventSeamEndToEndTest` (react4j-core), `CellIdentityBrowserIT` (react4j-ui-test); other child lists (grid rows, Stack, Section/Page content, Composite) still match by position | first occurrence; fixed for grid cells (opt-in); class-level fix proposed, unscheduled |

## Page id on every UI request (plan-409)

Every browser page (one document load in one tab) has ONE id, and every UI request of that page carries it as `X-React4J-View: <id>`, so the server
(`PageAttachment`, "Volatile UI state per page attachment" in `react4j-core/CLAUDE.md`) can tell two pages apart and tell a reload (a new id) from a
reconnect (the same id).

- **Where it lives:** `src/attachment/PageId.ts`, a leaf module (it imports nothing). `PageId.get()` mints on first need (`crypto.randomUUID`, or 128 bits of
  `crypto.getRandomValues` outside a secure context, both matching the server's `[A-Za-z0-9_-]{1,128}`) and keeps it in MODULE MEMORY: the same value for the
  life of the JS context, a new one after a reload. Never `sessionStorage` or `localStorage` (a duplicated tab copies sessionStorage and a reload keeps it).
  With no usable `crypto` there is no id: `get()` answers null, **no header is sent at all** and nothing throws, which is the request the client always sent.
- **Which requests carry it:** all six of `Backend`: `getUI` (the mount fetch), `getUISubNode` (push and interval re-fetches),
  `sendEvent`, `fetchData`, `uploadFile`, `uploadFileRaw`. `Backend.pageRequestConfig()` builds the config for the first four; the uploads merge the header into
  their own headers (`Content-Type`, `X-Upload-Id`, `X-Filename`). Without an id the requests keep their old shape (no config argument).
- **The push stream uses the same id:** `PushClient.activate()` takes `PageId.get()` and opens `ui/push?view=<id>`, so the server's `ServerPush.currentView()` still
  resolves the page's stream and the id survives every reconnect (native and the 5 s re-open). `PushViewHeader` is gone. **This supersedes plan-363's
  "a page without a push node sends no header":** such a page now sends the header on every request.
- **Tests set a fixed id** with `PageId.configureForTests({ generator: () => "page-test-1" })` (and `PageId.resetForTests()`); `PushClient.configureForTests({ viewIdGenerator })`
  still works and forwards to it, and `PushClient.resetForTests()` resets `PageId` too. jsdom has no `crypto`, so a jest that does not configure a generator
  sends no page header. Pinned by `attachment/PageId.test.ts`, `backend/Backend.pageId.test.ts` (each function's real request config, merged with the
  upload headers, and the no-crypto case) and `push/ServerPush.test.tsx` (stream url equals the header, kept across the re-open, a page with no push node).
- **The header is added per call in `Backend`, not by an axios interceptor:** the jest tests mock axios by factory (`{get, post}`, no interceptors), where an
  interceptor would be invisible.