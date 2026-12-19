# react4j-ui-test

The showcase and browser-test application of React4J: a Spring Boot app (`MockApplication`) that serves one UI per run, and the unit
tests and Playwright integration tests (`*IT`, tag `browser`) that exercise it. Which UI is served is decided by Spring profiles on the
`ReactUIProvider` beans (`ComponentShowcaseUI` by default; `treeTableFullWindow`, `pageWalkingSkeleton` and `templates` select the
others; `MockUI` is opt-in under `mockUI`, `JLiteUI` under `jlite` (the J-lite harness, below), and `PageProviderProfileExclusivityTest` pins that
exactly one provider owns the default path for each combination). For the build and
integration-test invocation traps (`mvn verify "-DexcludedGroups="`, the `*IT` include, the surefire tmpdir) see the theme section of
`react4j-core/CLAUDE.md`.

## Screen templates

Real, compiled, copyable full-screen layouts built only with the React4J API, for an agent or developer to start a new screen from
(plan-372 slice D1, `.claude/plans/plan-372-react4j-professional-accessible-ui-defaults.md`, section 9).

- **Where they live.** Package `org.omnaest.react4j.template` in this module's main sources, one class per template. Today:
  `LoginSetupTemplate` (name `login-setup`, the first-time master-password screen; its javadoc says how to adapt it and that the login
  variant drops the confirmation field), `MasterDetailTemplate` (`master-detail`), `CrudListTemplate` (`crud-list`, see "Crud-list template") and `DashboardTemplate` (`dashboard`) and `SettingsTemplate` (`settings`) (see "Dashboard and settings templates"). Screenshots of each template are committed under `React4J/docs/templates/<name>/`.
- **The marker.** `@Template(name, intent)` (same package, runtime retention) names a template and says in one sentence which screen it is
  the starting point for.
- **A template is a single Spring-free class rooted in `Page`.** It implements `UIComponentFactoryFunction`, its root component is a
  `Page`, its sample data is inline, and it carries no Spring annotation, injection or import, no hard-coded colour and no CSS class
  (only the React4J API). Copying that one file into an application is the whole adoption. A primitive a template needs and React4J lacks
  is reported, not worked around with raw CSS.
- **How to run or see one.** One provider serves them all: `TemplateGalleryUI`, active under the Spring profile `templates`. With the
  property `react4j.template=<name>` it renders that template; without it, an index page listing every template's name and intent; with
  an unknown name, the index plus a visible "Unknown template" message. Start `MockApplication` with the program arguments
  `--spring.profiles.active=templates --react4j.template=login-setup` and open `http://localhost:3001/` (the port is set in
  `application.yml`; the exact launch command is not pinned here, the browser ITs below start it themselves). Where profiles are combined,
  `treeTableFullWindow` and `pageWalkingSkeleton` win over `templates`.
- **Adding a template.** Add the class (annotated `@Template`) to the package, add one instance to the registry list in
  `TemplateGalleryUI`, add browser checks beside `LoginSetupTemplateChecks` (one abstract checks class plus a concrete IT per preset and
  mode, reusing `PageLayoutProbe` and `FormGeometryProbe`), and commit the screenshots.
- **The guard tests.**
  - `PageProviderProfileExclusivityTest`: for every combination of the five selecting profiles (`mockUI`, `treeTableFullWindow`,
    `pageWalkingSkeleton`, `templates`, `jlite`), which providers claim the default context path, and that it is exactly one in each. `jlite` yields
    to every other selecting profile, as `templates` and `mockUI` yield to the older ones (so only the showcase carries a `!jlite`). By default only
    `ComponentShowcaseUI` does; under `mockUI` only `MockUI` does (the showcase carries `!mockUI`; plan-372 R3-Y ended the old tie, in which both
    claimed the path and the first one initialised won by bean order). Under `templates` exactly `TemplateGalleryUI` does; every other provider
    carries a matching `!templates` negation (only the two showcase providers need one, because the older selecting profiles already win over
    `templates`), and the three older selecting profiles win over `mockUI`.
  - `ServedBundleGuardTest` (plain surefire): the `public/static/js/main.*.js` bundles on the test classpath, which come from the installed
    `react4j-core-ui` jar, are exactly the one that the classpath `public/index.html` references (defect e7845022: a build that copies a new bundle
    beside the stale ones ships them all). It is red against a jar that carries earlier bundles; its other tests run the same pipeline over synthetic
    class loaders (one referenced plus one extra, exactly the referenced one) so it is shown able to fail and to pass without that jar.
  - `TemplateRegistryGuardTest`: the classes annotated `@Template` in the template package, found by a classpath scan, equal the gallery's
    registry, in both directions (an unregistered template is never listed or served; a registered class without the marker is not a declared
    template). It also pins unique names and intents, and that a template and its source are Spring-free.

## J-lite harness (plan-372, section 10, slice JL-H)

The mechanics of an agent A/B trial: several fresh agents each write ONE screen class in a private copy of this module, and the screens are then
photographed identically. The harness holds no screen design: nothing but a trivial self-test page.

- **`JLiteUI`** (main, profile `jlite`) serves the class named by `react4j.jlite.screen=<fqcn>`: it implements `UIComponentFactoryFunction`, has a
  public no-argument constructor, and is loaded by name from the running classpath (so a class under `src/test/java` works under failsafe). A missing
  property, an unknown class, a class of the wrong type, a non-instantiable class or a throwing constructor gives a page titled "J-lite harness: no screen
  to show" with a red alert naming the problem. It never fails the start and never falls back to the showcase. Run by hand:
  `--spring.profiles.active=jlite --react4j.jlite.screen=<fqcn> --server.port=<port>` (`application.yml` fixes port 3001, so a second copy must pass
  `--server.port`; the only other 3001 is the CORS allow list, which binds nothing). `JLiteUITest` pins the resolution rules, `JLiteProviderIT` the pages.
  **Document title (K9-H):** every page it serves, a screen or the error page, has the neutral document title `JLiteUI.DOCUMENT_TITLE` ("Screen": the same for
  every screen and arm, revealing neither), because the rest of this application serves an empty `<title>` and axe-core reports the serious rule `document-title` for
  it on every screen. It is set once from a `@PostConstruct` through the public `ReactUIService#configureHomePage` (home page configuration is one per application
  context, not per provider; setting it in `accept` would miss the first response, because the index page is cached when first requested and the screen is built
  later). The bean exists only under `jlite` and no other selecting profile, so the default profile and `templates` still serve no title;
  `JLiteProviderIT#testTheDefaultProfileAndTheTemplatesProfileStillServeNoDocumentTitle` pins that.
- **`jlite/New-JLiteArmWorkspace.ps1 -Code <code> -Port <port> [-Replace] [-SourceRoot <React4J checkout>]`** builds `%TEMP%\jlite\<code>\` holding a copy of this module at its workspace
  position (without `target`, `.classpath`, `.project`, `.factorypath`, `.settings`, `.git`, this `jlite` directory, the module's loose `*.log` and **the screens
  that earlier trials left under `src/test/java/org/omnaest/react4j/jlite/<code>/`, so that an arm cannot read another arm's solution**; only the harness fixtures `sample` and
  `textflex` stay),
  the parent `pom.xml` files at their relative positions (never edited), the empty package directory `src/main/java/org/omnaest/react4j/jlite/<code>/`, and two
  helper scripts `start-app.ps1 -ScreenClass <name>` and `stop-app.ps1` beside the module. It prints the offline compile command (`mvn.cmd -o -B -ntp compile`
  in the copy), the start and stop commands, the URL and the delete command. `stop-app.ps1` refuses a process that is not from this copy. Nothing is installed.
  **`-SourceRoot` (K9-H)** names the root of a React4J checkout (the directory holding `react4j-modules`) from which the module and the parent POMs are copied, instead of
  the live tree this script sits in, so that a trial builds from committed code and not from the shared tree's uncommitted work: make a worktree of `origin/master` under a
  short path in `%TEMP%` (`git worktree add --detach <short path> origin/master`) and pass it. The copy has the same layout either way; the script prints the commit of the
  checkout and warns when it is dirty. The copy resolves React4J artifacts from `~/.m2`, which must hold a build of that same commit (the script installs nothing). Remove the
  worktree afterwards (`git worktree remove --force <path>`; `\\?\` deletion if a path is too long).
- **`JLiteScreenshotIT`** (package `browser.jlite`, tag `browser`) is skipped unless `-Djlite.screens=a.b.C,d.e.F` is given. Per class it starts the
  application in the test JVM under `jlite` (`JLiteApplication`, port 0, test classes kept out of the component scan), waits with
  `BrowserSettleUtils.waitForIdle`, and writes the viewport (not the full page: the application scrolls inside) at 1280x900 and 400x900, light, to
  `React4J/docs/<folder>/<last package segment>-desktop.png` and `-phone.png`, where `<folder>` is the system property `-Djlite.outputDir=<folder name>` (see "Folder" below) and
  `jlite` when it is not given (so the baseline of the first trial in `docs/jlite` is not overwritten by a later trial that names its own, such as `k9`;
  `JLiteScreenshotIT.outputDirectory` rejects anything that is not a plain folder name, and `JLiteScreenshotNamingTest` pins both). A screen that fails to
  load fails the test (the harness error page is detected); the hidden vertical overflow in pixels is printed per capture. **Axe (K9-H):** after each photograph, on the same
  settled page, `JLiteAxe` runs axe-core the way the template checks do (the library from the core-ui `node_modules`, `axe.run(document)`, default rules) and writes every
  violation of every impact (id, impact, number of nodes, target of the first node) to `<name>-desktop-axe.json` and `<name>-phone-axe.json` beside the PNGs, and prints one
  `JLITE-AXE` summary line per capture. Violations are measurements and never fail the test; an axe that cannot run (library missing, script error) or returns no result object
  does (`JLiteAxeTest` pins the parsing, JSON and summary, `JLiteProviderIT#testAxeRunsOnTheServedScreen...` the real run, including that it reports a missing title). Run:
  `mvn -o verify "-DexcludedGroups=" "-Dtest=NoSuchTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dit.test=JLiteScreenshotIT" "-Djlite.screens=<fqcns>" ["-Djlite.outputDir=k9"]`.
  `org.omnaest.react4j.jlite.sample.SampleScreen` (test sources) is the trivial self-test page.
  **Folder (K9-O):** `-Djlite.outputDir` may now be several plain folder names separated by `/` (`k9o/calibration`), still never `..`, a dot segment, a backslash or an absolute path.
  **Full length (K9-O):** `-Djlite.fullLength=true` additionally writes `<code>-desktop-full.png` (1280 wide) and `<code>-phone-full.png` (400 wide), light, default preset, the whole
  content: the application scrolls inside the page, so a full-page screenshot is not enough; the viewport grows by the hidden vertical overflow (`OVERFLOW_JS`, measured again after
  every step, at most 8 steps and 16000px) until it is 0, and the capture asserts it is 0 at capture time. It runs after, and on a page of its own beside, the viewport captures,
  which are written exactly as before (the option does not touch them).
  **Phone detail (plan-372 section 39, F3):** with the same option, after the two full-length captures, a screen that has a list of entries is opened once more at 400 wide, the name of the first
  entry is tapped, the page is settled, and `<code>-phone-detail-full.png` is written as a full-length capture (hidden vertical overflow 0 asserted): the state a phone user reaches next. The entry is found and
  activated by `JLiteRubricChecks.c6PrepareTarget` / `c6ActivateTarget`, the very functions C6 uses (the first entry, or the second when the first is already shown outside the list), so the check and the
  photograph agree. A screen with no list (setup), or whose entry names are not links or buttons, writes nothing and prints a `JLITE-PHONE-DETAIL` line saying why. The default output and the other
  full-length files are byte-identical to what they were (shown by hashing runs of the old and the new code); the full-length writing was extracted into one method that both captures use.

## Rubric checks and judge packs (plan-372 slice K9-O, kanban 7b80a925)

Objective, browser-run measures of a J-lite screen, so screens built by different agents can be compared without a human, plus the folders for a blind judge panel. Package
`browser.jlite`, all test sources. The twelve checks (C1-C12, thresholds the user's, their operationalisation plan-372 section 37 and renegotiable) are **`JLiteRubricChecks`**
(Java: installs the script, does the clicking of C5 and C6, applies the brief and the width, runs C12 through `JLiteAxe`) over the in-page script
`src/test/resources/jlite/rubric-checks.js` (`window.JLiteRubric`: every function answers `{result, evidence, data}`, result PASS / FAIL / N_A / MEASURED; the evidence names
selectors, text snippets and numbers).

- **The checks.** C1 (K9 fix round 2: only the sides that carry a visible border are edges, all four where the background differs from the parent's) text at least 8px off the edge of every framed container (border on two sides or a differing background, 2000 px2 or more; what a scroll box clips is not
  counted); C2 no two leaf boxes (text runs, buttons, inputs, images, icons) intersect by more than 1px unless one contains the other; C3 at 400 no sideways scroll, nothing past the
  right edge, no ellipsis or clipped text, a scrolling `.table-responsive` fails and is named (**deviation:** an element that does not scroll or clip counts only when something it
  paints, text or a control or a border or a background, reaches past its padding box; the literal `scrollWidth <= clientWidth` flagged Bootstrap's negative row gutters on a
  screen with no visible overflow); C4 at 400 every link, button, input, select, textarea and `[role=button]` is 44x44 (a checkbox or radio with its label); C5 the irreversible
  action needs a confirmation (setup: both password fields filled with a synthetic value, nothing ticked, the primary action pressed; master-detail and dashboard: a delete or
  remove control, found in a row menu if need be); C6 the entry names are links or buttons and the first one changes an area outside the list (the second one when the first is
  already shown there); C7 columns and fields shown (measurement, `MEASURED`, never scored; K9 fix round 2: a row-action column, one whose cell in every entry holds a control and no visible text, such as a row menu toggle or a button named "Actions for ...", is not an attribute and is not counted, `data.actionColumns` says how many were left out); C8 a summary precedes the first table or list (an integer equal to the number of entries
  or to a status count, or `Section` role SUMMARY / `StatTile` markup); C9 (v2, plan-372 section 39) at most one filled primary button, and exactly one when the view holds a form with a submit button (a visible non-link, non-toggle button inside a visible `form`; React4J renders every
  form button as `type="button"`); the evidence names the count and the rule that applied (`data.rule`: `at-most-one` or `exactly-one-with-form`); **the v1 wording (exactly one, whatever the view holds) stays in every
  `-checks.json` as the unscored measurement `C9v1`**, so old and new can be compared; a dashboard or a list with nothing selected has no primary action and passes v2 (the only way to pass v1 there was to invent a
  button); C10 the key warning container's first sentence is bold (weight 600+);
  C11 headings never skip a level on descent, are never drawn larger than a higher level, frames nest at most 3 deep; C12 axe finds nothing. C3 and C4 apply at 400 only.
- **Absence needs evidence.** C5, C8 and C10 pass only with the thing found; finding nothing is FAIL or N_A with the reason. The **brief** is the simple class name
  (`VaultSetupScreen` setup, `PartnerManagementScreen` master-detail, `PumpDashboardScreen` dashboard); any other name makes the brief-specific checks N_A with that reason.
- **`JLiteRubricChecksIT`** (tag `browser`, skipped unless `-Djlite.screens` is given) runs every named screen in MODERN and TABLER, light and dark, at 1280x900 and 400x900, one
  application per combination (`JLiteApplication.start(screen, JLiteLook)`: the template ITs' theme profiles `theme-dark`, `theme-tabler`, `theme-tabler-dark` with their test
  configuration classes handed over explicitly, because the scan filter keeps test classes out; the root is kept, `ui.cache.duration=86400`) and one more for C6, which selects an entry.
  It asserts the served colour mode and theme sheet before measuring. It writes `<code>-checks.json` to `docs/<outputDir>` (default `jlite-checks`, never the first trial's folder)
  and prints one `JLITE-CHECKS` line per screen. A check that FAILs is a measurement and does not fail the test; a screen that cannot be served or a look that was not applied does.
  A check passes for a screen only if it passes in every combination it applies to; the program score is passed over applicable (C7 excluded); `JLiteRubricReport` does the adding.
  Run: `mvn -o verify "-DexcludedGroups=" "-Dtest=NoSuchTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dit.test=JLiteRubricChecksIT,JLiteScreenshotIT" "-Djlite.screens=<fqcns>" "-Djlite.fullLength=true" "-Djlite.outputDir=k9o/calibration"`.
- **Controls.** `JLiteRubricControlsIT` (no property needed) holds a negative and a positive control for every check on synthetic pages (`setContent`, the interactive C5 and C6 with
  scripts of their own), and an N_A control where a check can find nothing; `JLiteRubricReportTest` pins the aggregation, the JSON and the briefs, `JLiteScreenshotNamingTest` the
  nested folder names.
- **`jlite/New-JLiteJudgePack.ps1`** builds the blind folders: `-CaptureFolder`, `-Full` (or `-Suffix '-full'`; none for the viewport captures of `docs/jlite`), `-Pairs 'id=codeA,codeB;...'`,
  `-Singles code,code`, `-JudgeCount`, `-Seed`, `-OutputRoot` (must be under `%TEMP%`, `-Force` rebuilds). Per judge folder only `pair-<id>-X|Y-desktop|phone.png` and
  `single-<n>-desktop|phone.png`; X/Y per judge and pair and the numbering of the singles are drawn at random (own 32-bit generator, so a seed gives the same draws on every runtime);
  ONE `manifest.json` beside the judge folders maps judge, pair, X/Y and single number to the codes (and lists `phoneDetailCodes`). **Phone detail (section 39, F3):** for a code whose capture folder holds
  `<code>-phone-detail<Suffix>.png` (so `-phone-detail-full.png` with `-Full`) the judge folder also gets `pair-<id>-X|Y-phone-detail.png` / `single-<n>-phone-detail.png`, under the same naming and metadata
  rules; a code without it (setup) gets none, and the draws are unchanged. It refuses a capture or a copied image that carries a text, EXIF or other
  metadata chunk. `JLiteJudgePackScriptTest` runs it for real (content, manifest truth, determinism, refusals; Windows PowerShell only).
- **A spotless note.** `mvn spotless:apply` on this module reformats about 40 files that origin/master carries unformatted (other slices' tests and the trial screens): run it, then revert
  the files that are not yours, or scope it with `-DspotlessFiles=<regex>`.

## Section walking skeleton and fixture (plan-372 slice K10a, kanban 0cb23ff2)

`SectionWalkingSkeletonUI` (main, profile `sectionWalkingSkeleton`, `@Profile("sectionWalkingSkeleton & !treeTableFullWindow & !pageWalkingSkeleton")`, paired
with `!sectionWalkingSkeleton` on `ComponentShowcaseUI`, `MockUI`, `JLiteUI` and `TemplateGalleryUI`; `PageProviderProfileExclusivityTest` covers every
combination of the now six selecting profiles) serves a setup-like screen stated as structure only: a narrow `Page` "Create your vault" with a section of
explanatory texts and a section with a header action and a form (two password fields, an acknowledgement checkbox, the primary button). With the additional
profile `sectionGapFixture` the SAME provider serves the measuring fixture instead (one section per kind of content block: texts, paragraphs, forms, tables; a
section holding a Card with a table; and a plain Composite as the deliberately unstructured control), so the provider set stays unchanged.
`SectionWalkingSkeletonChecks` (`SectionWalkingSkeleton{Modern,ModernDark,Tabler,TablerDark}IT`) checks the served bundle (freshness), the markup (labelled
regions, `DomIdProbe` ids), the computed layout and the phone width, and writes the screenshots to `React4J/docs/sections/section-<preset>-<light|dark>-<1280|400>.png`.
`SectionLayoutChecks` (`SectionLayout{Modern,Tabler}IT`) measures, with `SectionLayoutProbe` (box arithmetic on the painted block of each child), that the gap
between blocks equals the section gap within 1px for text, paragraph, form and table, that the room below the last block is the padding and nothing more, and
that the probe reports the plain-Composite control and a section whose padding is switched off (negative controls). Axe-core 4.7.0 was run over the skeleton on
both presets, light and dark, with a temporary test (not kept): 0 critical, and 1 serious `document-title` (the test application serves an empty `<title>`).

### Levels fixture and clamp fixture (plan-372 slice K10b)

The same provider, two more additional profiles, so the provider set is still unchanged: **`sectionLevelsFixture`** serves a dashboard-like screen of three
nested levels ("Pumps" with a header action, a paragraph and a table, holding the panel "Pump 3 history" with a paragraph and a table, holding the detail group
"Last service" of key and value texts) and **`sectionClampFixture`** sections nested five deep, each with a paragraph and a table. `SectionLevelsChecks`
(`SectionLevels{Modern,ModernDark,Tabler,TablerDark,Stock}IT`; stock is `theme-disabled`, no screenshots) measures per level, at 1280 and 400 and with
`SectionLayoutProbe.measureLevel` / `levelViolations`: the padding of each level (card `p-3 p-md-4`, panel `p-3`, group `ps-3` and nothing else) and the gap
(16, 8, 4px) within 1px, the room below the last block equal to the padding, no text closer than 8px to a padded side; the panel surface against the card
surface in relative luminance (`MIN_SURFACE_LUMINANCE_DIFFERENCE`, 0.005; colours are read through a 1px canvas so Tabler's `oklch()` / `color-mix()` compare as
the sRGB the screen shows) and that the panel has no border; the group's start rule (at least 2px wide, solid, contrast against what lies behind it at least
`MIN_RULE_CONTRAST` 1.1, text at least 8px from it); and the heading sizes (Page title > level 1 > level 2 >= level 3 >= body, strict between 2 and 3 on Tabler).
Every limb has a negative control in the same class (a panel without padding, a group with the wrong gap, a panel on the card surface or with a border, a
group with a hairline transparent rule and glued text, inverted heading sizes). `SectionClampChecks` (`SectionClamp{Modern,Tabler}IT`) proves depth 4 and 5 draw the
level 3 look (`div role=group`, `h4`) with the true `data-level`, gap and padding per depth, and the K10a item-margin rules (`0px` below a paragraph and a table
that are blocks) at every depth. Screenshots: `React4J/docs/sections/levels-<modern|tabler>-<light|dark>-<1280|400>.png`. **Measured on the shipped sheets**
(relative luminance difference panel against card: MODERN light 0.044, dark 0.011; TABLER light 0.087, dark 0.0064, the panel is the darker one there; stock 0.054;
rule contrast against the panel: MODERN light 1.12, dark 1.63; TABLER light 1.26, dark 1.37; stock 1.24): the rule is visible but subtle on MODERN light. A
table inside a panel keeps its own `--bs-table-bg` (the body colour) and shows as a slab on the inset surface on MODERN, and as a lighter header strip on TABLER:
not changed by K10b (see the screenshots). Axe-core 4.7.0 (from the core-ui `node_modules`) was run over the levels fixture on MODERN and TABLER, light and dark,
and over the clamp fixture on MODERN light and TABLER dark, at 1280 and 400, with a temporary test (not kept): 0 critical, and the only serious findings are
`document-title` (the test application serves an empty `<title>`) and, on the clamp fixture on MODERN light only, `scrollable-region-focusable` on the
page frame's own `#react4j-main-content` (that fixture holds nothing focusable: no button, link or field), neither from Section markup.

### Roles fixture and sheet guards (plan-372 slice K10c)

The same provider, a further additional profile (`sectionRolesFixture`, so the provider set is unchanged), serves the dashboard of the section 17 roles: a level 1
SUMMARY of four stat tiles (plan-372 K1 replaced the four nested Sections: Online 8 SUCCESS with a TREND_UP icon and the caption "+1 since yesterday", Alerts 2 DANGER with a WARNING icon, Flow 4.2 m3/h INFO, Uptime 99.8 % NEUTRAL), a WARNING
"2 pumps report low pressure." with a detail text, a NOTE, and the section "Pumps" holding an ASIDE and a DETAIL. `SectionRolesChecks`
(`SectionRoles{Modern,ModernDark,Tabler,TablerDark,Stock}IT`; stock checks its dark mode too, by setting `data-bs-theme="dark"` on the root, see `extraColorModes()`) is the
sheet guard of the defect class "a Bootstrap utility class React4J maps must produce its intended effect on every served sheet", per role, computed in the browser at 1280
and 400: SUMMARY four tiles per row at 1280 and two at 400, gutters 16px within 1px, and at level 1 no border, no body padding, no background other than the page's, no shadow
and the tiles' outer edges within 1px of a sibling level 1 section; ASIDE text colour equal to the colour a `text-body-secondary` probe computes, contrast at least 4.5:1 with
its surface, and a font below the body's and below a detail section's; WARNING and NOTE a surface at least 8 (of 255) apart in one channel from the page and from the card, text
and lead contrast at least 4.5:1, lead weight at least 600, padding at least 12px on every side and no text closer than 8px to the edge of the surface. Colours are read through
a 1px canvas (Tabler's `oklch()` / `color-mix()`). Every limb has a negative control in the same class. **The guard was red on TABLER** (callout text 2.03:1 warning and
2.83:1 info in light, 4.47:1 info in dark) and the one `react4j-tabler.scss` rule makes it green (9.6:1 and more); MODERN and stock passed unchanged. Also checked: each role once,
no `aside` element, no `role="alert"`, unique ids, every `aria-labelledby` resolving (`DomIdProbe`), no sideways scroll at 400. Screenshots:
`React4J/docs/sections/roles-<modern|tabler>-<light|dark>-<1280|400>.png`. Axe-core 4.7.0 was run over the fixture on all presets, light and dark, at 1280 and 400 with a
temporary test (not kept): 0 critical; serious only `document-title` (the test application serves an empty `<title>`); moderate `heading-order` on the tiles' `h3` (the
untitled summary had no `h2` above them: a fixture artefact that K1's StatTile removed, see the next section).

### Stat tiles: tones fixture and sheet guards (plan-372 slice K1, kanban fcc6e0b3)

The roles dashboard's SUMMARY strip is four `StatTile`s (see above). A further additional profile of the same provider, **`statTileTonesFixture`** (`SectionWalkingSkeletonUI#tonesFixture`),
serves a SUMMARY strip of one complete tile (label, value, caption, icon) per `StatTile.Tone`, because the roles dashboard shows four tones and only one caption, and the contrast
guard needs every tone on screen. `StatTileChecks` (`StatTile{Modern,ModernDark,Tabler,TablerDark,Stock}IT`; stock checks its dark mode through `data-bs-theme`) is the sheet guard of
the defect class "a Bootstrap utility class React4J maps must produce its intended effect on every served sheet", at 1280 and 400: **the value is at least 1.4x the body font and at most
the Page title's computed size, and the label is below the body font** (measured: MODERN and stock 28px at 1280 and 23.2px at 400 = 1.75x / 1.45x of a 16px body, equal to the Page title
because both carry `fs-3`; TABLER 24px = 1.71x of 14px at both widths, equal to its Page title, through the hook rule; labels 14px on a 16px body, 12.25px on a 14px body), and **per tone the
caption and the icon contrast at least 4.5:1 with the tile surface** (minimum over all five tones: MODERN light 5.28, dark 6.10; stock light 6.84, dark 6.10; TABLER light 4.96, dark 6.49;
the NEUTRAL tone is the weakest in light mode, DANGER in dark mode). Also checked: the tone colour reaches the caption and the icon and never the value or the label, five tones give five caption colours,
and the served bundle holds the tile markup (freshness). Every limb has a negative control in the same class (a value at the body size and a label larger than the body, a value of 3rem above the
Page title, a caption and an icon in the surface colour). **The guard was first red** with `fs-3` and a floor of 1.5x: 23.2px = 1.45x at 400 on MODERN (light, dark) and stock; the invoking orchestrator changed the property to the pair above (an `fs-2` value, 32px at 1280, would be louder than the 28px Page title). The tiles of a summary row being equally high is checked in
`SectionRolesChecks.testTheStatTilesOfEachSummaryRowAreEquallyHigh` on the roles dashboard, whose tiles differ in content (only the first has a caption), with a negative control (`height: auto`
and top-aligned items: 104.4 against 82.9px on TABLER). **Screenshots**: `SectionRolesChecks` also writes the summary strip alone to
`React4J/docs/stattiles/summary-<modern|tabler>-<light|dark>-<1280|400>.png` (beside the existing `docs/sections/roles-*.png`). Axe-core 4.7.0 was run over the roles fixture on all presets, light
and dark (stock dark too), at 1280 and 400, and over the tones fixture on MODERN light and TABLER dark, with a temporary test (not kept): 0 critical, and the only finding is the serious
`document-title` (the test application serves an empty `<title>`); the K10c moderate `heading-order` on the tiles is gone. `StatTileTonesFixtureLintTest` is the K10d dogfood class for the tones fixture (clean).

### Empty state: fixture and sheet guards (plan-372 slice K5, kanban b01805a5)

A further additional profile of the same provider, **`emptyStateFixture`** (`SectionWalkingSkeletonUI#emptyStateFixture`), serves a WIDE Page "Monitoring" with the level 1 section "Pumps" whose content is an
`EmptyState`: ADD icon, title "No pumps yet", text "Add a pump to start monitoring it." and a primary "Add pump" button as the action. `EmptyStateChecks`
(`EmptyState{Modern,ModernDark,Tabler,TablerDark,Stock}IT`; stock checks its dark mode through `data-bs-theme` and writes no screenshots) is the sheet guard of the defect class "a Bootstrap utility
class React4J maps must produce its intended effect on every served sheet", at 1280 and 400: **the icon is larger than the title and the title larger than the text, the title is at least 1.15x the body font,
the muted text contrasts at least 4.5:1 with its surface, and the block and each of its parts are centred within 1px of the centre of their container**; the action is a real button with its name. Measured: see
"EmptyState client" in `react4j-core-ui/CLAUDE.md` (MODERN and stock icon 32 / 24.8px, title 20px, text 16px; TABLER 24 / 20 / 14px; text contrast 5.28 light and 7.28 dark on MODERN, 6.84 and 7.28 on stock,
4.96 and 7.32 on TABLER). Every limb has a negative control in the same class (an icon and a title at 0.5rem, a title and an icon at the body size, text in the surface colour, items aligned to the start, a block at half width).
**The guard was first red on TABLER** (both ITs: title 12px, not larger than the 14px text and under 1.15x the body, with the two hook rules in `react4j-tabler.scss` neutralised) and green with them; MODERN and stock
passed unchanged. Screenshots: `React4J/docs/emptystate/empty-<modern|tabler>-<light|dark>-<1280|400>.png`. `EmptyStateFixtureLintTest` is the K10d dogfood class for this fixture (clean). Axe-core 4.7.0 was
run over the fixture on all presets, light and dark (stock dark too), at 1280 and 400 with a temporary test (not kept): 0 critical, and the only finding is the serious `document-title` (the test application serves an empty `<title>`).

### Responsive cells and description list: fixture and sheet guards (plan-372 slices K3a and K3b, kanban 08948b4b)

A further additional profile of the same provider, **`responsiveFixture`** (`SectionWalkingSkeletonUI#responsiveFixture`, provider set unchanged), serves a WIDE page "Partners": the level 1 section
"Layout" holds a grid of three cells, each `withColumnSpan(MD, 6)` and `withColumnSpan(LG, 4)` (the third `withColumnSpan(MD, 12)` and `withHiddenBelow(MD)`), and the level 1 section "Partner" holds a
`DescriptionList` of six items (Name, Status as a success `Badge`, Contact person, Email, Phone, Address). `ResponsiveLayoutChecks` (`ResponsiveLayout{Modern,ModernDark,Tabler,TablerDark,Stock}IT`, 13
tests each; stock checks dark through `data-bs-theme` and writes no screenshots) is the sheet guard of the defect class "a Bootstrap utility class React4J maps must produce its intended effect on every
served sheet", computed in the browser: **cells** at 1280 a third of the row each on one line, at 800 (md) 6, 6 and 12 of 12 with the third wrapped below, at 400 stacked at the full row width with a shared
left edge; **the hidden cell** `display: none` at 400 and displayed at 800 and 1280; **the list** one `dt` and one `dd` per item, side by side from sm (the term a third of the list at 1280, on one
line) and stacked at 400 with a shared left edge, one badge; **the term contrast** at least 4.5:1 (measured 4.96 TABLER light, 5.28 MODERN light, 6.84 stock, 7.28 MODERN dark, 7.32 TABLER dark);
**axe-core** 4.7.0: nothing critical, every serious finding printed with its source (only `document-title`, the test application's empty `<title>`). Every limb has a negative control in the same class
(cells forced to full width at 1280 or to half width at 400, a cell displayed at 400 or hidden at 1280, a list stacked at 1280 or side by side at 400, a term in the surface colour: lowest contrast 1.0).
Screenshots: `React4J/docs/descriptionlist/descr-<modern|tabler>-<light|dark>-<1280|400>.png`. `ResponsiveFixtureLintTest` is the K10d dogfood class for the fixture (clean).

### Form button row and visibility toggle: fixture, checks and the login template (plan-372 slice K4, kanban 52b31e80)

`LoginSetupTemplate` (the D1 template) now applies both: its form is wrapped in one level-1 `Section` (`Page#addSection`, untitled: the card is the surface of an auth
screen), the form calls `withButtonRow()` and both password inputs call `withVisibilityToggle()`. Vertical centring is not built (a candidate for the user). Its checks were
adapted, not loosened: `FormGeometryProbe` ignores the visibility toggle when it looks for "the first button", measures the input GROUP when an input has a toggle and
reports the button's right offset and widths; `LoginSetupTemplateChecks#formViolations(phone)` now asks for a right-aligned natural-width button at 1280 and a button as wide as the
input at 400, and a new test pins the Section, the two toggles and the button row. The negative control for the page rules also switches the Section's padding off, because the
card now keeps the form off the window edge by itself (without that the probe correctly reported nothing).

A further additional profile of the same provider, **`formButtonRowFixture`** (`SectionWalkingSkeletonUI#buttonRowFixture`, so the provider set is unchanged), serves a NARROW
page "Sign in": one section, a form with two password inputs (each with a toggle, the first with a help text) and a button row "Cancel" then "Sign in"; "Sign in" answers with a
validation message on the first password. `FormButtonRowChecks` (`FormButtonRow{Modern,ModernDark,Tabler,TablerDark,Stock}IT`; stock also checks dark through `data-bs-theme`) is the sheet
guard of the defect class "a Bootstrap utility class React4J maps must produce its intended effect on every served sheet": at 1280 the two buttons are side by side, in declaration order, at
their natural width (at most 0.6 of the input above) with the last one flush (within 1px) with the right edge of the input group; at 400 they are stacked with a gap and each as wide as that
group, and the page does not scroll sideways. The toggle switches `type`, flips `aria-pressed` and its name, keeps the focus on itself and the typed value, and sends no `/ui/event`;
two toggles are distinct and each `aria-controls` resolves to exactly one input (`DomIdProbe`, no duplicate id, no dangling reference); the validation feedback is the last child of its
group and stays while the password is shown; the glyph contrasts at least 3:1 with its surface (WCAG 1.4.11); **the toggle's border colour and width equal the border of the input beside it
in every colour mode** (computed through a 1px canvas, so Tabler's `oklch()` compares as sRGB; shown red first on MODERN: toggle 108,117,125 against input 228,231,236, fixed by Bootstrap's `input-group-text` class in `Input.tsx` (the `border` utility measured wrong on Tabler: translucent, 34,34,34 at 0.12 against 229,229,229))
and the toggle shows a focus ring (a box-shadow or an outline) when Tab reaches it from the input. Each of the two has a negative control (a darker toggle border; the ring switched off). Negative controls in the same class: the probe, with the row forced to a
stack at 1280 and to one line at 400, reports the violation. The served bundle is checked for the new class strings first (freshness). Axe-core 4.7.0 (from the core-ui
`node_modules`) was run over the login-setup template on all presets, light and dark (stock dark through the attribute), at 1280 and 400, with the password hidden and shown, with a temporary test
(not kept): 0 critical; the only finding is the serious `document-title` (the test application serves an empty `<title>`), the same as for every earlier fixture. The template screenshots
under `React4J/docs/templates/login-setup/` were refreshed by `LoginSetupTemplate*IT`.

### Table fixture and guards (plan-372 slice K2, kanban bcd233e2)

A further additional profile of the same provider, **`tableFixture`** (`SectionWalkingSkeletonUI#tableFixture`, provider set unchanged), serves a WIDE page "Monitoring" with the level 1 section
"Pumps" holding the "Pumps" table (eight rows, six columns, `COMPACT`, `withHover`, a row-actions menu per row with Edit, Restart and Delete, in `.table-responsive`), the level 2 panel
"Pump 3 history" with a table and the level 3 group "Last service" with a table. `TableChecks` (`Table{Modern,ModernDark,Tabler,TablerDark,Stock}IT`, 20 tests each; stock checks dark through
`data-bs-theme` and writes no screenshots) measures, at 1280 and 400: compact cell padding below regular; hover and stripe backgrounds differ from a plain row (a real pixel of the cell
screenshot, because Bootstrap draws both as box-shadow tints); the open row menu inside the viewport, unclipped with every edge midpoint reachable (`OverlayProbes`) **and beside its own toggle**
(`menuDetachedFromToggle`), inside the responsive wrapper at 400; the cells of a table in a level 1, 2 and 3 section equal the section surface (`th` cells are reported separately: Tabler draws a
tinted header strip on purpose, measured 250 against 255 / 245 in light and 38 against 30 in dark at level 2 and 3) and keep a visible row rule; Enter and Space open the menu and the arrow keys
move through its items; the 8-row table fits a 1280x800 viewport (bottom 505.9px on MODERN light); axe-core 4.7.0 over the page with an open row menu has no `aria-allowed-attr` and nothing
critical, every serious finding printed with its source (only `document-title`, the test application's empty `<title>`). Every limb has a negative control in the same class. **Red first:** with
`DropdownItem.tsx` at HEAD axe reported `aria-allowed-attr (critical)` on `<a ... aria-selected="false" role="button">`; with no `custom.css` rule the surface check failed on levels 2 and 3 on MODERN
and stock (cells [247,248,250] against the panel [241,243,246]); the menu-beside-its-toggle check failed at 1280 (toggle at y 469, menu at y 732) before the popper settle modifier.
Screenshots (one row menu open): `React4J/docs/tables/tables-<modern|tabler>-<light|dark>-<1280|400>.png`; the K10b `docs/sections/levels-modern-*.png` were refreshed because their tables now take the
surface. `TableFixtureLintTest` is the K10d dogfood class for this fixture (clean).

**K2b: name links and the selected row.** The pumps section of the fixture is built inside a `RerenderingContainer` from server state (`selectedPump`, pump 3 at first, `TABLE_INITIAL_PUMP`): the pump names are
`Table.Cell#withLink`, a click selects that pump (the row is `withSelected`) and the panel title follows it (`SectionWalkingSkeletonUI.tablePanelTitle(n)`, "Pump 3 history" at first). `TableChecks` gained, on every preset
and mode at 1280 and 400: the link text on the baseline of the cell beside it and on the left edge of its column header within 1px, and no taller than the line (so a COMPACT row is not inflated); the selected row tinted
(a pixel differs from a plain row), its cells at font weight 600 or more against 400 or less for every other row, `aria-current="true"` on exactly one row and no `aria-selected`; a click selects that row alone and moves the history
panel; Enter and Space on the focused link select the pump, and the link still holds the focus and shows a ring afterwards (a box-shadow or an outline, `:focus-visible`); axe (the existing test) now runs over a page
with a selected row. Negative controls: padding or another size on the link, a missing hook class on TABLER, a forced 40px minimum height on every sheet, a selected row without its weight, without its tint, a second
`aria-current` row and an `aria-selected` row, and a link that holds no focus. A check that selects another pump puts pump 3 back (`selectInitialPump`), because the fixture state is shared by the tests of one context.

**K3d: the pumps table is stacked below md.** The fixture's pumps table calls `withStackedBelow(Breakpoint.MD)`, so at 400 it is stacked records (one per pump, six title/value pairs each, the row menu at the top
right) and at 1280 the table of K2 and K2b. `TableChecks` changed accordingly and nothing was loosened for 1280: the **phone-width** limbs that measured the table at 400 (compact padding, hover and stripes,
link baseline and header edge, the selected row's cells, the sideways scroll of the wrapper and the wrapper clipping control) are now desktop-only, the scroll test became
`testThePumpsTableFitsItsResponsiveWrapperAtDesktopWidthAndIsNoLongerAScrollingTableAtPhoneWidth`, the level 1 surface limb skips the level 1 table when it is stacked, and the **row menu, id, screenshot and axe-at-1280 tests still
run at 400 and now exercise the records**. `TableStackedChecks` (`TableStacked{Modern,ModernDark,Tabler,TablerDark,Stock}IT`, 16 tests each; stock checks dark through `data-bs-theme`, no screenshots of its own) is the guard of the
stacked form, at 400 unless stated: every record holds all six fields, visible and inside the viewport, with the six column titles once per record in column order, and `html`, `body`, `main` and the Section have
`scrollWidth <= clientWidth`; at 1280 a table with the six headers (plus the hidden Actions one) and no records; a resize from 1280 to 400 and back switches the form, an open menu is gone after the switch and Tab still
reaches a control; ids are unique and every reference resolves in both forms with a menu open (`DomIdProbe`); the row menu of pumps 1, 3 and 8 opens beside its own toggle, unclipped (`OverlayProbes`), `position: fixed`,
and the toggle is within 24px of the top right of its record; a click on a record's link selects that record alone and the history panel follows; the selected record's text is at weight 600 or more, every other at 400 or
less, its background differs from every other record's by at least `MIN_PIXEL_DIFFERENCE`, and exactly one record has `aria-current`; axe-core at 400 with a menu open: no `aria-allowed-attr`, nothing critical, every
serious finding printed with its source (`K3d axe serious [...]`). Negative controls in the same class: a hidden field, a missing title and a list forced wider than the phone; a menu clipped by an overflow list; a toggle
moved off the top right; a record without weight, without tint and a second `aria-current`; two toggles sharing an id; a role=list with a non-listitem child through axe; a page with neither or both forms.
**Red first**: with the fixture's `withStackedBelow` removed, `TableStackedModernIT` and `TableStackedTablerIT` ran 32 tests, 8 failures and 14 errors (the 400 field check, selection, menu, axe, resize and the clipping
and toggle controls, which need the records); green with it. The 400 screenshots in `React4J/docs/tables/` now show the stacked records with the menu open on pump 3.

### Touch targets and the form gate (plan-372 section 39, K9 fix round 1, F1)

A further additional profile of the same provider, **`controlSizesFixture`** (`SectionWalkingSkeletonUI#controlsFixture`, provider set unchanged), serves a WIDE page "Controls": the section "Record" holds one form (a text input, a
password input with its visibility toggle, a select, a checkbox, a switch, the acknowledgement checkbox, a button row of "Cancel" (link variant), "Preview" (small outline) and "Delete record" (danger, **gated by the
acknowledgement**, `Form.ButtonFormElement#withDisabledUntilChecked`; its handler still checks the box on the server and answers with a validation message on the checkbox, `CONTROLS_NOT_ACKNOWLEDGED`, or with the confirmation
`CONTROLS_DELETED`)), a standalone button and a standalone dropdown; the section "Pumps" holds a COMPACT table stacked below md whose pump name is a link and whose three rows have a row menu.

- **`TouchTargetChecks`** (`TouchTarget{Modern,ModernDark,Tabler,TablerDark,Stock}IT`, 9 tests each; stock checks dark through `data-bs-theme`; K9 fix round 1, user approval 2026-12-17: WCAG 2.5.5, the 44px floor). At 1280 and at 400 every kind of
  `KINDS` (form buttons of the link, small outline and regular variants, a standalone button, the standalone dropdown toggle, text, password and select inputs, the password toggle (`.input-group-text`), the control plus label of a checkbox
  and of a switch, the checkbox label, the row menu toggle) and the items of an open standalone menu and of an open row menu measure at least 44.0px; at 400 so does the name link of a stacked record. **An absent kind is a violation**,
  so a selector that matches nothing cannot pass; every measurement is printed (`K9R1 floor <sheet> <width> <mode>: '<kind>' n x, smallest Npx`). A click 2px inside the top and 2px inside the bottom of the 44px target of each
  checkbox and switch toggles it (the height is clickable, not only painted). At 1280 the name link of a table cell is NOT padded out (under the floor) and the cell keeps its compact padding. **Negative controls in the class:** the same probe on a page
  whose floor rules are switched off (`min-height: 0 !important`) must name EVERY kind (and the record link at 400); a 43px select is reported; a checkbox label shortened to its text fails the click probe; a link padded to 44px inside a
  desktop cell is reported. **Red first** on the unchanged client (`custom.css` at `origin/master`): MODERN measured 42.8px for every button, input, select and addon, 24.8px for a checkbox or switch target, 31.7px for the row toggle, 32.8px
  for a menu item; TABLER 40px (buttons, inputs, addon), 28px (small button and row toggle), 20px (checkbox), 36px (menu item), 20px (record link); 6 of 9 tests red on each sheet. Green after: every kind 44.0px on all five.
- **Icon-only controls are 44 wide as well (K9 fix round 2, R2-F).** Round 1 measured the row-action toggle of a stacked record 34.8px wide while the height guard was green (it read heights only). `TouchTargetChecks#testEveryIconOnlyControlIsAtLeast44PixelsWideAndHighAt{Desktop,Phone}Width` measures width AND height of every visible control with no text of its own (visually-hidden labels do not count), at 1280 and 400, on all five sheets; a row menu toggle and a password toggle must both be on the page (absence is a violation). Negative controls: `min-width` switched off names the row toggle with its narrow width (printed as `K9R2 icon-only BEFORE`), and both toggles forced to 43px are reported. `custom.css` got `min-width: 44px` on `.btn:not(.react4j-inline-link)` and `.input-group-text`.
- **`FormGateChecks`** (`FormGate{Modern,ModernDark,Tabler,TablerDark,Stock}IT`, 6 tests each): the button is disabled (the native attribute, and visibly: lower opacity than an enabled button) until the box is ticked, enabled as soon as it is
  ticked and disabled again when it is unticked, at 1280 and 400, with no `/ui/event` request; while disabled its accessible name is its text and its accessible description is the checkbox's label text
  (`assertThat(...).hasAccessibleName / hasAccessibleDescription`, Playwright 1.44), once enabled the description is empty; every id reference resolves in both states (`DomIdProbe`); a click on the label text, which is a `span` now, still ticks the box. **The
  second line is proven on the wire:** React ignores a click on a button whose property says disabled, so removing the attribute in the page cannot press it; instead the event of a legitimate click is captured and replayed through
  `page.request()` with `ack` set to `false`: the server answers with `CONTROLS_NOT_ACKNOWLEDGED` and not `CONTROLS_DELETED`, and the legitimate event is answered with `CONTROLS_DELETED`. Enter in a field is NOT tested in a browser (a form
  with two text fields has no implicit submission without a submit button, so such a test cannot fail): `Form.gate.test.tsx` (jest) pins that `handleSubmit` presses the first enabled button and so never the gated one. Negative controls: a
  button enabled while the box is unticked, a missing `aria-describedby`, a disabled button drawn like an enabled one and an enabled button for the ticked state are each reported by the state probe. **Red first** with `Form.tsx` and `FormCheckbox.tsx` at `origin/master` (the Java API
  present, the client ignoring the field): 5 of the 6 tests red.
- **`TableStackedChecks`** was adapted, not loosened: the fields are now `dl dt` / `dl dd` (the first column is the TITLE LINE, `.react4j-table-record-title`, whose text must be "Pump N"; the five other titles must be present once per record in
  column order and visible), the click limbs use the link in the title line, the toggle control moves the head instead of the record. New limbs: `shapeViolations` (per record the title line is above every field; the five fields stand in
  exactly two columns and ceil(5/2) = 3 lines; each label is above its value, smaller than it and not the value's colour; nothing is a direct child of the list) with negative controls (one column, a title not first, a label beside its value), and
  `testARecordIsNotTallerThanTheOldShapeWasAndClearlyShorterWhenTheValuesWrap`: the old shape is rebuilt in the page from the HEAD markup and measured under the same sheets and with the 44px rules switched off (what the framework drew before);
  the record may not be taller than the old shape under the same sheets (short values) and must be at least 10% shorter when the values wrap (40 characters). Measured on MODERN, light, at 400, per record: short values 189.5px now, 209.0px old
  shape under the same sheets, 189.8px old shape before the floor; wrapping values 249.5px now, 333.0px and 313.8px.
****No overlap within a record (K9 fix round 2):** `TableStackedChecks#testAtPhoneWidthNoTwoBoxesWithinARecordOverlap` measures the painted boxes of each record (title, each label's and value's text lines, the row menu toggle) and reports any two that intersect by more than 0.5px on both axes unless one contains the other (the rubric check C2 allows 1px). Red first: every label overlapped its value by 1.5px, and the lines of a wrapped value overlapped each other (1px on MODERN and stock, 3px on TABLER; `testAtPhoneWidthNoTwoBoxesOverlapWhenTheValuesWrapOntoSeveralLines`), because the font's content area is taller than the 1.25 line of `lh-sm`; label and value are `lh-base` now (the row gap `gy-1` became `gy-0`, so a record is still no taller than the old shape). **Text inset:** every record has `px-2`; `testAtPhoneWidthTheTextOfEveryRecordStandsAtLeast8PixelsInsideItsEdge...` measures the distance of the title text, the first value and the row toggle from the record edge (at least 8px, the selected tinted record included, and equal between records), with negative controls (no horizontal padding; padding on the unselected records only). Red first: 0px. Round 1 C1 failed on exactly this (text flush with the tint of the selected record). Negative controls: a value pulled 3px into its label, a title line pulled over the fields, and a page with no records (too few boxes). One deliberate exception to the floor:** the diagram viewer control band (.diagram-viewer-controls, plan-274 S3b) stays at 40px with 31px controls because DiagramViewerZoomOverflowIT and TablerThemeIT calibrate its geometry; its buttons are bare <button>s outside the .btn floor and custom.css resets the min-height of its select (.diagram-viewer-controls > select). Without that reset the band measured 53px and both classes went red (13 failures in the first full run).

### Structure lint dogfood (plan-372 slice K10d)

`SectionFixtureLintChecks` (package `org.omnaest.react4j.sectionlint`, plain surefire, no browser; abstract, so surefire does not run it itself) fetches the real
`GET /ui` of one `SectionWalkingSkeletonUI` profile through MockMvc over `MockApplication` (filters off) and asserts that `SectionStructureLint.findingsIn` returns
exactly the findings the fixture was BUILT for, and that the served document holds sections (so an empty list means "clean", not "nothing read"). One concrete class
per profile, each its own Spring context (the default root is created once per context): `SectionSetupScreenLintTest` (clean), `SectionLevelsFixtureLintTest`
(clean), `SectionRolesFixtureLintTest` (clean), `SectionGapFixtureLintTest` (exactly one CARD_IN_SECTION: the section "Nested table" holds a Card directly, which that
fixture needs in order to show a table inside a card keeps its look) and `SectionClampFixtureLintTest` (exactly DEEPER_THAN_LEVEL_3 at depths 4 and 5, which it is
built to reach). A new Section fixture profile needs a class here; a fixture that is not clean on purpose states its findings, and one that was clean and starts
reporting one is red.

## Master-detail template and checks (plan-372 slice K3c, kanban 08948b4b)

`MasterDetailTemplate` (package `org.omnaest.react4j.template`, `@Template(name = "master-detail")`, registered in `TemplateGalleryUI`) is the screen template for a list with a selected record: a `WIDE` page "Partners"
holding one `MasterDetails` (list 7 of 12, details 5, from md) built only from the new blocks inside one rerendering container whose state (selected partner, whether a phone shows the details, a revision per partner)
is created per `apply`, so each served root has its own eight in-memory partners. Master: a level 1 Section "Partners (8)" with a COMPACT hoverable table, names as `Cell.withLink`, city, status as a `Badge` and email inline,
`withSelected`, a row action menu (Edit, Delete) and `withStackedBelow(MD)`; Delete removes the partner and shows a NOTE section above the table (the acknowledgement modal is the crud-list template's job). Details: a level 1
Section of role DETAIL titled with the partner's name, a `DescriptionList`, and a `Form` with `withContextKey("partner-<id>-r<revision>")` and `withButtonRow()` (Cancel, then Save last; Save validates the name, stores the values
and bumps the revision so the form starts again from the stored data; Cancel only bumps it). **The field names carry the form key too** (`name-partner-2-r0`): the browser sends the data of every context it holds with each event and the server
merges it BY FIELD NAME into the form it renders next, so equal field names in two record forms carried the previous partner's typed values into the next form (and into a Cancel that starts again); measured red: after
selecting another partner the City input still showed the first partner's city while the server held the right one (a `withContextKey` change alone does not prevent it; reported to the orchestrator). **It opens with a summary and, when partners are pending, the key message (plan-372 section 39, K9 fix round 2, R2-F):** the whole page is now built inside the rerendering container (so the numbers follow a save or a delete), opens with a `Section.Role.SUMMARY` of four `StatTile`s (Partners, Active, Pending, Inactive; the Pending tile has the WARNING tone, icon and caption only while something is pending), and directly after it, before the list, a `Section.Role.WARNING` whose title is the one bold sentence with the count and the entries ("2 partners are pending: Cascade Water Ltd and Grundwasser Nord.", `PENDING_ONE` / `PENDING_MANY`) followed by one explanatory sentence; with nothing pending there is no message. `MasterDetailTemplateChecks` pins both (the tiles' numbers, document order summary, message, list, the bold weight, and the message following the statuses down to none) with `@Order(0)` and `@Order(MAX - 1)`. **It opens with the first partner selected** (plan-372 section 39, F2: the detail and the form are visible at once, Save is the one filled primary; the phone still opens on the list, `detailsActive` is false, so tapping a name opens the detail); the `EmptyState` "Select a partner to see and edit it" shows only when nothing can be selected (the selected partner was deleted). `withActivePane` follows the selection and "back" (`withBackAction("All
partners", ...)`) only switches the pane: the selection survives it, so the list shows the selected row and the focus returns to its link.

`MasterDetailTemplateChecks` (`MasterDetailTemplate{Modern,ModernDark,Tabler,TablerDark,Stock}IT`; stock checks dark through `data-bs-theme`; Modern/Tabler light and dark write screenshots to
`React4J/docs/templates/master-detail/master-detail-<modern|tabler>-<light|dark>-<desktop|phone-details>.png`, Modern light also `-phone-list.png`) runs in a real browser, with `@TestMethodOrder`: the test that needs "nothing
selected" is `@Order(0)`, the screenshots `@Order(MAX-1)` and the one test that deletes a partner `@Order(MAX)`, because the selection and the partners are server state shared by the tests of one Spring context. Checks: **1280**
both panes side by side, the list wider, the back action hidden, the selected row bold (weight at least 600, the others at most 400) and tinted, its link at least 4.5:1 against the painted tint and carrying `text-body-emphasis`;
**400** only the active pane (list alone, then details alone with the visible back action), back returns to the list with the focus on the selected partner's link and a negative control for the scoping (a navigation link
`aria-current="page"` is never the target, a focus left on body and a focus on another partner's link are reported), no sideways scroll; **O3** switching partners shows the new partner's data and saving one changes no other;
the empty state; unique ids and resolving references at both widths with a row menu open (`DomIdProbe`); axe (0 critical, 0 serious `color-contrast`, every other finding printed as `K3c axe ...`); `SectionStructureLint` and
`ContextIdConflictLint` clean over the real `/ui`. The probes have negative controls in the same class (panes forced to stack, the back action forced visible, an unbold selected row, a transparent link, both panes shown at 400).
`TableChecks` and `TableStackedChecks` gained the selected link contrast guard on the pumps fixture (`testTheNameLinkOfTheSelectedRowContrastsAtLeast4Point5...`, `testTheLinkOfTheSelectedRecordContrastsAtLeast4Point5...`) with
negative controls (`testTheLinkContrastGuardReportsALinkPaintedInTheColourOfItsBackground` and its record twin).

## Crud-list template, acknowledgement checkbox and master-detail polish (plan-372 slice K7a1, kanban 71a8d92d)

`CrudListTemplate` (`@Template(name = "crud-list")`, registered in `TemplateGalleryUI`): a WIDE page "Pumps" with a primary "New pump" page action, a COMPACT hover table (`withStackedBelow(MD)`,
names as `Cell.withLink` that open Edit, status `Badge`, a row menu with Edit and Delete), an Edit/New modal form (`withContextKey`, key-bearing field names citing kanban ab00fd37, `withButtonRow`, Cancel
`Variant.LINK`, Save PRIMARY last, validation through messaging), a small Delete modal (names the record, bold lead "This cannot be undone.", an acknowledgement checkbox, DANGER Delete), a NOTE section
naming the deleted pump and an `EmptyState` with its own "New pump" action when no pump is left.

- **One rerendering container holds the whole screen, Page included.** An event refreshes only the rerendering container enclosing the control that raised it, so a `Page.addAction` button outside any container
  changes state and shows nothing (found red: the header "New pump" did nothing). It also keeps the subtitle count live (`Page.withSubtitle` is static per render).
- **The acknowledgement is a gate in the browser and a check on the server** (plan-372 section 39, F2): the Delete button is `withDisabledUntilChecked(acknowledged)`, and the handler still answers an unticked
  event with a validation message on the checkbox (`messaging.addValidationMessage(field, INVALID, ...)`). The same pair guards `LoginSetupTemplate`'s "I understand the master password
  cannot be recovered" before "Create vault". Since the button cannot be pressed unticked, the checks prove the server line on the wire (`AcknowledgementWire`: the event of a legitimate click is captured,
  its acknowledgement field set to false, and replayed through the browser's request context; the crud-list test aborts the legitimate request so that nothing is deleted by it). The delete form key and the checkbox field name carry an `openings` counter, so a reopened dialog starts unticked.
- **Checks:** `CrudListTemplateChecks` (`CrudListTemplate{Modern,ModernDark,Tabler,TablerDark,Stock}IT`, 16 tests; Modern light also writes the delete dialog screenshot; stock writes none) with `@TestMethodOrder`:
  the pristine page is `@Order(0)`, screenshots `@Order(1)`, the test that deletes every pump through the UI and checks the empty state is `@Order(MAX)`, because the pumps are server state shared by the
  tests of one Spring context (`openAt` closes a leftover dialog with Escape). Screenshots: `React4J/docs/templates/crud-list/`.
- **Known, printed and not gated:** (1) `aria-dialog-name` on every `Modal` was a framework gap (kanban b7766818), closed by K7a2 (see below) and now gating; (2) MODERN light `invalid-feedback` colour contrast in the refusal state, printed as
  `K7a1 REFUSAL-STATE FINDING` (kanban 34bb97a9); (3) `document-title` (the test application's empty title).
- **Warning before the form (plan-372 section 39, K9 fix round 1, F2b).** The skill's rule "an irreversible consequence is stated in a bold sentence before the control that commits it, never only in a page subtitle, a field
  hint or the checkbox label": `LoginSetupTemplate` (the consequence is the screen's task) has a `Section.Role.WARNING` section (`WARNING_LEAD` as its bold title, `WARNING_TEXT` as its content) between the page header and
  the form, and its subtitle is neutral; `SettingsTemplate` (one group of a larger page) opens its Delete account group with a nested WARNING section before the form. `WarningBeforeFormProbe` (browser test sources) measures the
  rule on the served page: exactly one `[data-role='warning']` and one form in the scope, the warning visible, not the form's ancestor, before it in document order and above its top, opening with the lead sentence drawn at weight
  600 or more, and no control of the scope before it; its positive and negative controls (a warning after the form, none, a plain lead, a control before it, another lead) are `assertTheProbeCanFail`, run from one test in each of the two
  checks classes. **Red first:** the new tests failed against the unchanged templates (no WARNING section; the Delete account button enabled on the unticked page); the Settings refusal that used to be a click on the enabled button is now only
  reachable on the wire, so `SettingsTemplateChecks` gained the gate pair of the login template (`testDeleteAccountIsDisabledUntilTheAcknowledgementIsTickedAndEnabledOnTickAtBothWidths`,
  `testAnEventSentWithTheGateBypassedIsRefusedByTheServerAndTheAccountStays`), and the old click test lost only that click.
- **LoginSetup additions:** the acknowledgement checkbox, tests for its placement, the refusal and the axe/lint runs, `LoginSetupTemplate{Stock,TablerDark}IT`; screenshots gained `modern-dark-phone`,
  `tabler-dark-desktop`, `tabler-dark-phone`, `tabler-light-phone`.
- **MasterDetail polish:** Cancel is `Variant.LINK`; the phone back action is a `Button.Style.LINK` at natural width (`MasterDetailsImpl`, see the core-components CLAUDE.md); the screenshot test is `@Order(1)` with
  pristine assertions; `backActionViolations` (width above 0.6 of its cell = stretched, a non-transparent background = filled) is asserted at 400 and has its own negative control.
- **Template index** now lists three templates (`TemplateIndexChecks`).

## Dashboard and settings templates, and the Modal accessible name (plan-372 slice K7a2, kanban 71a8d92d and b7766818)

`DashboardTemplate` (`@Template(name = "dashboard")`) and `SettingsTemplate` (`@Template(name = "settings")`), both registered in `TemplateGalleryUI`, so `TemplateIndexChecks` now lists five templates. Their checks
share `TemplateScreenChecks` (the abstract base: open at a width and settle, the sideways-scroll / clipped-element / duplicate-id / dangling-reference probes with their negative controls in `assertProbesCanFail`, axe,
the stock sheet's dark mode through `data-bs-theme`, the screenshots to `React4J/docs/templates/<name>/`); `DashboardTemplate{Modern,ModernDark,Tabler,TablerDark,Stock}IT` and `SettingsTemplate{...}IT` are the five
presets of each.

- **Every template IT keeps its root.** The template ITs start with `ROOT_KEPT_PROPERTY` (`ui.cache.duration=86400`; `TemplateScreenChecks.ROOT_KEPT_PROPERTY`, also `CrudListTemplateChecks` and `MasterDetailTemplateChecks`): the
  served root is a cache element that the server builds again after `ui.cache.duration` (10 seconds by default), building it again re-runs the template's `apply`, and that resets the sample data, the selection and the dialog state
  a test holds across many seconds. Without it a template IT that holds state for more than 10 seconds flakes (found in K7a1: two of three full runs failed), so the precondition is explicit, not left to the timing. A new template IT
  that keeps server state across seconds takes it too, and waits on the asserted state, never on a sleep.
- **`dashboard`:** a `WIDE` page "Pump overview": a SUMMARY section of four `StatTile`s (Pumps, Total flow, Needs attention in the DANGER tone and the only toned tile, Last service; the values are computed from the
  eight sample pumps), then the section "Pumps" with a COMPACT hover table (`withStackedBelow(MD)`, name links that select the pump and move the detail line in the section subtitle, location, status badge, flow and last
  service inline; the pump in fault is the selected row, bold on a tint, location and last service `Text.Style.MUTED`), then a NOTE section with one sentence. No filled button. The page sits in one rerendering container (the
  link changes server state). `DashboardTemplateChecks`: the first section is SUMMARY with the four tiles, the table has all five declared columns visible at 1280 (header and every cell inside the viewport, not clipped) and
  stacked records with all five fields at 400, the emphasis (one `aria-current` row, weight, muted cells), no filled button, the click moves the selection (last, `@Order(MAX)`), ids, clipping, axe and the two lints. **F2 finding (section 39, no change made):** the dashboard already opens with its most urgent pump selected, and the detail of the selected pump is
  one sentence in the section subtitle that repeats the row's own location, status and last service (the flow is only in the row). No detail section was added: the brief's five pump facts are exactly the five columns, so a
  section would repeat them. The weakness is on a phone, where the sentence sits above eight stacked records, so tapping a name far down changes text that is off screen (`-phone-detail-full.png` shows it).
- **`settings`:** a `DEFAULT` page "Settings" with one section per group (Profile, Notifications, Security, Delete account), each holding ONE `Form` with its own `withContextKey("settings-<group>-r<revision>")` and
  `withButtonRow()`: Cancel as `Variant.LINK` first (it raises the group's revision, so the form starts again from the stored values), the primary Save last; on/off settings are `CheckboxType.SWITCH` (the committed API has
  no other on/off element), choices are drop downs; Save stores only its own group and answers with a `VALID` message. Delete account is acknowledged: a nested `Section.Role.WARNING` section opens the group before its form (bold lead sentence as its title, the
  consequence as its content; plan-372 section 39, F2b), then the checkbox, then the `DANGER` button, which is `withDisabledUntilChecked` and whose handler still answers an unticked event with a validation message on
  the checkbox (proved on the wire with `AcknowledgementWire`, the legitimate request aborted so that the account stays). **The field names carry the key too**, with the same comment citing kanban ab00fd37 as the other templates. `SettingsTemplateChecks`: four sections and four forms, Save last
  (DOM order and right edge) with a negative control, a context key per form in the real `/ui`, the refusal paths, Cancel, the acknowledgement, and **saving one group changes no other group**, asserted on the values the server
  renders after a reload (`testSavingOneGroupChangesThatGroupsStoredValuesAndNoOtherGroupsEachGroupInTurn`, `@Order(MAX-1)`; the test that deletes the account is `@Order(MAX)`).
- **`CrudListTemplateChecks` and the Modal name (kanban b7766818):** `testEveryOpenDialogIsNamedByItsTitleAndAxeFindsNoDialogNameViolation` runs on all five presets: the open editor and delete dialogs have
  `aria-labelledby` naming exactly one element holding the title, `aria-modal`, and axe finds no `aria-dialog-name`, with a negative control (the attribute removed). `aria-dialog-name` is now a blocking axe finding in this class.
  The framework change: `Modal.tsx` gives the dialog `aria-labelledby` = the title element's id, derived from the node's location (`modalTitleIdOf(target)`, never a fixed or counted id), and a modal with no title an `aria-label` from the new framework label `DIALOG` (`ModalNode.dialogLabel`, present only for an untitled modal; `Modal` has no static HTML renderer, so the React renderer is the only one). Pinned by `Modal.test.tsx`, `ModalImplTest` and `FrameworkLabelTest`.

## Skill staleness guard (plan-372 slice E1-G)

`ReactUiSkillStalenessGuardTest` (package `org.omnaest.react4j.skill`, plain surefire, no browser) keeps the `/react4j-ui` skill
(`.claude/skills/react4j-ui/SKILL.md`, the cookbook agents build React4J screens from) true. It reads the skill at test time and takes its
claims **from the skill text itself, by the shape of each backticked token and of each call in its Java block** (no list of expected claims is
kept in the test, because a copy would rot): types, nested types, members and constants (`Page.Width.NARROW`, `Form#addRange`, a bare
`NARROW` owned by the enum named just before it), the annotation and its members, packages, workspace paths (a `<placeholder>` segment counts
when its parent exists; `%ENV%` and `$env:` tokens are ignored), project directory names, `CLAUDE.md` section headings, methods named beside a
type, and methods called in the Java block or in inline code. Simple names resolve by a classpath scan under `org.omnaest.react4j` (a few JDK
packages are the fallback); an ambiguous name fails and lists the candidates. Tokens of no recognised shape (CSS selectors, shell fragments, tool
names) are ignored and listed in the floor failure message.

- **A red guard means the skill must be updated by someone allowed to edit it, not that the guard is relaxed.** Skills are user-owned
  (RULES.md, Skills boundary). The failure names each stale claim, its line in SKILL.md and what was expected. An implementer reports it and
  does not edit the skill or loosen the guard.
- **It cannot go inert.** `FLOORS` demands a minimum number of *resolved* claims per kind, so a parser regression that extracts nothing fails;
  `testASkillNamingMissingThingsIsReportedStale` and `testEachKindOfClaimIsReportedStaleWhenItNamesSomethingMissing` feed the same checker
  synthetic skills naming things that do not exist and demand that every one is reported.
- **Where it finds SKILL.md.** The system property `react4j.ui.skill.file` (when set it is the only location), else
  `.claude/skills/react4j-ui/SKILL.md` below each ancestor of the working directory, else `C:\W\workspace\.claude\skills\react4j-ui\SKILL.md`.
  The `maven-test` runbook builds in a copy under TEMP, where only the last of these exists. If none exists the test **fails**, naming every
  location tried; it never skips.
- **Writing the skill so it stays checkable.** Name a thing that does not exist yet without backticks (prose), because a backticked token is a
  claim. Name nested types through their outer type (`Page.Width`); a simple name that is unique as a nested type (`Messaging`) also resolves.

## Form slider fixture (plan-372 slice R2-Y)

`ComponentShowcaseUI` ends with a "Slider Round Trip" card: a `Form` with one `addRange` slider (0 to 10) and one button whose server-side handler answers
with the slider value it found in the data the browser sent, as the slider's validation feedback. `FormRangeRoundTripIT` (package `browser.theme`, run
under the `showcase-screenshot-isolated` marker profile for a Spring context of its own) moves the slider with the arrow keys and with a click on the far
end of the track, and accepts only the server's text as evidence. It is the browser proof that the form slider works after the standalone `Range`
component was deleted. The provider is the one the showcase ITs use: `ComponentShowcaseUI` is the only claimant of the default path unless a selecting
profile is active (`MockUI` is opt-in, see `PageProviderProfileExclusivityTest`), and the tests still assert the card is present before they do anything.

**Defect 9cccd3a4 is pinned by `testTheSliderShowsTheServersInitialValueBeforeAnyInteraction`:** `Form.tsx`'s range branch read its value through
`this.props.renderingSupport` instead of the `renderingSupport` of its own rendering callback, so the slider did not show the server's initial value
(`value=""`, the browser draws the midpoint, 5) while the server holds 3. That test is red against a `react4j-core-ui` jar that still has the defect and
green once it is fixed (plan-372 R3-X). The two round trip tests read the value the slider shows before moving it, so they are green either way.

The slider's form sits in an inner, untitled Card (context id `cardimpl.cardimpl.formimpl`) because the framework gives two `Card>Form` pairs the same
server-side context id `cardimpl.formimpl` and the client used to keep only the first one's initial data (kanban card e71534a5, FIXED since: the client merges the keys of a
shared id and `Form#withContextKey` names an id; see "Shared context id fixture" below; only a `Card` registers itself as a parent, so a `Stack`, `Composite` or `Tabs` in
between still yields `formimpl`, which the validation card already holds). The fixture keeps the inner Card on purpose, so that its ids and the other showcase ITs stay as they were.

## Badge contrast and progress range fixtures (plan-372 slice R4-F)

`ComponentShowcaseUI` ends with two more cards: "Status Labels" (one `Badge` of every `Badge.Style`) and "Progress Range" (a `ProgressBar` from 10 to 20 at 15).
`BadgeContrastChecks` (package `browser.theme`; five concrete ITs, `ModernBadgeContrastIT`, `ModernDarkBadgeContrastIT`, `TablerBadgeContrastIT`, `TablerDarkBadgeContrastIT` and `StockBadgeContrastIT`) measures the
computed text colour against the effective background of each badge and requires WCAG AA (4.5:1) for all eight styles, and that exactly eight were found. It
was red on `badge bg-<style>` (LIGHT 1.05:1 on MODERN). Avoid the substring "Badge" in new showcase card titles: other tests locate the "Badge" card by it. The `badge-new` record of
`stock-baseline-computed-styles.json` (the disabled-theme equality test) was re-recorded for the new badge look (colour, border colour, text colour, width +2px
for the border); the baseline is otherwise the pre-theme stock look.

## Id and description checks (plan-372 slice R3-Y, defect f2886dcc; id references added by R4-F)

`DomIdProbe` (package `browser.theme`) answers three questions inside the `main` landmark, by the browser's own resolution: which ids occur twice, which
`aria-describedby` tokens resolve to no element or to an element without text, and (R4-F, kanban aa7fe0e7) which id references (`aria-controls`,
`aria-labelledby`, `aria-describedby`, label `for`) do not resolve to exactly one element of the document (`idReferenceViolationsInMain`). The old Collapse
`aria-controls="collapse-content"` was invisible to the first two. `ShowcaseAccessibilityIT` runs both over the showcase and holds the
synthetic documents that show the probes report each violation and pass a clean page; `LoginSetupTemplateChecks` runs both over the login-setup
template. The showcase's duplicate-id check uses the variant that does not count ids inside an inline `svg`, because the DiagramViewer fixtures repeat
`marker-rect` and `end-marker` in several cards; that exclusion is a stated blind spot of the showcase check alone (the template check has none), and
kanban card 3e380ec8 removes it by giving those ids a per-card prefix. Against a `react4j-core-ui` jar that still has the defect the description checks (and the showcase's duplicate-id check,
which reports `null_description`) are red; they go green with plan-372 R3-X, which is the red-first proof for it.

## Icon slot fixture (plan-372 slice K6, kanban 710e54b2)

`ComponentShowcaseUI` ends with a "Pictogram Slots" card: a `Button` with `withIcon(ADD)` and text, an icon-only `Button` (`DELETE`, aria label), a `Dropdown`
whose toggle is icon-only (`MORE`, aria label) with one item, and a form button with `withIcon(CHECK)`. `PictogramSlotsChecks` (package `browser.theme`;
four concrete ITs `ModernPictogramSlotsIT`, `ModernDarkPictogramSlotsIT`, `TablerPictogramSlotsIT`, `TablerDarkPictogramSlotsIT`) proves in real Chromium: each slot icon
is a real Font Awesome glyph (`GlyphProbe`) and `aria-hidden`; the accessible names the browser computes (`getByRole(BUTTON, name, exact)`) are exactly the
application's text or label; the icon-only dropdown opens unclipped; at 400px wide neither the page nor the card overflows horizontally; while the page renders
no request goes to a non-loopback host (a request listener, with a denominator and the Font Awesome face as a positive control); the glyph of the icon-only button is centred in its content box (left inset equals right inset within 1px) and the glyph of the icon-only toggle sits no further from the caret than Bootstrap's own caret margin (derived from computed styles; corrective round, an icon-only control carries no `me-2`); and it saves screenshots of the
card at 1280 and 400px to `React4J/docs/icons/<preset>-<light|dark>-<desktop|400>.png`. Avoid "Icon" in new showcase titles: the glyph card is located by "Icon Glyphs".
The form sits in three untitled cards for the reason the slider fixture gives (a form's server-side context id derives from its card ancestors, kanban e71534a5, fixed since; the cards are kept so that the ids stay as they were).

## Shared context id fixture (plan-372 e71534a5: O2 + O3 + O4)

A further additional profile of `SectionWalkingSkeletonUI`, **`sharedContextFixture`** (`#sharedContextFixture`, provider set unchanged), serves a WIDE page "Recycling cycles" with four `Card>Form`
pairs, each form one text input with an initial value the server put into its UI context. The first two (cards "Cycle A" and "Cycle B", the RecycleWater shape) have no context key, so both carry the derived
id `cardimpl.formimpl`, and hold DISTINCT field keys; the last two ("Record one" and "Record two") call `Form#withContextKey("record-1" / "record-2")` and hold the SAME field name with different values.
`SharedContextIdIT` (package `browser.theme`, MODERN, light) reads each value from the input the browser draws: both forms of the shared-id pair show their initial value, both keyed forms show their own,
and typing into one keyed form leaves the other untouched. **Red first** against the old client guard: `the second form's initial data must not be dropped ==> expected: <Beta initial> but was: <>`
(the keyed pair passed already, as it has distinct ids). `SharedContextFixtureLintTest` (package `sectionlint`, plain surefire, MockMvc over the same profile) is the dogfood check of `ContextIdConflictLint`:
the fixture carries the shared id and both keyed ids and reports nothing, because distinct keys are merged and distinct ids never meet. Avoid "Cycle" and "Record" in other fixtures' card titles.
- **Content-fit fixture (plan-372 K9 fix round 3, kanban `ee9f09a0`).** A further additional profile (`contentFitFixture`, constant `SectionWalkingSkeletonUI.CONTENT_FIT_PROFILE`) serves one page: a SUMMARY strip of three tiles, a level 1 section holding description lists at level 1, 2 and 3 with one-unbroken-word terms and values, and a stacked table with `withStackedFullWidthColumns`. `ContentFitChecks` (`ContentFit{Modern,ModernDark,Tabler,TablerDark,Stock}IT`) measures overflow (list up to its top level section, `dt`/`dd`, the page), term/description overlap at 1280 and 800, the last-tile rule at 400/800/1280 and the full-width record column, each probe with a negative control; `StackedRecordProbe` is the pure probe shared with `MasterDetailTemplateChecks` (email full width at 400) and `StackedRecordProbeTest`; `ContentFitFixtureLintTest` lints the fixture. `DashboardTemplate` now uses the MasterDetails block (the pump in fault selected at open, summary tiles and a WARNING key message kept; phone tap-a-name screenshot `dashboard-*-phone-details.png`); `LoginSetupTemplate` copy states the reason then the action and gives the confirmation field `CONFIRMATION_HELP_TEXT`. The J-lite rubric ITs run on `JLiteUI` screens, not on the templates; `JLiteRubricChecksIT` is skipped without a capture run.

## Layout options fixtures (plan-410 slice L1, kanban 0a162117)

Two further additional profiles of `SectionWalkingSkeletonUI` (provider set unchanged): **`layoutOptionsFixture`** serves a WIDE page "Layout options" with cards standing directly in the page (not in a section: a card in a
section is what the structure lint reports): "Wrapping row" (a horizontal stack of twelve badges, `withWrap(true)`, locator `wrap-card`), "Plain row" (the same stack without it, `plain-row-card`) and two grid rows of a badge
and a button, `baseline-row` (both cells `withVerticalAlignment(BASELINE)`) and `plain-align-row` (never asked). **`cardScrollFixture`** serves "Card scrolling": four cards each holding thirty badges, default (`scroll-card`),
`withHorizontalScroll(false)` (`no-scroll-card`), full height and full height with the option (a separate page, because content that overflows a card on purpose also overflows the page). `LayoutOptionsChecks`
(`LayoutOptions{Modern,Tabler,Stock}IT`, light) measures at 400 that the wrapping stack has `flex-wrap: wrap`, sits on more than one line, and neither its card body, `main` nor the page overflows sideways, with a control (the plain stack stays on
one line and its body overflows); and at 1280 the text baselines of the badge and the button (text range top + `fontBoundingBoxAscent`, not the boxes): the before row at least 8 px apart, the BASELINE row at most 2.5 px (plan-410
decision D-3; the measured values are in "Worked applications" in `react4j-core-components/CLAUDE.md`). `CardScrollChecks` (`CardScroll{Modern,Tabler,Stock}IT`, 1280) measures the computed `overflow-x` of the card body
(default `auto`, option `visible` with the content really wider and the last badge painted beyond the card edge, full height `auto` with or without the option). The screenshots go to `React4J/docs/layoutoptions/`.
`LayoutOptionsFixtureLintTest` and `CardScrollFixtureLintTest` are the structure-lint dogfood (clean). Avoid "Layout" and "Card scrolling" as titles elsewhere. `ModernThemeIT`, `TablerThemeIT` (dropdown in a card) and
`ContentFit*IT` stayed green with the new `custom.css` rule.

## Menu and heading fixture (plan-410 slice L2, kanban 2c94e1ca)

A further additional profile of `SectionWalkingSkeletonUI` (provider set unchanged): **`menuHeadingFixture`** serves a WIDE page "Menus and headings": a `Dropdown` of 18 items with `withScrollableMenu(true)` standing directly in the page
("Standalone menu"), the same in a card (`menu-card`, "Menu in a card"), a NAV one in a card (`menu-nav-card`), a control dropdown without the option in a card (`menu-plain-card`), and a card `heading-card` of three headings: an
`h1` with `withVisualLevel(H4)` ("Looks like an h4"), a plain `h4` and a plain `h1`. Each item records its text in the static `SectionWalkingSkeletonUI.MENU_CHOICE` when clicked (the test and the application share one JVM), so a browser test
shows that a click on the item scrolled to reaches its handler. `MenuAndHeadingChecks` (`MenuAndHeading{Modern,Tabler,Stock}IT`, 8 tests each, light; all three write screenshots to `React4J/docs/menuheading/`) measures:
at 1280x800 (and, for the menu in a card, 400x900) an opened scrolling menu lies inside the viewport, has computed `overflow-y: auto` and really scrolls (`scrollHeight` above `clientHeight`), every edge midpoint is reachable
(`OverlayProbes`, also after scrolling to its end), the last item scrolled to is inside the viewport and reachable and its click runs the handler; the control menu without the option is not inside the viewport and does not scroll
(so the probe can fail); the `h1` with the visual level is an `h1` with class `h4` whose computed font size and weight equal the plain `h4`'s and whose size differs from the plain `h1`'s (1280 and 400); the served bundle and `custom.css`
hold the new hook (freshness). `MenuAndHeadingFixtureLintTest` is the structure-lint dogfood (clean, denominator `DROPDOWN`). Avoid "Menus and headings" and "Heading looks" as titles elsewhere.

## Cell identity, hidden cell and breadcrumb fixture (plan-422, kanban 764f2d5a)

`org.omnaest.react4j.browser.cellidentity.CellIdentityBrowserIT` (tag `browser`, own nested Spring application, fixture `CellIdentityFixture` in the same test package; no profile of `SectionWalkingSkeletonUI`) serves five
`RerenderingContainer` blocks: an identified row and a control row (identical but without `withIdentity`) of a first card and a second card holding a 400-line `ScrollbarContainer`, a `withHidden` cell with a text
input, a cell that is REMOVED instead of hidden, and a hiddenBelow(SM)+hiddenFrom(XL) cell. It measures that the identified scroller stays the same element at scrollTop 1500 (a JS property tags it) across removing and
re-adding the first cell in exactly one `POST /ui/event` each and no reload, that the control row remounts it (tag gone, scrollTop 0: the red proof inside the same class), that a hidden cell computes `display: none`
at 400/800/1100/1300/1500 px with its content in the DOM and its typed value kept, and that the served `main.*.js` holds the `"pos:"` / `"id:"` literals of `Row.tsx` (bundle freshness). Run:
`mvn -o verify "-DexcludedGroups=" "-Dtest=NoSuchTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dit.test=CellIdentityBrowserIT"`; add `-Dreact4j.browser.headed=true` to watch it in a visible Chromium (this IT only reads
that property; the module has no general headed switch). Measured lines are printed as `CELL-IDENTITY-MEASURE`.
## Volatile UI state fixture and browser ITs (plan-409 slice S3)

`VolatileStateFixtureScreen` (test sources, package `browser`) is the fixture of the browser proof that volatile UI state is scoped per page attachment (`VolatileUIState`, "Volatile UI state per page attachment" in
`react4j-core/CLAUDE.md`): a `Modal` "Volatile dialog" held by the volatile value `dialogOpen` (read inside a `RerenderingContainer` content function, opened by "Open dialog", closed only by its own close), the navigational
field `selectedItem` ("selected:item A", set by "Select item B"; the framework never touches it), two buttons that make a round trip without closing the dialog ("Ping" outside the modal, "Round trip" inside it, both count up
"round-trips:N") and a `StreamingText` so the page opens its push stream. **It has no profile and is not a bean:** the push-enabled ITs (`ServerPushBrowserIT`, `PushRefetchKeepsPageDataBrowserIT`) each own a nested application with
`@EnableReactUIServerPush`, because `MockApplication` does not enable push and the profile-gated providers serve it, and a `@Component` in the `browser` package would be scanned by every sibling IT's application. The ITs
register it with `createDefaultRoot(ui -> ui.addNewComponent(new VolatileStateFixtureScreen(volatileUIState)))`; `VolatileStateBrowserSupport` holds the browser, the helpers and the request recorder.

- **`VolatileUIStateBrowserIT`** (4 tests): the served bundle is the fresh one (names `X-React4J-View`, not `PushViewHeader`); AC16 a reload closes the dialog and keeps the navigational value (and the page still opens the dialog
  afterwards, so "closed" is not a blank page); AC17 two pages of one browser context: a dialog opened in A is closed in B on load, stays open in A through A's round trip, and is still closed in B after B's own round trip; AC19
  every `GET ui`, `POST ui/event` and `GET ui/push?view=` of one page load names the same id (grammar `[A-Za-z0-9_-]{1,128}`) and a reload names another.
- **`VolatileUIStateReconnectBrowserIT`** (1 test, own application with `react4j.push.max-age=2s`, `heartbeat-interval=1s`): AC18 the server completes the stream at its max age, the EventSource reconnects with the same url, the
  test waits on the observed second `GET ui/push` request (never a sleep), then a round trip: the dialog is still open and every request, the mount, both streams and all three events, carries one page id. A separate application
  because a two second stream lifetime would let a reconnect fall into the middle of the reload tests.
- **`ServerPushBrowserIT.aPageWithoutAPushNodeOpensNoStreamAndSendsItsPageIdOnEveryUIRequest`** replaced `...SendsNoViewHeader`, which pinned plan-363's "a page without a push node sends no header" (superseded by plan-409).