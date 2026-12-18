# react4j-core

The runtime service layer of React4J (`org.omnaest.react4j`): the `/ui` and `/ui/event` endpoints, the
`ReactUIService` rendering pipeline, and the file-upload endpoints (`FileUploadController`,
`FileUploadService`). Depends on `react4j-core-components` (the component/UploadChannel model) and
`react4j-core-ui` (the bundled frontend).

**Building a screen with React4J?** Use the `/react4j-ui` skill (`C:\W\workspace\.claude\skills\react4j-ui\SKILL.md`): page structure, templates, layout and accessibility rules and the visual definition of done. A surefire guard in `react4j-ui-test` (`ReactUiSkillStalenessGuardTest`) fails the build when the skill names something the code no longer has.

## Build

```cmd
mvn clean install
```

No embedded servlet container is on this module's classpath (it parents `CommonsParent`, not
`CommonsSpringBootParent`) - it is a library, consumed by Spring Boot apps that bring their own
`spring-boot-starter-web`. `@SpringBootTest(webEnvironment = MOCK)` works here (`FileUploadEndToEndTest`);
`webEnvironment = RANDOM_PORT` does not, for want of a real embedded container - see "Real-container upload
tests live in `react4j-ui-test`" below before adding one.

## Server push (plan-363, opt-in)

`@EnableReactUIServerPush` (beside `@EnableReactUI`) imports `service.internal.configuration.ServerPushConfiguration`, which brings the
`ServerPush` bean (public API in `react4j-core-components`, `org.omnaest.react4j.push`), the view registry and the stream controller. An app
without it has none of them, and rendering a `StreamingText` / `PushRerenderingContainer` there throws naming the annotation
(`ServerPushRequirement` in core-components; the flag reaches components as `ComponentContext#isServerPushEnabled`, set by
`UIComponentFactoryServiceImpl` from the presence of a `ServerPush` bean).

- **Wire** (consumed by the core-ui client): `GET ui/push?view=<id>` and `GET {languageTag}/ui/push?view=<id>`, `text/event-stream`, view id
  `[A-Za-z0-9_-]{1,128}` (400 otherwise; 409 if another principal holds that id; 503 at `max-views` or while stopping). Frames as Spring writes
  them: `event:open` / `data:{"view":"<id>"}` first, written on the request thread before the emitter is returned; then `event:push` /
  `data:{"seq":n,"kind":"appendText|setText|rerender","name":"...","text":"..."}` (`text` absent for `rerender`; `seq` starts at 1 per stream and
  increases by one; JSON with every non-ASCII character escaped, so one ASCII line); `: keepalive` comments on an idle stream. Header on
  `POST ui/event`: `X-React4J-View: <id>`. Pushes are at most once, in order per view, never replayed.
- **Resolution** (`service.internal.push.ServerPushImpl`): only during a `POST .../ui/event` on the request thread, the header names the view and
  it resolves only for the principal that opened its stream (`getUserPrincipal()` name, null equals null). The `PushView` handle is (view id,
  principal) resolved against the registry per push, so it reaches a page that reconnected with the same id and drops silently otherwise.
- **Lifecycle** (`ViewStreamRegistry`, a `SmartLifecycle` of phase `Integer.MAX_VALUE`, so it stops before the web server's graceful shutdown
  phase and completes every stream): `react4j.push.heartbeat-interval` (15s), `react4j.push.max-age` (10m, the stream is then completed and the
  client reconnects), `react4j.push.max-views` (1000), `react4j.push.max-queued-frames` (1024, a client that far behind is closed). A pushing
  thread only enqueues; one writer task per stream runs on a private virtual-thread executor (`service.internal.push.sse.SseConnection`,
  domain free, shaped for a later lift to a Commons SSE helper). No executor bean is published.
- **Scan exclusion**: the configuration and controller carry `@ServerPushBean` (RUNTIME retention), which `ReactUIAutoConfiguration` excludes.
  The controller takes the registry through an `ObjectProvider` and answers 404 without it, because an app whose OWN scan reaches
  `service.internal.controller` registers it anyway.
- **Test-classpath trap (found by plan-363 S1)**: `@EnableReactUI` scans `org.omnaest.react4j.service` and `org.omnaest.react4j.component`, and on
  this module's test classpath that registers every nested `@SpringBootApplication` test class beneath them into EVERY test context (and their own
  scans with them). So a test application enabling push must live outside those packages: the push-enabled tests are in the test package
  `org.omnaest.react4j.push`, and `RendererFieldParityGuardTest` adds `org.omnaest.react4j.push.ServerPushEnabledTestConfiguration` to its own
  `@SpringBootTest(classes=...)`. A `ServerPushController` bean exists in every test context here for the same reason (registry-less, 404).
- **Tests**: `SseConnectionTest`, `ViewStreamRegistryTest` (injected clock, no scheduler, no mocks), `ServerPushEndToEndTest` (MockMvc async:
  the walking skeleton, per-view and per-principal resolution), `ServerPushLifecycleTest`, `ServerPushShutdownTest`, `ServerPushNotEnabledTest`,
  `ServerPushControllerWithoutPushTest`, `PushComponentsStaticRenderTest`. The real-HTTP and authenticated tests are plan-363 S3
  (`react4j-ui-test`; no embedded container here).

## Shared UI context id (plan-372 e71534a5, user approval Q11: O2 + O3 + O4)

Two forms under one parent path share a server-derived UI context id (`cardimpl.formimpl`: only a `Card` registers itself as a parent), and the browser keeps one context per id. Three
parts, all additive: **O2**, the client merges the keys of a second node with a known id and never overwrites a held key (`react4j-core-ui/CLAUDE.md`); **O3**, `Form.withContextKey(key)` names the
id (`react4j-core-components/CLAUDE.md`, "Standing policy"); **O4**, detection. In this module `ReactUIServiceImpl#asNodeHierarchy` hands the node hierarchy it just built to
`ContextIdConflictWarnings.warnAboutHierarchy` (`react4j-core-components`, `component.form.internal`), which serialises it with a plain `ObjectMapper` (`findAndRegisterModules`, because a node holds an
`Optional<UIContextDataNode>`) and logs ONE WARN per conflicting context id per JVM (a conflict is the same data key with different values on one id; distinct keys and equal values are none;
the memo is bounded to 1024 ids). It returns the same hierarchy: advisory, never an exception, never a changed `/ui` body. The cost is one more serialisation of the response per `GET /ui`.
Tests: `FormContextKeyEndToEndTest` (real `GET /ui` and `POST /ui/event`: the ids, independence through a submit with the same field name in two contexts, a key switch, the derived id of a form without a key,
the lint over the real body) and `ContextIdConflictWarningEndToEndTest` (a real log appender: once across repeated renders, none for equal data or distinct keys), both in package
`formcontextkey`, outside the `@EnableReactUI` scan. AutonomyCore shape (all forms `formimpl`, equal data): no merge change, no finding.

## Theme: server-selected Bootstrap stylesheet (plan-274)

Bootstrap CSS is no longer part of the `react4j-core-ui` JS bundle. `IndexHtmlController` links it into
`index.html` itself, so the server decides between the **modern** theme (a Bootstrap 5.3 build compiled from Sass,
accent `#4f46e5`, radius 8px) and **stock** Bootstrap.

- **API** (`org.omnaest.react4j.domain.configuration.ThemeConfiguration`, reached via
  `ReactUI#configureTheme(Consumer)` or `ReactUIService#configureTheme(Consumer)`, a null consumer is ignored):
  `useDefault()`, `disable()`, `preset(ThemePreset)`, `colorMode(ColorMode.LIGHT|DARK|AUTO)`, `addStylesheet(url)` (null/blank rejected).
  The configuration is application-global, not per root.
- **Default is ON** and needs no call: modern, `LIGHT`, no added sheets. `useDefault()` re-enables after a `disable()`
  and keeps the colour mode and added sheets.
- **Preset** (plan-277 T2): `preset(ThemePreset.MODERN|TABLER)`, `ThemePreset` nested in `ThemeConfiguration` like `ColorMode`,
  null throws `IllegalArgumentException` and leaves the state unchanged. `TABLER` links `/css/theme/react4j-tabler.css`
  (same cache-buster query) INSTEAD of `react4j-modern.css`, so a MODERN-only app is byte-identical. Semantics: `preset(X)`
  never changes `enabled`; `disable()` keeps the preset (like colour mode, sheets and tokens) but while disabled the output is the
  stock link only; `useDefault()` sets `enabled=true` AND `preset=MODERN`, so Tabler after a `disable()` is
  `useDefault().preset(ThemePreset.TABLER)`. `colorMode()` and `addStylesheet()` behave the same on TABLER (same attribute and
  AUTO script, added sheets after the theme link). The design tokens on TABLER are written by `TablerTokenCss`, never by
  `ThemeTokenCss` (see "Design tokens on TABLER" below). **Browser floor of TABLER: Chrome 123+, Firefox 128+, Safari 17.5+**: Tabler derives
  its colour shades in the browser with `color-mix()`, `light-dark()` and `oklch()`, and its `-darken` hover shade with relative colour
  syntax, which Firefox supports from 128. See `.claude/plans/plan-277-react4j-tabler-theme-preset.md`.
- **`disable()` means stock Bootstrap only**, as before the theme existed: the single link
  `/css/theme/bootstrap.min.css`, no `data-bs-theme` attribute (the colour mode is ignored), no added sheets, no
  `<style>` block. `ColorMode.AUTO` emits no server attribute but a tiny inline head script (before the stylesheet
  links) that sets `light`/`dark` on `<html>` from `prefers-color-scheme`.
- **Template placeholders** in the core-ui `public/index.html`, verified in the BUILT copy (CRA's minifier strips
  comments but keeps these): the empty element `<react4j-theme/>` right after `<title>`, and the attribute text
  `data-bs-theme="%BS_THEME%"` on `<html>`. Both are replaced by `IndexHtmlController` (cached 5 s like every other
  placeholder, so a `configureTheme` change shows within that window). A new placeholder must be written exactly as
  the minifier emits it.
- **Design tokens** (S4, additive on `ThemeConfiguration`, each returns the configuration): `primaryColor`,
  `secondaryColor`, `successColor`, `infoColor`, `warningColor`, `dangerColor` (`#rgb` / `#rrggbb` only),
  `fontFamily` (names or quoted names, at most 20 entries and 300 characters), `baseFontSize` and `borderRadius`
  (`<number><px|rem>`, at most four digits before and after the point), `shadowStrength(ShadowStrength.NONE|SUBTLE|DEFAULT|STRONG)`.
  **Validation is the only injection defence and it is by construction**: the setter parses into a typed value
  (`RgbColor`, `CssLength`, `FontFamily`) before touching state, so an invalid value throws `IllegalArgumentException`
  and leaves the configuration unchanged; the renderer only ever prints typed values and constants, never raw text.
  `ThemeHeadRenderer.styleBlock` additionally throws `IllegalStateException` if the CSS contains `<`. Tokens are kept
  by `disable()` and `useDefault()` but only take effect while the theme is enabled. No token set means no `<style>`
  and a head byte-identical to the S3 head.
- **Why per-variant rules**: Bootstrap 5.3.2 compiles component variables as literals, so a root `--bs-primary` does not
  recolour `.btn-primary` or the form focus rings. `ThemeTokenCss` therefore emits, for each set colour, the root and
  dark-mode variables plus the rules of every component that bakes the colour in (buttons, outline buttons, `text-bg`,
  link helpers, table variants, and for the primary the form controls, switches, range, dropdown, nav pills,
  accordion, pagination, progress, list group, close button).
  The Sass colour functions are mirrored in pure Java (`BootstrapColorFunctions` and `BootstrapColorDeriver`, no
  runtime Sass): `mix`/`tint`/`shade`/`shift`, the 10-digit rounded luminance, and `color-contrast` (first of white,
  black above 4.5). Output is Sass-formatted (`CssText`: short hex for integer channels, otherwise `rgb(P%, ...)`).
  **The Java mirrors theme settings that live in `react4j-modern.scss`** (focus ring alpha 0.4 and width 0.25rem, body
  background `#f7f8fa`, the shadow shapes and default alphas, radius ratios 0.75 / 1.5 / 2). Change one in the scss and
**The keyless form is pinned end to end (plan-372 K3c closing the e71534a5 "weak trace").** `KeylessFormNodePinEndToEndTest` (package `keylessformpin`) compares the COMPLETE node JSON of a form that never
calls `withContextKey` (inside a card, one input with an initial value, one button), as the real `GET /ui` answers it, with `src/test/resources/form/keyless-form-node.json` (ids `cardimpl.formimpl`, the
button target, the context data). Capture only deliberately: `-Dkeylessform.pin.capture=<dir>` writes the file instead of comparing. Its control test shows the comparison reports a derived id changed to
`formimpl-mutated` (so a `withContextKey` that touched a keyless form's id would turn the pin red). `MasterDetailsEndToEndTest` (package `masterdetailsseam`) is the K3c seam test (see
`react4j-core-components/CLAUDE.md`).

  the compiled-sheet equality test goes red until `ThemeTokenCss` follows.
- **Guards, in the order they bite**: (1) `BootstrapColorFunctionsTest` and `BootstrapColorDeriverTest` against
  `src/test/resources/theme/golden/bootstrap-function-golden.json` (21 colours incl. extremes, a yellow contrast flip,
  `#4f46e5`, plus a 256-step grey luminance ramp, produced by Bootstrap's own Sass); (2) `ThemeTokenCssSheetGoldenTest`
  against `theme-sheet-golden.json`, the FULL modern theme compiled with swapped Sass variables for 20 token sets (every
  declaration Sass changed must be emitted with the same value, every emitted declaration must equal what Sass
  compiled); (3) `ThemeTokenCssCompiledSheetTest`: at the theme's own defaults the renderer must equal the shipped
  `react4j-modern.css`, and a **coverage guard** feeds a marker colour in place of each default and fails if the shipped
  sheet still holds a declaration with the default colour that the renderer does not emit. That guard keeps an
  `ALLOWLIST` of four gray-600 coincidences for `secondary` (`.blockquote-footer`, `.btn-link`, `.dropdown-menu`,
  `.form-floating` disabled label), whose default `#6c757d` equals Bootstrap's gray-600 by palette coincidence.
  **Regenerate both goldens with `node regenerate-golden.js`** in `src/test/resources/theme/golden/` (it requires `sass`
  and `postcss` from `react4j-core-ui/src/main/react/node_modules`, so run `npm install` there first); commit the
  result. Never edit a golden by hand.
- **Known limits**: `baseFontSize` does not rescale headings (Bootstrap sizes them in rem from the root); a re-emitted rule
  sits after the whole sheet, so `.text-bg-<role>` beats a `.text-*` utility on the same element (the stock sheet orders
  them the other way); the inline `<style>` needs `style-src 'unsafe-inline'` where an app sets a Content-Security-Policy.
- **Design tokens on TABLER** (plan-277 T3): the same setters, but `TablerTokenCss` (`service.internal.service.internal.theme`, a pure function
  `ThemeTokens -> String`, selected by `ThemeHeadRenderer` per preset) writes **base custom properties only**, in ONE rule with the selector
  `:root,[data-bs-theme=light],[data-theme=light]` after the Tabler link, and never a component rule (no `.btn-primary`, no
  `BootstrapColorDeriver`): Tabler derives hover, active and subtle shades in the browser. The rule ties the sheet's highest-specificity declaring
  selector and comes later, so it wins in light AND dark mode (the sheet's dark block redefines none of these variables). Per token: a colour
  writes `--bs-<role>` (hex) and `--bs-<role>-rgb` (`r, g, b`) and nothing else; **`--bs-<role>-fg` is NOT derived** (Tabler's
  `var(--bs-light)`), so choose role colours dark enough for light text; `fontFamily` writes `--bs-font-sans-serif` (the body family follows),
  `baseFontSize` writes `--bs-body-font-size`; `borderRadius(r)` writes `--bs-border-radius-md` = r (`--bs-border-radius` follows) and
  sm/lg/xl/xxl as `calc(r * 2 / 3)`, `4 / 3`, `8 / 3`, `16 / 3` (Tabler's own ratios to its 6px base, exact and unit preserving for px and
  rem; `-xs` is unread and not written); `shadowStrength` scales the alpha of `--bs-shadow-color` (`light-dark(rgba(18, 18, 23, 0.4), #000)`)
  by 0 / 0.5 / 1 / 2 in both arms (the opaque dark arm is capped at 1, so STRONG equals DEFAULT in dark mode), DEFAULT writes nothing, and every
  non-default strength pins `--bs-shadow-border` (the 1px ring of mentions and avatars, a border drawn as a shadow) to its default so a strength
  never changes a border; focus rings are outlines and are untouched. A block with no declaration (no token, or only `DEFAULT` strength) is not
  emitted at all.
- **Tabler guards** (`TablerTokenCssSheetGuardTest`, against the SHIPPED `/public/css/theme/react4j-tabler.css` of the installed core-ui jar, so
  install `react4j-core-ui` before running `react4j-core` tests): (1) every custom property the writer can emit is READ in the sheet
  (`var(--name` followed by `)` or `,`; a name that is only declared fails, e.g. Tabler declares `--bs-<role>-lt-rgb` and never reads it),
  collected by rendering every token combination and pinned to an explicit list; (2) every declaration of an emitted name sits in a selector the
  writer's rule ties, so a Tabler update declaring one in the dark block or in a more specific selector fails; (3) the mirrored Tabler constants
  (the radius ratios against the base size, the default shadow colour and alpha, the shape of `--bs-shadow-border`) equal the sheet. Each guard
  has a negative control against a doctored sheet. A red guard means Tabler changed: update `TablerTokenCss` deliberately, never the guard.
- **Cascade order**: theme link, then the token `<style>` block (only when a token is set), then added sheets, then the app's
  `/css/color.css`, `/css/print.css`, `/css/custom.css`, then the bundle CSS. App CSS therefore wins equal-specificity
  ties against Bootstrap in **both** modes, including disabled.
- **URL namespace**: the stylesheets are served from the core-ui jar at `/css/theme/react4j-modern.css` and
  `/css/theme/bootstrap.min.css`. They stay under `/css/**` on purpose: the security chains of the consuming apps
  (e.g. Deployer, SecureVault) permit only `/css/**` unauthenticated, any other path would render the page unstyled.
- **Internals** (not public, no new public bean): `ThemeConfigurationService` (read view `getSettings()` returning the
  immutable `ThemeSettings` snapshot) is implemented by `ThemeConfigurationServiceImpl`; `ThemeHeadRenderer` is a pure
  function snapshot to head markup and attribute (`service.internal.service.internal.theme`).
- **Tests**: `ThemeHeadRendererTest`, `ThemeHeadRendererTokenTest`, `ThemeHeadRendererPresetTest` and `ThemeHeadRendererTablerTokenTest` (no
  mocks), `TablerTokenCssTest`, the token suites listed under
  "Guards", `ThemeConfigurationServiceImplTokenTest` (injection list, state unchanged on rejection), and one MockMvc
  class per mode (`IndexHtmlController*ThemeTest`, `*TokenThemeTest`) against the real core-ui template. Each mode needs
  its own Spring context because the rendered page is cached. The browser side is `react4j-ui-test`
  `browser.theme.ModernThemeIT` / `DisabledThemeIT` (the disabled one activates the `theme-disabled` profile and must
  equal the stock baseline fixture with zero deltas) and `TokenThemeIT` (profile `theme-tokens`: primary `#0f766e`,
  radius `12px`; asserts the served head carries the block, then the computed background, hover background and radius
  of the showcase's "Open modal" button). The hover expectation is read through the same route a button takes
  (stylesheet rule reading a custom property): a browser rounds a channel sitting on x.5 differently for an inline
  `style.color` than for that route.
  `TablerTokenThemeIT` (profile `theme-tabler-tokens`: TABLER, primary `#0f766e`, radius `12px`) proves the TABLER tokens in a real
  browser: the served head and the served sheet first (freshness), then the "Open modal" background and radius, a hover shade that is
  darker and differs from Tabler's OWN hover (measured in a second same-origin document, an iframe loading the same sheet without the
  token block), the breadcrumb "Home" link colour (Tabler draws it from the primary), and the primary again with `data-bs-theme=dark`
  set in the page (with a control that the dark scope really took effect). Tabler's primary button has a TRANSPARENT border, so the
  modern test's border-colour assertion does not transfer. `getComputedStyle` serialises `oklch()`/`color-mix()` results in their own
  space, so colours are compared as sRGB bytes read through a canvas, not as `rgb()` text.
  **ui-test hazard, not theme related**: surefire redirects `java.io.tmpdir` to `target/surefire-java-io-tmpdir`. After
  many runs without `mvn clean` the accumulated `tomcat.*` directories make one scan of the spill sampler of
  `UnbufferedUploadTransportEndToEndTest` take 20-35 ms instead of 1 ms (measured, plan-277 section 8), longer than the multipart spill
  file lives (2-6 ms warm, 14-31 ms for a JVM's first request); that used to fail its positive control (flaky, kanban 7d9b7b0b). The control
  and both negative checks now decide by a synchronous scan of the watched tree on the request thread (`SpillScanningChannel`, three scan
  points per request: before the body is read, at end of body, after the channel returns), so they depend neither on the tree size nor
  on a sampler or timing; the leftover `tomcat.*` dirs now only make each scan slower (about 0.1-0.2 s per request on a ~500-entry tree);
  after a `clean` that directory did not
  exist and the JVM does not create it, so Mockito's inline mock maker could not start (`IOException ... path not found`, then
  `IllegalStateException: Could not initialize plugin ... MockMaker`) in every Mockito/`@TempDir` test class that ran before
  `UnbufferedUploadTransportGlobalCeilingTest` created it itself: a one-step `mvn -o clean install -pl react4j-app-modules/react4j-ui-test`
  measured 18 tests run, 0 failures, 10 errors, BUILD FAILURE, exit 1 (plan-277 section 11, kanban b3f28832). The build now creates it:
  `react4j-ui-test/pom.xml` runs `maven-resources-plugin:copy-resources` as execution `create-surefire-java-io-tmpdir` in
  `generate-test-resources` (copies nothing, creates its outputDirectory; `maven-antrun-plugin` mkdir does not resolve offline), so a
  one-step `mvn clean install` needs no manual step and the same command is green (18/0/0/0). Do not touch the test for this;
  deleting `target/surefire-java-io-tmpdir`'s contents is optional housekeeping.
  **Tabler ITs (plan-277 T4)**: `TablerThemeIT` (profile `theme-tabler`: served head, sheet loaded once, primary 6,111,209 from the served sheet's own
  `--bs-primary-rgb`, DiagramViewer band 40px/controls 31px, dropdown menu reachable, toast not clipped, badge readable, modal), the screenshot ITs
  `ShowcaseScreenshotTablerDarkIT` and `ShowcaseScreenshotTablerComparisonIT` (pins its own profile and starts a second in-process Tabler app, so one
  browser session captures both themes into `docs/theme-screenshots/tabler/`). Whole suite on Tabler: `mvn verify "-DexcludedGroups="
  "-Dspring.profiles.active=theme-tabler" "-Dit.test=*IT,!ShowcaseScreenshotModernIT"` (the `*IT` include is required: an exclusion-only `it.test`
  makes failsafe run every `*Test` class too, without surefire's tmpdir argLine); `ModernThemeIT` is expected red there. Server-side showcase state
  (an open modal or offcanvas) is shared by every IT of one Spring context, so an IT that opens one must close it in a `finally`.

  * Surefire never matches `*IT` classes — `mvn test -DexcludedGroups=` selects zero `*IT`.
  * Right invocation: `mvn verify "-DexcludedGroups="`, or per-class `mvn test -Dtest=<IT class>`.
  * The tell is an identical class count — counting cannot distinguish two surefire runs.
  * Concrete check: list `*IT` classes in `target/failsafe-reports` vs `target/surefire-reports`.

  **Showcase screenshots (plan-277 section 8, kanban 8f49dd56)** are the whole page (no height cap: `ShowcaseScreenshotSupport` grows the viewport until
  no element above the lowest card hides vertical overflow, refuses to write otherwise, captures in 8000 px sections because Chromium cannot render
  more than 16384 px into one image, and stitches them) and byte-deterministic: every screenshot IT pins the marker profile
  `ShowcaseScreenshotSupport.ISOLATED_CONTEXT_PROFILE` (own Spring context, so no other IT's clicks reach the image), motion is frozen (reduced motion,
  no-animation style, no timer of 1 s or more is armed) and the server's "Server time" paragraph is masked. `ShowcaseScreenshotModernIT` pins its
  context too (an `@ActiveProfiles` declaration takes precedence over `-Dspring.profiles.active`, as `ShowcaseScreenshotTablerComparisonIT` already relies on), so the
  `!ShowcaseScreenshotModernIT` exclusion above should be redundant; that was not re-run under `theme-tabler`.

## File upload: two transports

`FileUploadController` exposes two upload endpoints. Both funnel through the same
`FileUploadService`/`UploadChannelRegistry` path into the application's `UploadChannel`
(`react4j-core-components`), so a consuming app writes one `UploadChannel` implementation regardless of
which transport delivers the bytes.

### `/ui/upload` (multipart, the default) - buffers a plaintext temp file per part

This is what every existing consumer uses today, unchanged. **It is important to understand what it
actually does before reaching for it in a confidentiality-sensitive application**: Spring's
`StandardServletMultipartResolver` detects the `multipart/*` content type and hands the request to the
servlet container's own multipart parser *before* `FileUploadController` ever runs.
`FileUploadConfiguration`'s `MultipartConfigElement` leaves `fileSizeThreshold` at Tomcat's default of `0`,
so **every part of every multipart upload - including a plain form field, not only the file part - is
written to a plaintext temporary file on disk before `UploadChannel.consume(...)` is invoked**, and deleted
only at the end of the request. Measured (plan-154 Spike S3-alpha): the spill file appears at
`<java.io.tmpdir>\tomcat.<port>.<random>\work\Tomcat\localhost\ROOT\upload_<uuid>_<seq>.tmp`, its SHA-256
equals the payload's, and it survives for the whole request. `spring.servlet.multipart.*` size properties
are inert in any React4J app, because `FileUploadConfiguration` already supplies the only
`MultipartConfigElement` and Spring Boot's `MultipartAutoConfiguration` backs off (`@ConditionalOnMissingBean`)
once that bean exists - the operative size knobs are `react4j.upload.max-file-size` /
`react4j.upload.max-request-size` (default 25 MB each).

**So: an encrypting (or otherwise confidentiality-sensitive) `UploadChannel` sitting downstream of this
transport does not, by itself, mean "no plaintext copy of the upload exists anywhere" - the container already
made one, one layer below the channel.** This is a property of the transport, not something an
`UploadChannel` implementation can fix from inside `consume(...)`.

### `/ui/upload/raw` (opt-in, unbuffered) - no temp file, no size-proportional heap buffer

An element opts in via `Form.FileUploadFormElement#withUnbufferedTransport()`; an element that does not is
completely unaffected - same multipart transport, same behaviour, same defaults, as today. Reach for it when
a channel's contract genuinely requires that no plaintext copy of the upload ever touches disk (e.g. an
encrypting sink), or when uploads are large enough that the multipart transport's disk round trip is a real
cost.

**Mechanism.** A request whose `Content-Type` is not `multipart/*` is never wrapped by Spring's multipart
resolver at all - `DispatcherServlet` never calls into `MultipartResolver`, so nothing parses or spills it.
`FileUploadController#uploadFileRaw` reads `HttpServletRequest.getInputStream()` directly and never calls
`getPart`/`getParts`/`getParameter` or anything else that would trigger container-side multipart parsing.
Measured (plan-154 Spike S3-alpha): 500 MB round-tripped with **zero** temp files and a flat **~27-30 MB**
peak heap under a 256 MB heap cap; 200 MB passed under a 96 MB cap.

**Wire shape.** The uploadId travels as the `X-Upload-Id` request header - deliberately a header, not a
query parameter, so it is not the kind of thing a default access log records. The client filename travels
as the `X-Filename` header, **percent-encoded (UTF-8, `URLEncoder`/`URLDecoder`)** - a raw HTTP header value
is not UTF-8 by default, so an un-encoded non-ASCII filename would be mangled; percent-encoding keeps the
header value itself pure ASCII regardless of how the container handles header charsets. The declared content
type travels on the request's own `Content-Type` header - any value that does not start with `multipart/` is
safe on this transport by construction, so no separate header is needed for it.

**The global size ceiling still applies, and is enforced by the controller itself.**
`FileUploadConfiguration`'s `MultipartConfigElement` is the coarse global ceiling on the multipart transport,
enforced by the container's own multipart parsing - which never runs on this transport, so that enforcement
would otherwise silently vanish. `FileUploadController#uploadFileRaw` reads the same
`react4j.upload.max-file-size` / `react4j.upload.max-request-size` properties, rejects a request whose
declared `Content-Length` already exceeds the ceiling before touching the stream, and additionally wraps the
request body in a `BoundedInputStream` at that ceiling so an unknown-length (chunked) body is bounded too -
both map to the same `413` the multipart transport produces. A channel implementing `UploadChannel` directly
(not via `AbstractUploadChannel`) still gets this global bound automatically, because it is baked into the
`InputStream` the channel reads, not layered on top by the channel.

**Real-container upload tests live in `react4j-ui-test`, not here.** Proving "no temp file" needs a real
embedded servlet container (`@SpringBootTest(webEnvironment = RANDOM_PORT)`); `MockMvc` runs no container and
so cannot produce, or fail to produce, a spill - a green result there would be vacuous. This module has no
embedded container on its classpath (see "Build" above), and none should be added here just for a test -
`react4j-ui-test` already carries one transitively via `CommonsSpringBootParent`, so
`UnbufferedUploadTransportEndToEndTest`/`UnbufferedUploadTransportGlobalCeilingTest` live there instead.

### A related finding, not used by this transport but worth knowing

`tomcat-embed-core` - already on every Spring Boot 3 web app's classpath, React4J's included - ships a
complete **streaming** multipart parser at `org.apache.tomcat.util.http.fileupload.*`, with a public
`getItemIterator`, that never spills to disk either. It keeps the multipart wire format (unlike the raw
transport above) at the cost of a hand-rolled parsing loop. Anyone who later needs a non-buffering transport
that speaks multipart needs no new dependency for it. Two things worth recording alongside it, so nobody
re-derives them: `commons-fileupload2-jakarta-servlet` **does not exist** on Maven Central (the Servlet-6
artifact is `commons-fileupload2-jakarta-servlet6`, and its newest release is `2.0.0-M5`, a milestone with no
GA); and `spring.servlet.multipart.resolve-lazily=true` does make a controller reading the raw body possible
even though React4J supplies the `MultipartConfigElement`, but its measured failure mode with the flag left
at its default (`false`) is silent: **HTTP 200 with an empty item list, while still writing plaintext spill
files** - which is why it is not the mechanism `/ui/upload/raw` uses.

## `UploadChannelRegistry` is bounded, not just idempotent

`UploadChannelRegistryImpl` (`service.internal.upload`) is self-bounding: an entry not registered or looked
up for longer than a configured time-to-live is removed from both its internal maps (not merely hidden from
`lookup`), and the total entry count is additionally capped with least-recently-used eviction. Both bounds
are independent - a time-to-live bounds growth per unit time, a capacity cap bounds a burst inside one
window - and neither substitutes for the other. Configurable via `react4j.upload.registry.time-to-live-minutes`
(default `30`) and `react4j.upload.registry.max-entries` (default `1000`). Do not reach for Commons
`DurationLimitedCache` here: it is a lazy read-side expiry gate that never removes entries, so it fixes the
symptom and leaves the defect.

The impl has two public constructors: `UploadChannelRegistryImpl(long timeToLiveMinutes, int maxEntries)`,
annotated `@Autowired` and the one Spring actually wires, which supplies `Clock.systemUTC()` internally; and
`UploadChannelRegistryImpl(Clock clock, long timeToLiveMinutes, int maxEntries)`, used only by tests
(`UploadChannelRegistryImplTest`, `FileUploadServiceImplTest`, `FileUploadControllerTest`) to advance time
deterministically without sleeping. React4J publishes no `Clock` bean - a `@ConditionalOnMissingBean(Clock.class)`
bean was tried and reverted: it widened this library's published Spring surface for all eleven consuming
applications (plan-156 cliff X8), and - independent of that - the "always wins" guarantee it advertised did
not hold, because `@ConditionalOnMissingBean` is only order-safe on auto-configuration classes processed after
user configuration, and `FileUploadConfiguration` is a plain `@Configuration` class with no defined ordering
relative to an embedding app's own `@Configuration` classes; an app that declares its own `Clock` bean could
have collided with this one at startup (`BeanDefinitionOverrideException`) depending on registration order. A
periodic `@Scheduled` sweep (piggybacking on
`ReactUIAutoConfiguration`'s existing `@EnableScheduling`) plus an opportunistic sweep on every `register`/
`lookup` call bound staleness even if nothing else happens. `UploadChannelRegistry` the interface is
unchanged - eviction is entirely internal to the impl.

## Markdown mapping (`MarkdownServiceImpl`, plan-284)

Markdown (also user supplied: KanbanBoardServer card descriptions) is parsed with `MarkdownServiceImpl.PARSE_OPTIONS`, the ONE place the options
live (the completeness guard parses with it too): `enableWrapIntoParagraphs()`, `enableParseCustomIdTokens()` and the two CommonsMarkdown opt-ins
`enableBlockQuotes()` / `enableListItems()` (off by default there so that other consumers do not silently lose content).

- **One block dispatch**, `parseMarkdownElements`, serves the document, table cells and the children of block quotes and list items. A block
  quote becomes `newBlockQuote().addComponents(children)`; a list item becomes ONE list entry (a single component as it is, several in a
  `Composite`, so a flat list keeps its node shape), which is what renders a code block, heading, image, table or nested list inside an item.
  A task list item's marker is a glyph (U+2610 / U+2611, written as escapes in the source) at the start of the item's first paragraph.
- **Emphasis** is `Text.withEmphasis(...)` per run (paragraph runs via `paragraph.addComponent(...)`, top level and table cells via the text
  mapper); an unflagged run stays `paragraph.addText(...)`. Markdown no longer calls `Paragraph.withBoldStyle()` (finding card `ee0e2d09`:
  plan-286 fixed the flag itself, `paragraph.html` and the client now render `fw-bold`, but markdown keeps its per-run emphasis). An `[ICON:...]`
  directive run keeps the flags of the run it sits in (plan-286): the text next to the icon is `Text.withEmphasis(...)`, inside the same
  composite of icon and text that `Paragraph.addText(icon, text)` builds; an unflagged ICON run still makes exactly that call.
- **Link labels** (plan-286, card `698a6daa`): a link's label is its `Link.getElements()`, not the flattened `getLabel()`. A label of unflagged
  text only stays `anker.withText(getLabel())` (node and html as before); anything else (a flagged run, inline code, an image, a line break)
  becomes `anker.addComponents(<the elements mapped by the one block dispatch>)` and no text, in BOTH link branches (the paragraph mapper's plain
  link and the block dispatch, which is where a link that is a direct element of a table cell goes and which keeps its title). Inline html and a
  custom identifier token are no content there (the flattened label drops them and the dispatch renders neither), so they alone do not make a
  label "formatted". The directives (`BUTTON`, `IFRAME`, the `[?]` reference marker) are recognised on the flattened label first and are unchanged.
- **Trust boundary:** no user-derived string reaches a raw-html source. The thematic break is the constant `<hr>`, a code block's content is
  escaped, and `Html` / `HtmlBlock` are never rendered (allowlisted in the guard with that reason).
- The leading `|` convention (no bullets, pipe stripped) applies to the direct paragraphs of an unordered list's items only.

## Framework labels: the root frame (plan-372 A2, kanban 23676d3c)

The framework's own fixed strings are localised through ONE mechanism, the `FrameworkLabel` enum (internal, `react4j-core-components`, package `service.internal.service`; "Framework
labels" in that module's `CLAUDE.md` says how a component adds a member). In this module `ReactUIServiceImpl#asNodeHierarchy` resolves the three root-frame labels (`SKIP_LINK`,
`TOGGLE_NAVIGATION`, `BUSY`) through the injected `LocalizedTextResolverService` (the same bean the component factory uses) into `HomePageNode#labels`, a `Map<String, I18nTextValue>`
keyed by `FrameworkLabel#key()` (`skipLink`, `toggleNavigation`, `busy`), `@JsonInclude(NON_NULL)`. A hand-constructed `ReactUIServiceImpl` in a test has no resolver and so no `labels`
key (the field is `null`, never a failure). With no translation the value is `{"DEFAULT":"<English>","en":"<English>"}`, which is the English the client always showed.

- **Caching finding (the cliff-C3 risk, measured by reading the code and by test).** `/ui` caching (`ui.cache.duration`, `UICacheEnabledFlag`, `ReactUIContextManager.cached`) caches the
  `ReactUIInternal` root, that is the COMPONENT TREE, not rendered nodes: `asNodeHierarchy()` runs on every `GET /ui`, and every text, the labels included, is resolved there against
  the request locale (`LocaleService#getRequestLocale`, from `Accept-Language` or the explicit `{languageTag}` path). So a label is exactly as locale-correct as an application text and
  adds no new risk. Pinned by `FrameworkLabelsGermanProviderEndToEndTest` (the same root answers German, English, German in turn).
- **The golden `location/pin/ui.json`** of `UnchangedOutputPinTest` gained the one `labels` suffix (criterion 2b: the node gained a field); `event.json` and `index.html` are unchanged.
  Every case of the parity golden gained it in its root too.
- **Tests:** `FrameworkLabelsGermanProviderEndToEndTest` (real `GET /ui`, a test `TranslationProvider` bean answering German for `de`, packages `frameworklabels`, outside the
  `@EnableReactUI` scan), `FrameworkLabelsWithoutProviderEndToEndTest` (English for `de` too, package `frameworklabelsplain`; the provider is a bean of the whole context, so it needs its own).
  The browser half is `FrameworkLabelsBrowserIT` in `react4j-ui-test`.

## Renderer field parity guard (plan-320 S28, kanban fb604efe)

The static HTML renderer (`react4j-core-components` templates and `NodeRenderer`s) and the React renderer (`react4j-core-ui`
`renderer/components/*.tsx`) are two independent hand-written implementations of one node contract. `RendererFieldParityGuardTest`
(`service.internal.service`, with `RendererFieldParityInventory`, `RendererFieldParityClassification`, `RendererFieldParityCases`) compares
them field by field, so that a node field honoured by one and ignored by the other no longer passes every test. It is the guard of the first row
of "Known defect classes" in `react4j-core-components/CLAUDE.md`.

- **Inventory.** The node classes with a registered static HTML renderer (every argument-free `new*` of the real `UIComponentFactory`, plus the
  sub-component walk for a configured `ListView`), and every node class reachable from their serialised properties (a concrete `Node`, or a member
  class of an inventoried class: `NavigationBarNode.Entry`, `TableNode.OptionsNode`, `GridContainerNode.CellNode`). For each class the property set
  is read from the Jackson `BeanSerializer` of the mapper that writes the real `/ui` response (the converter of `RequestMappingHandlerAdapter`), so a
  public getter without `@JsonProperty`, a rename and an `@JsonIgnore` count as they do on the wire. Keyed `OwnerClass#property` with the nested
  class name (`TableNode.CellNode#content`), never by the node `type` string (Grid and Table both name sub-nodes `ROW`/`CELL`). At the change:
  40 registered classes, 47 inventoried classes, 306 properties. The survey counted 41: the 41st was a standalone `RangeNode`, whose `RangeImpl` had no
  factory method (only tests constructed it), so its renderer registration was unreachable and not inventoried. That standalone Range (`domain.Range`,
  `RangeImpl`, `RangeNode`, `range.html`, and `Range.tsx` in core-ui) was deleted by plan-372 slice R2 (user decision, 2026-12-12), so no such node class
  exists any more. The form range (`Form#addRange`, `RangeFormElement`, `FormRangeNode`) is a different thing and stays.
- **Classification** (`RendererFieldParityClassification#declared`, one entry per key; the universal properties `type` and what `AbstractNode`
  declares are classified once, by rule). Exactly one of `BOTH` (has a case), `STRUCTURAL` (reason), `BASELINE` (not compared yet) or
  `KNOWN_STATIC_DIVERGENT` (reason and tracking card id; its case must show the field in NEITHER static variant and turns stale when the static
  renderer starts honouring it). Fails by name on an unclassified key, a stale key, a blank reason, a missing card, a `BOTH` without a case, a
  case without a `BOTH`/`KNOWN_STATIC_DIVERGENT` entry, and a BASELINE count different from the committed `BASELINE_COUNT` (exact equality, both
  directions: the ratchet only moves down, by converting entries, and a new field parked as BASELINE raises it visibly).
- **How to classify a new field.** The guard fails naming `OwnerClass#property`. Decide: (1) the property only holds child nodes: `STRUCTURAL`
  with the child-composition reason; (2) the static render documents it as not applicable (javadoc "structural difference of the static render"):
  `STRUCTURAL`, citing the javadoc; (3) otherwise write a case in `RendererFieldParityCases` (the component built through the builder API WITH
  the field and WITHOUT it, plus ONE selector, or a text literal for element content, that shows in the output of the first and not the second),
  list the key under `both(...)` and run the guard. If the case fails on the static side it is a real static divergence: classify
  `KNOWN_STATIC_DIVERGENT` with a card, do not fix the renderer inside the guard; (4) if you cannot write the case now, `BASELINE` and raise
  `BASELINE_COUNT` by one, in the diff. Selectors are limited to tag, class, id, attribute presence/equality, `:not(.class)` and the descendant and
  child combinators (`RendererFieldParityCases.SELECTOR_GRAMMAR`) so that jsoup here and `querySelector` in the browser agree; sentinel values are
  alphanumeric because the static output is HTML escaped. Then regenerate the golden (below).
- **Golden for the React side.** `react4j-core-ui/src/main/react/src/parity/renderer-field-parity-cases.json` holds, for every case, the node JSON
  exactly as `GET /ui` answers it (the cases are rendered through the real `MockMvc` `/ui` and the static HTML of the same root, so the two
  renderers see one page), with and without the field, the selector or text, the key and the classification. It is written ONLY when the system
  property `react4j.parity.capture=true` is set; every ordinary run compares the parsed trees and fails, naming the differing cases and this command,
  when it is stale or unreadable: `mvn -o -f C:\W\workspace\React4J\react4j-modules\react4j-core\pom.xml test -Dtest=RendererFieldParityGuardTest
  -Dreact4j.parity.capture=true`. Commit the result. The path is resolved from the module directory (`basedir`) and the guard asserts that the file
  and the frontend project exist (a guard must not pass against a path that is not there). The jest half exists (S28b): `RendererFieldParity.test.tsx`
  next to the golden in `react4j-core-ui` renders each case's JSON with the real `Renderer` and checks the same selector or text both ways; a case the
  React side fails is either fixed in the component or added, with a reason naming a card, to `KNOWN_DIVERGENCES` in that test (see `react4j-core-ui/CLAUDE.md`).
  After regenerating the golden, run `npm test` in `react4j-core-ui/src/main/react`: new or changed cases are judged there.
- **Can it fail** (three separate controls): the predicate (`testThePredicatesFlagTheirViolations`, synthetic input for every check), the denominator
  (`testEveryPropertyOfEveryRegisteredNodeClassIsClassified` asserts and prints the number of classes and keys) and the real population (a property
  added to a real node class goes red by name, shown by shadowing `CardNode` with a copy carrying one extra `@JsonProperty` field in this module's
  test sources, then deleting the copy).
- **Known blind spots, by design of the first slice**: the 27 child-composition properties are STRUCTURAL, so a renderer dropping a whole child list
  or `content` is not seen (convert one to `BOTH` with a case that nests a recognisable child); `BASELINE` fields are not compared at all; a value-level
  difference (a wrong class, the wrong text) is seen only where the case's selector or text names it. `jsoup` (`test` scope) is the selector engine.

## Known defect classes

Recorded by the orchestrator, keyed by the property that was violated, not the symptom. Look up a new defect here by its property before diagnosing it.

| Class (property) | Occurrences | Guard | Status |
|---|---|---|---|
| A node renderer must be registered under its node's real type key. `NodeHierarchyStaticRenderer`'s `register` derives the key by instantiating the node class reflectively and reading `Node#getType()`; a node class without a no-arg constructor (a Lombok `@Builder`-only class) silently registers under `""` and then captures every OTHER node whose type is `""` | plan-277 F3: `TableNode` registered under `""` and was handed `TabsNode.ContentElement`, so any page holding a Table and Tabs failed with HTTP 500 (`ClassCastException` in `TableRendererImpl`); the earlier occurrence is recorded in the memory entry `react4j-noderenderer-registration-silent-noop-wrong-class-or-missing-noarg-ctor` | Guarded at source: `NodeHierarchyRenderingProcessorImpl#register` throws `IllegalArgumentException` (naming the node class, the render type and the reason) for a node class with no instantiable no-arg constructor or a null/empty `getType()`, instead of falling back to `""`; plus `NodeRendererRegistrationKeyGuardTest` (enumerates every argument-free component of the real `UIComponentFactory`, registers each renderer through the real `register`, asserts a non-empty key and no two node classes on one key; the refusal itself is pinned for an uninstantiable class and for an empty type, with a control that a well-formed class still registers). Census at the change: all 40 node classes registered in `react4j-core-components` have a no-arg constructor and a non-empty type; no project outside React4J implements `manageNodeRenderers` or registers on a `NodeRendererRegistry` | fixed (plan-277 section 8, kanban b26f473e) |
| A server event response must echo the handler-modified state for the originating context; echoing the request's contexts overrides it | plan-277 F3: form validation feedback was lost - `EventHandlerServiceImpl.echoEveryContext` echoed the request's own contexts, and core-ui `Backend.ts` applies `dataWithContexts` over `dataWithContext`, so the echo overwrote the state the handler had just modified for the originating context | `EchoedInternalDataOfOriginatingContextTest` (the originating context's `dataWithContexts` entry carries the handler's internalData, whether the request listed that context or not, and a second context's entry keeps exactly the request's internalData; shown red against the old `echoEveryContext`); the browser checks `ShowcaseCoverageChecks#testInvalidField...` / `#testValidField...` (MODERN and TABLER, no longer `@Disabled`; shown red against the unfixed core jar, green with the fix). Fix: `echoEveryContext` takes the handler's internalData for the originating context; every other context keeps the request's, so one form's messages never reach another | fixed (plan-277 section 8, kanban 767dcd0e) |
| A `java.io.tmpdir` redirected through a surefire argLine must exist before the forked JVM first uses it | plan-277 section 11 (kanban b3f28832): react4j-ui-test after `mvn clean`, a one-step `mvn -o clean install -pl react4j-app-modules/react4j-ui-test` ran 18 tests with 10 errors (`IllegalStateException: Could not initialize plugin: interface org.mockito.plugins.MockMaker`, caused by `IOException` path not found, in every Mockito/`@TempDir` class before `UnbufferedUploadTransportGlobalCeilingTest` created the directory), BUILD FAILURE, exit 1, reproduced twice; earlier occurrence in another project recorded in the memory entry `module-wide-surefire-tmpdir-argline-breaks-every-tempdir-in-the-module` (`@TempDir`) | The build creates the directory: `react4j-ui-test/pom.xml` execution `create-surefire-java-io-tmpdir` (`maven-resources-plugin:copy-resources`, phase `generate-test-resources`, creates exactly `target/surefire-java-io-tmpdir`); red-before/green-after on the identical one-step command (18 tests, 10 errors, exit 1 before; 18 tests, 0 errors, exit 0 after) and the full-reactor one-step `mvn -o clean install -DexcludedGroups=` | fixed (plan-277 section 11, kanban b3f28832) |
| The shared app parent declares only what every app needs; an opt-in capability's dependency arrives only with its opt-in. eact4j-app-modules (the parent of eact4j-app-starter-parent and eact4j-ui-test) declared eact4j-data-datagrid as a plain dependency, so every app on the starter parent got CommonsDataGrid -> Apache Ignite -> Calcite/Avatica/httpclient5 and an OpenTelemetry OTLP exporter without its SDK, although the datagrid provider was never wired (its configuration had no stereotype and nothing imported it) | Four downstream workarounds for the one cause: DeployerApplication's OpenTelemetry exclusion and its httpcore5 restore; MarkdownServer (plan-232 Stage 0); react4j-ui-test's explicit httpcore5 (plan-235 S3); SecureVault's ignite-core exclusion (2026-08-21) and then its red build (2026-10-05: 325 run / 1 failure / 78 errors, every @SpringBootTest context broken by the dangling OTLP exporter) | Fixed at the source by plan-281: eact4j-app-modules keeps only eact4j-core and eact4j-data-inmemory; the datagrid provider is an opt-in (@EnableReactUIDataGridRepository, the app declares eact4j-data-datagrid itself). Guards: EnableReactUIDataGridRepositoryTest in eact4j-data-datagrid covers the opt-in half (its @EnableReactUIRepository scan test fails if the datagrid configuration ever becomes scannable, shown red against a stereotyped configuration; and the datagrid provider is @Primary, so it wins a single RepositoryProvider injection next to the in-memory one, shown red without it). The parent's dependency list itself has no guard yet: a classpath guard in eact4j-ui-test (which inherits eact4j-app-modules exactly as an app does), failing if any org.apache.ignite or org.omnaest.react4j.data.datagrid class is loadable, is proposed and not built | fixed at the source (plan-281 S1); removal of the downstream workarounds is plan-281 S2 |
| A renderer's dispatch over a closed element vocabulary silently drops a member it does not map (React4J `MarkdownServiceImpl` over CommonsMarkdown's `MarkdownUtils.Element` kinds): the vocabulary is CommonsMarkdown's `as*` methods and the style flags of `MarkdownUtils.Text`, so React4J cannot make its dispatch exhaustive at compile time and an unmapped kind just yields nothing | Strikethrough parsed then rendered unstruck (memory `react4j-markdown-parses-strikethrough-then-renders-it-unstruck`); plan-283 S1: an ordered list (`1. ...`) was dropped entirely and a list nested into a list item was dropped; plan-284 S2 (kanban `79ce393f` and `f6014ffd`): **occurrence 4** a block quote was flattened to a plain paragraph (CommonsMarkdown exposed no block quote element), **occurrence 5** the children of a list item other than paragraphs and lists (code block, heading, image, table) were dropped and a second paragraph of a loose item became an entry of its own (CommonsMarkdown flattened the items), **occurrence 6** bold was mapped to a paragraph-wide class (`font-weight-bold`) that none of the three served sheets defines, and italic and strikethrough were never read at all; thematic break and task list marker were dropped too; plan-286 S1 (kanban `698a6daa`): **occurrence 7** emphasis, inline code and an image inside a LINK LABEL were dropped (the label was the flattened `getLabel()` string, which has no room for a flag or an image: `[![alt](img)](url)` was an EMPTY anchor, and `**bold**` inside a label lost its bold), and an `[ICON:...]` directive dropped the flags of the run it sat in | Fixed at the source in CommonsMarkdown (opt-in `BlockQuote` and `ListItem` elements) and in `MarkdownServiceImpl` (one dispatch `parseMarkdownElements` for the document, table cells, quotes and list items; `Text.withEmphasis`; thematic break as constant `<hr>`; task marker as a glyph), and **guarded mechanically** by `MarkdownCompletenessGuardTest`: it reads the vocabulary REFLECTIVELY (every `as<Kind>()` of `Element` answering an `Optional` of an element subtype, minus the generic `as(Class)` and `asElementWithChildren`, plus every boolean `is*` of `MarkdownUtils.Text`), so a kind added to CommonsMarkdown with neither a fixture nor an allowlist entry fails BY NAME, and a stale key fails too; each fixture is first proven to parse into its kind with `MarkdownServiceImpl.PARSE_OPTIONS` (the single place the options live) and then rendered through the real `/ui` pipeline at top level, as a list item child and as a block quote child, where its evidence (a sentinel text, an href, an image source, `<hr`, a glyph, an emphasis value) must be found in the node tree; the allowlist (`Html`, `HtmlBlock`: user supplied markdown, so raw html is never rendered, a script injection path; `CustomIdentifier`: a parse-time token with no content) has to leave NO evidence, so a kind that starts rendering turns its entry stale. Can-it-fail shown: removing the thematic break mapping made the guard fail naming `element:ThematicBreak` in all three contexts; a fake kind in the vocabulary fails with `vocabulary member element:Callout has neither a fixture nor an allowlist entry` (permanent test `testAnUnaccountedNewKindAndAStaleKeyAreEachNamedByTheCheck`). Plus per-kind tests in `MarkdownListRenderingTest` and `MarkdownBlockAndEmphasisRenderingTest`. **Extended to a fourth context, `LINK_LABEL` (plan-286 S1)**: the fixture is placed as `[` + markdown + `](https://example.org/zqlinklabel)`, the parse check descends into `Link.getElements()` (a Link is not an `ElementWithChildren`) and only counts elements inside a label, and a rendered kind's evidence has to be found UNDER AN ANKER node (a control proves the anker itself rendered, so an absence is not vacuous). Applicability there is explicit and complete: `LINK_LABEL_APPLICABLE` (Text, Code, Image, LineBreak, Html, CustomIdentifier and the three flags) and `LINK_LABEL_NOT_APPLICABLE` (every block construct plus Link, each with a non-blank reason); a kind with neither entry, with both, a blank reason or a stale key fails by name (permanent test `testALinkLabelKindWithNeitherEntryOrBothOrABlankReasonOrAStaleKeyIsNamed`). Can-it-fail shown on the old `getLabel()` mapper: red naming `flag:Bold`, `flag:Italic`, `flag:Strikethrough` and, besides them, `element:Image` and `element:LineBreak` @ LINK_LABEL (both were really dropped); after the fix, reverting the label mapping in the paragraph branch makes the guard red again and reverting it in the block branch makes `MarkdownLinkLabelRenderingTest` (table cell) red; removing `element:Image` from the applicability set without a not-applicable entry fails naming it. Per-kind tests: `MarkdownLinkLabelRenderingTest` | guarded (plan-284 S2; link label plan-286 S1) |
| UI state that must not outlive its browser page (an open dialog, a menu, a dismissed banner) is scoped to the page load and is never shared by two tabs of one user. An application field (`AtomicBoolean dialogOpen`) is per user, so a reload or a second tab sees the other page's dialog. | NodeStudioPoC plan-408 (first occurrence): solved app-side by keying state on the raw `X-React4J-View` header, adding a hidden push node, and clearing on `GET /ui`. | Made possible at the source by plan-409 (kanban bf1edf3a): `VolatileUIState` / `PageAttachment` (section "Volatile UI state per page attachment" below), pinned by `VolatileStateEndToEndTest`, `PageAttachmentEndToEndTest`, `VolatileStateDetachedEndToEndTest` and the browser ITs `VolatileUIStateBrowserIT` / `VolatileUIStateReconnectBrowserIT`. Nothing stops an application from still keeping such state in a field. | First occurrence. The framework mechanism exists; NodeStudio's migration onto it is kanban 2e5113fc. |

## Volatile UI state per page attachment (plan-409, kanban 0f7f7446)

UI state that must not outlive its browser page (an open dialog, an expanded menu, a dismissed banner) is held by the framework per page, so an application replaces a shared `AtomicBoolean dialogOpen` field with `VolatileUIState.value("dialogOpen", false)`. The value is gone after a reload, kept while the page only reconnects its push stream or navigates back and forth, and never shared by two tabs. An application that does not use the API sees no behaviour change: no response body of any request differs (`UnchangedOutputPinTest`, goldens untouched).

- **Public API** (`org.omnaest.react4j.domain.provider`, beside `RequestLocation` and `Navigator`; the javadoc carries the usage example): `PageAttachment` (injectable; `HEADER_NAME`, `getId(): Optional<String>`, `isIdentified()`, `isFresh()`), `PageAttachmentListener` (SPI, any bean; `onFreshAttach(PageAttachment)`), `VolatileUIState` (injectable; `<T> VolatileValue<T> value(String name, T defaultValue)`) and `VolatileValue<T>` (`get()`, `set(T)`, `reset()`). Internals are in `service.internal.attachment` (reached by the `@EnableReactUI` scan): `PageIdResolver`, `KnownPageRegistry`, `VolatileValueStore`, `PageAttachmentInterceptor` (registered by `PageAttachmentWebConfiguration`, a plain `WebMvcConfigurer`), and the facades `PageAttachmentImpl` and `VolatileUIStateImpl`.
- **Volatile or navigational (the rule an application applies).** Ask what the user expects after a reload. A *mode of this view* (dialog, menu, banner) is volatile. *Where the user is* (selected item, open view) is navigational: keep it in the application as before, or in the URL (`RequestLocation`, `Navigator`); the framework never touches it. **Draft input that carries real work is neither: it is durable** and the application keeps it, so that a reload or a second tab cannot lose it (card item 4). Volatile state may vanish at any time without harm.
- **Wire meaning of `X-React4J-View`.** One id per browser page (one load in one tab), the SAME header the push view of `POST ui/event` already used, so `PageAttachment.HEADER_NAME` is the only definition of the string (`ServerPushImpl.VIEW_HEADER` points at it). The server reads it on every UI request: `GET/POST ui`, `POST ui/event`, `POST ui/data/query`, both uploads, each also with a language tag. The client sends it on all of them from plan-409 S2 on; before that a bundle sends it on `POST ui/event` only, and a page without it is served as the unidentified page. The push stream keeps `?view=` (an `EventSource` cannot send headers). The id is client input: `[A-Za-z0-9_-]{1,128}` (the push view grammar), anything else (blank, absent, a forbidden character, 129 characters) is no id and never an error; it only selects which page's volatile values apply and never crosses principals (principal = `getUserPrincipal()` name, null equals null, as in push).
- **Fresh versus reconnect.** The first UI request the server sees for (principal, id) is fresh, whatever its kind (an event may be first after a server restart); every later one is not, so a second `GET ui` of the same id (popstate, reconnect) is not fresh. A client without a usable id is ONE unidentified page per principal (header-less clients: MockMvc, an old bundle, a script), and every `GET ui` / `GET {languageTag}/ui` without a usable id is fresh and RESETS that page's volatile values (the only way such a client can say "I reloaded"); nothing else resets. Listeners (`PageAttachmentListener` beans, `@Order` respected) run once per fresh attach on the request thread BEFORE the controller, after the reset, so a listener's effect is in the render of that same request; one that throws is logged at WARN and skipped.
- **Scope and resolution.** One value per (principal, page id, name). Every `VolatileValue` call resolves the page from the request bound to the thread AT THAT MOMENT, never a captured one, so a handle can sit in a field and be used by an event handler registered at an earlier render: it writes the page of the request that invokes it. A UI request is a request whose handler is a method of `ReactUIController`, `DataController` or `FileUploadController` (decided by handler, not by path, so it follows the controllers); `GET /`, the index and language index pages, `sitemap.xml` and `GET ui/push` are not UI requests and register nothing. The interceptor binds a `PageAttachmentRequestState` request attribute; its presence is what "attached" means.
- **Detached.** With no UI request bound to the thread (the static index pre-render inside `GET /`, which is cached about 5 s and served to every visitor; the root consumer at startup; any background thread) `get()` returns the default, `set` and `reset` throw `IllegalStateException` saying why, `getId()` is empty and `isFresh()` false. Never read another page's value there: the cached index page would publish it to everyone.
- **Bounds.** `react4j.attachment.max-pages` (default 1000, the order of `react4j.push.max-views`) bounds the known-page registry and the value store each, least recently used first (`BoundedLruMap`). A page entry disappears when its last value returns to its default (a value equal to the default is never stored). A forgotten page is met as fresh again, and its values are gone: that is the meaning of volatile. Memory only: a server restart resets everything.
- **Traps.** (1) `RequestContextHolder` is bound in `@SpringBootTest(MOCK)` test threads, so a test of "no request" must `resetRequestAttributes()` first (and restore it); a bound request that is not a UI request is detached too. (2) Read the value inside a `RerenderingContainer` content function: a root consumer runs once, at startup, with no page. (3) The index page is cached per Spring context for a few seconds: a test that asserts on the static pre-render owns its context and its first `GET /` (`VolatileStateDetachedEndToEndTest`). (4) Spring Boot's test type filter keeps the nested classes of a test class out of every component scan: register a test listener bean with `@Import` on the test application, not as a nested `@Component`. (5) Each test application lives in its own package outside `org.omnaest.react4j.service` and `.component`; tests that share a context share the store, so use page ids and principals of their own. (6) The `{languageTag}` form of the data endpoint is `ui/{languageTag}/data/query`, not `{languageTag}/ui/data/query`.
- **Tests.** Unit, no mocks: `PageIdResolverTest`, `KnownPageRegistryTest`, `VolatileValueStoreTest` (package `service.internal.attachment`). Through the real service graph with MockMvc: `VolatileStateEndToEndTest` (package `volatilestate`: reload, same page again incl. `POST ui` with no push stream, two tabs, header-less client, principals, a navigational field untouched, untrusted ids), `PageAttachmentEndToEndTest` (`volatilestateattachment`: fresh versus reconnect, the listener, a handler from an earlier render, which requests register and which reset), `VolatileStateDetachedEndToEndTest` (`volatilestatedetached`: the static index pre-render and outside any request). The browser half is plan-409 S3 in `react4j-ui-test` (real Chromium, the real bundle; fixture `VolatileStateFixtureScreen`): `VolatileUIStateBrowserIT` (reload, two tabs, one page id on every UI request and push stream request of a page load and another after a reload) and `VolatileUIStateReconnectBrowserIT` (the stream completed at `react4j.push.max-age=2s`, re-opened by the browser with the same id, the dialog still open); the client half is plan-409 S2.
