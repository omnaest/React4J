# react4j-test

Shared browser-test support for React4J applications: **the one statement of "wait until this has settled"**
for Playwright-Java tests, so that a browser verdict does not depend on machine load. Created by kanban
98b80c68 (plan-320 S29), after the same defect - a geometry read taken after a fixed `waitForTimeout(...)` that
raced an animation - had been paid for three times in KanbanBoardServer.

## What it is, and what it is not

- **One class**, `org.omnaest.react4j.test.BrowserSettleUtils` (`src/main/java`), with Playwright at `compile`
  scope. It knows Playwright, Bootstrap's `.modal.show` and React4J's `.App[data-inflight-count]` settle signal,
  and nothing of any application.
- **Never published.** `maven.deploy.skip`, `central.skipPublishing` and `skipPublishing` are `true` in this POM
  and the central-publishing plugin is switched off. Do not deploy it, and do not add it to a deploy script.
  Consumers take it at **`test` scope** from the local repository.
- **Not the harness `docs/testing-contract-design.md` C3 describes.** No boot-MockApplication, no
  find-by-location, no read-node-state helpers. Only the settle waits, which is the part that proved painful.

## API (every method also has a variant taking an explicit `Duration`; the default is 15 s)

| Method | Waits until |
|---|---|
| `waitForSettledModal(page, cssDiscriminator)` / `waitForSettledModalContainingText(page, text)` | exactly ONE `.modal.show`, it contains the discriminator, its computed opacity is 1, fonts are loaded, no finite animation or transition runs in the document |
| `waitForNoModalShown(page)` | no `.modal.show` and no `.modal-backdrop` |
| `waitForIdle(page)` | `.App[data-inflight-count="0"]` and two animation frames have passed (the answer is committed) |
| `waitForNoRunningAnimations(page)` | no finite CSS animation or transition runs (a spinner or glow that repeats forever is ignored) |
| `waitForStableScroll(locator)` / `waitForStablePosition(locator)` | the scroll offsets / the box stayed identical for five consecutive frames |
| `awaitCondition(page, description, BooleanSupplier[, timeout])` | any Java condition (server state, a captured request list); throws `AssertionError` naming the description |
| `pollUntil(page, BooleanSupplier, timeout)` | same, but returns a boolean and never throws |

On timeout every wait throws an `AssertionError` that names what it was waiting for; the settled-modal wait also
prints what the page looked like (shown modals, which contain the discriminator, opacities, fonts, animations).

### The rules that make it work

1. **A settled-modal wait needs a positive discriminator** (a selector or text only the modal you opened has).
   "Some modal is shown and opaque" is true of the OUTGOING modal for the whole hand-over between two modals (the
   recorded failure: a card dialog handing over to a diagram overlay, the geometry read measuring the dialog's
   thumbnail). A blank discriminator is refused.
2. **Wait on an observable state, not on a duration.** The only fixed pause in the class is `pollUntil`'s 50 ms
   step between two evaluations of a Java condition, which pumps the page's events meanwhile; it is the helper's
   own mechanism and is not a wait on the page.
3. **`waitForIdle` needs a React4J page** (an `.App` root); on any other page it times out.

## Tests

`BrowserSettleUtilsTest` drives the predicates against real headless Chromium through `page.setContent(...)`
(`@Tag("browser")`, no Spring context, one Playwright per class), including the cases that must fail: two modals,
opacity 0.5, a missing discriminator, a long animation, a scroll that keeps moving. Browser tests are excluded from
the default build by the POM property `excludedGroups` (a property, not a plugin literal, so `-D` can clear it).

```cmd
cd react4j-modules\react4j-test
mvn -o clean install                       :: default build: compiles, installs, runs no browser test
mvn -o test "-DexcludedGroups="            :: the Chromium-backed predicate tests (about 30 s)
```

Build it with `mvn -f` on this module, never through the `react4j-modules` aggregator. Run `spotless:check`
explicitly: Spotless is not bound to the lifecycle in this reactor.

## Consumers

- `react4j-app-modules/react4j-ui-test` - the React4J browser ITs; guarded by `FixedSleepContainmentGuardTest`.
- `KanbanBoardServer` (outside this repository) - guarded by its `FixedSleepContainmentTest`; its
  `adapter.ui.ModalSettleSupport` names that application's three discriminators once.

After changing this module, `mvn -o clean install` it before building a consumer: they resolve the jar from the
local repository.
