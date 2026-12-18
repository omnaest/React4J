package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 K9 fix round 3: the property "a block's content fits inside its container at every supported width", on the fixture of
 * {@code SectionWalkingSkeletonUI} (profile {@code contentFitFixture}), on MODERN, TABLER and stock Bootstrap, light and dark, in a real browser:
 * <ul>
 * <li><b>A description list in a section</b> (level 1, 2 and 3), with a term that is one unbroken word and a value that is one unbroken word: at 1280, 800 and 400
 * nothing from the list up to its top level section (the page content is excluded: a sibling summary strip's negative gutter margin widens it by design), and no {@code dt} or {@code dd}, paints wider than it is ({@code scrollWidth <= clientWidth}), the page does not scroll
 * sideways, and at 1280 and 800 no term runs under its description. Round 2 measured a {@code dt.col-sm-4} with {@code scrollWidth} 346 inside a
 * {@code clientWidth} of 334 at 400, because the gutter of the list's row pushed it 12px past the container.</li>
 * <li><b>A summary strip of three tiles</b> (an odd number): at 400 the last tile takes the whole row and none sits alone in a half-width slot; at 800 and 1280 the
 * three tiles stand on one line at a quarter of the row each, as they always did.</li>
 * <li><b>A declared full-width column</b> ({@code Table#withStackedFullWidthColumns}) in a stacked table: at 400 its label and value boxes span the record's whole
 * content width on a line of their own and the value is one line, and the undeclared fields stay in two half-width slots; at 1280 the table form is unchanged.</li>
 * </ul>
 * Every probe has a negative control in this class that shows it can fail (testing P13).
 */
abstract class ContentFitChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH   = 1280;
    static final int            TABLET_WIDTH    = 800;
    static final int            PHONE_WIDTH     = 400;
    static final int            VIEWPORT_HEIGHT = 900;
    static final double         TILE_TOLERANCE  = 1.5;

    private static final String NO_MOTION_STYLE = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                  + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS      = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    private static final String LISTS_JS        = """
            () => {
              const describe = e => e.tagName.toLowerCase() + '.' + String(e.className).trim().split(/\\s+/).slice(0, 2).join('.');
              const textBox = el => { const r = document.createRange(); r.selectNodeContents(el); const b = r.getBoundingClientRect();
                return b.width === 0 && b.height === 0 ? null : { left: b.left, right: b.right, top: b.top, bottom: b.bottom }; };
              const lists = Array.from(document.querySelectorAll('main .react4j-description-list')).map(dl => {
                const chain = []; for (let e = dl; e && !e.classList.contains('react4j-page-content'); e = e.parentElement) { chain.push(e); }
                const checked = chain.concat(Array.from(dl.querySelectorAll('dt, dd')));
                const overflowing = checked.filter(e => e.scrollWidth > e.clientWidth + 1).map(e => describe(e) + ' ' + e.scrollWidth + '>' + e.clientWidth);
                const overlaps = [];
                Array.from(dl.children).filter(e => e.tagName === 'DT').forEach(dt => {
                  const dd = dt.nextElementSibling; const a = textBox(dt); const b = dd ? textBox(dd) : null;
                  if (a && b && a.left < b.right - 1 && b.left < a.right - 1 && a.top < b.bottom - 1 && b.top < a.bottom - 1) { overlaps.push(dt.textContent.trim().substring(0, 24)); }
                });
                const section = dl.closest('section, [data-level]');
                return { level: section ? section.getAttribute('data-level') : null, items: dl.querySelectorAll('dt').length, overflowing: overflowing, overlaps: overlaps };
              });
              return { lists: lists, pageScrollWidth: document.documentElement.scrollWidth, pageClientWidth: document.documentElement.clientWidth };
            }
            """;

    private static final String TILES_JS        = """
            () => {
              const section = document.querySelector('main section[data-role=summary]'); if (!section) { return null; }
              const content = section.querySelector('.react4j-section-content'); const c = content.getBoundingClientRect();
              const items = Array.from(content.children).map(i => { const r = i.getBoundingClientRect();
                return { left: r.left, top: r.top, width: r.width, classes: String(i.className) }; });
              return { containerWidth: c.width, items: items };
            }
            """;

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    @Test
    public void testTheServedBundleHoldsTheContentFitContract()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        java.util.regex.Matcher bundle = java.util.regex.Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-description-list row gx-0 mb-0", "col-sm-4 pe-sm-3 text-break text-body-secondary fw-normal", "stackedFullWidthColumns"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    // ---- a description list in a section fits its container

    @Test
    public void testNoDescriptionListOverflowsItsContainerOrTheViewportAtAnyWidthAndNoTermRunsUnderItsDescription()
    {
        List<String> violations = new ArrayList<>();
        for (int width : new int[] {DESKTOP_WIDTH, TABLET_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            violations.addAll(listViolations(this.lists(), "@" + width, width >= 576));
        }
        assertEquals(List.of(), violations);
    }

    /**
     * Negative control: the old behaviour put back by hand (a negative margin that pushes the list's row past its container and word breaking switched off) is
     * reported at 400 as an overflow and at 1280 as a term running under its description.
     */
    @Test
    public void testTheListProbeReportsAnOverflowingContainerAndATermRunningUnderItsDescription()
    {
        this.openAt(PHONE_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-description-list { margin-right: -24px !important; margin-left: -12px !important; }"
                                                                       + " .react4j-description-list dt, .react4j-description-list dd"
                                                                       + " { word-break: normal !important; overflow-wrap: normal !important; }"));
        List<String> phone = listViolations(this.lists(), "control@400", true);
        assertTrue(phone.stream()
                        .anyMatch(violation -> violation.contains("overflows")),
                   "an overflowing container is reported: " + phone);

        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-description-list dt, .react4j-description-list dd"
                                                                       + " { word-break: normal !important; overflow-wrap: normal !important; }"));
        List<String> desktop = listViolations(this.lists(), "control@1280", true);
        assertTrue(desktop.stream()
                          .anyMatch(violation -> violation.contains("runs under")),
                   "a term that runs under its description is reported: " + desktop);
    }

    /**
     * The lists the probe saw are the three of the fixture (levels 1, 2 and 3), each with its five items, so that "no violation" is not "nothing measured".
     */
    @Test
    public void testTheProbeSeesTheThreeListsOfTheFixtureAtLevelsOneTwoAndThree()
    {
        this.openAt(DESKTOP_WIDTH);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lists = (List<Map<String, Object>>) this.lists()
                                                                          .get("lists");
        assertEquals(List.of("1", "2", "3"), lists.stream()
                                                  .map(list -> (String) list.get("level"))
                                                  .toList());
        assertEquals(List.of(5, 5, 5), lists.stream()
                                            .map(list -> ((Number) list.get("items")).intValue())
                                            .toList());
    }

    // ---- an odd number of summary tiles

    @Test
    public void testAnOddNumberOfSummaryTilesLeavesNoTileAloneInAHalfWidthSlotOnAPhoneAndTheDesktopLayoutIsUnchanged()
    {
        List<String> violations = new ArrayList<>();
        for (int width : new int[] {DESKTOP_WIDTH, TABLET_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            violations.addAll(tileViolations(this.tiles(), width));
        }
        assertEquals(List.of(), violations);
    }

    /**
     * Negative control: without the full-width class on the last tile, a phone shows it alone in a half-width slot (the layout of round 2), and with it on every
     * tile a desktop shows three full-width tiles one under the other.
     */
    @Test
    public void testTheTileProbeReportsALoneHalfWidthTileOnAPhoneAndFullWidthTilesOnADesktop()
    {
        this.openAt(PHONE_WIDTH);
        this.page.evaluate("() => document.querySelectorAll('main section[data-role=summary] .react4j-section-content > div').forEach(i => i.classList.remove('col-12'))");
        List<String> phone = tileViolations(this.tiles(), PHONE_WIDTH);
        assertTrue(phone.stream()
                        .anyMatch(violation -> violation.contains("half-width")),
                   "a lone half-width tile is reported: " + phone);

        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main section[data-role=summary] .react4j-section-content > div"
                                                                       + " { flex: 0 0 100% !important; width: 100% !important; }"));
        List<String> desktop = tileViolations(this.tiles(), DESKTOP_WIDTH);
        assertFalse(desktop.isEmpty(), "full-width tiles on a desktop are reported");
    }

    // ---- a declared full-width column in a stacked record

    @Test
    public void testADeclaredColumnSpansTheContentWidthOfTheStackedRecordOnALineOfItsOwnAndTheUndeclaredFieldsStayInTwoColumns()
    {
        this.openAt(PHONE_WIDTH);

        List<Map<String, Object>> records = StackedRecordProbe.measure(this.page);

        assertEquals(SectionWalkingSkeletonUI.CONTENT_FIT_EMAILS.size(), records.size(), "the denominator: one record per partner");
        assertEquals(List.of(), StackedRecordProbe.violations(records, SectionWalkingSkeletonUI.CONTENT_FIT_TABLE_TITLES.get(SectionWalkingSkeletonUI.CONTENT_FIT_EMAIL_COLUMN)));
        assertEquals(List.of(), this.sidewaysScroll(), "the page does not scroll sideways at 400");
    }

    /**
     * Negative controls: the declaration taken away from the email field (what a table that never declared it draws) and a declaration put on an undeclared field
     * are each reported.
     */
    @Test
    public void testTheRecordProbeReportsAnEmailInAHalfWidthSlotAndAnUndeclaredFieldThatTookTheWholeWidth()
    {
        this.openAt(PHONE_WIDTH);
        this.page.evaluate("() => document.querySelectorAll('main [role=list] > [role=listitem] dl > div.col-12').forEach(f => f.classList.remove('col-12'))");
        List<String> undeclared = StackedRecordProbe.violations(StackedRecordProbe.measure(this.page), "Email");
        assertTrue(undeclared.stream()
                             .anyMatch(violation -> violation.contains("value box of 'Email'")),
                   "an email that is not full width is reported: " + undeclared);
        assertTrue(undeclared.stream()
                             .anyMatch(violation -> violation.contains("wraps over")),
                   "the email that wraps in the half-width slot is reported: " + undeclared);

        this.openAt(PHONE_WIDTH);
        this.page.evaluate("() => document.querySelectorAll('main [role=list] > [role=listitem]').forEach(r => r.querySelector('dl > div').classList.add('col-12'))");
        List<String> wide = StackedRecordProbe.violations(StackedRecordProbe.measure(this.page), "Email");
        assertTrue(wide.stream()
                       .anyMatch(violation -> violation.contains("not in a half-width slot")),
                   "an undeclared field that took the whole width is reported: " + wide);
    }

    /**
     * At 1280 the declaration changes nothing: the table form with its four headers and no stacked records.
     */
    @Test
    public void testAtDesktopWidthTheDeclarationChangesNothingAndTheTableFormShowsAllFourColumns()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(0, this.page.locator(StackedRecordProbe.RECORDS)
                                 .count(),
                     "no stacked record at 1280");
        assertEquals(SectionWalkingSkeletonUI.CONTENT_FIT_TABLE_TITLES, this.page.locator("main table thead th")
                                                                                 .allTextContents()
                                                                                 .stream()
                                                                                 .map(String::trim)
                                                                                 .toList());
    }

    // ---- pure checks

    /**
     * A list owes: nothing from it up to main and no dt or dd wider than its box, a page that does not scroll sideways, and, where the term and the description
     * stand side by side, no term running under its description.
     */
    @SuppressWarnings("unchecked")
    static List<String> listViolations(Map<String, Object> measured, String name, boolean sideBySide)
    {
        List<String> violations = new ArrayList<>();
        List<Map<String, Object>> lists = (List<Map<String, Object>>) measured.get("lists");
        if (lists.isEmpty())
        {
            return List.of(name + ": the page holds no description list, so nothing was measured");
        }
        if (((Number) measured.get("pageScrollWidth")).intValue() > ((Number) measured.get("pageClientWidth")).intValue())
        {
            violations.add(name + ": the page scrolls sideways (" + measured.get("pageScrollWidth") + " > " + measured.get("pageClientWidth") + ")");
        }
        for (Map<String, Object> list : lists)
        {
            for (Object overflowing : (List<Object>) list.get("overflowing"))
            {
                violations.add(name + ": level " + list.get("level") + " list overflows: " + overflowing);
            }
            if (sideBySide)
            {
                for (Object term : (List<Object>) list.get("overlaps"))
                {
                    violations.add(name + ": level " + list.get("level") + " term '" + term + "' runs under its description");
                }
            }
        }
        return violations;
    }

    /**
     * Three summary tiles: at 400 the first two share a line at half width each and the third takes the whole row on a line of its own; from md all three stand
     * on one line at a quarter of the row each.
     */
    @SuppressWarnings("unchecked")
    static List<String> tileViolations(Map<String, Object> measured, int width)
    {
        List<String> violations = new ArrayList<>();
        if (measured == null)
        {
            return List.of("@" + width + ": the page holds no summary section");
        }
        List<Map<String, Object>> items = (List<Map<String, Object>>) measured.get("items");
        double row = ((Number) measured.get("containerWidth")).doubleValue();
        if (items.size() != 3)
        {
            return List.of("@" + width + ": expected three tiles, found " + items.size());
        }
        double[] left = items.stream()
                             .mapToDouble(item -> ((Number) item.get("left")).doubleValue())
                             .toArray();
        double[] top = items.stream()
                            .mapToDouble(item -> ((Number) item.get("top")).doubleValue())
                            .toArray();
        double[] tileWidth = items.stream()
                                  .mapToDouble(item -> ((Number) item.get("width")).doubleValue())
                                  .toArray();
        if (width < 768)
        {
            if (Math.abs(top[0] - top[1]) > TILE_TOLERANCE || Math.abs(tileWidth[0] - row / 2) > TILE_TOLERANCE || Math.abs(tileWidth[1] - row / 2) > TILE_TOLERANCE)
            {
                violations.add("@" + width + ": the first two tiles do not share a line at half width each: " + items);
            }
            if (Math.abs(tileWidth[2] - row) > TILE_TOLERANCE)
            {
                violations.add("@" + width + ": the last tile is " + tileWidth[2] + "px wide, alone in a half-width slot, the row is " + row + "px (half-width)");
            }
            if (!(top[2] > top[0] + 1) || Math.abs(left[2] - left[0]) > TILE_TOLERANCE)
            {
                violations.add("@" + width + ": the last tile is not on a line of its own at the left edge: " + items);
            }
        }
        else
        {
            for (int index = 0; index < 3; index++)
            {
                if (Math.abs(top[index] - top[0]) > TILE_TOLERANCE || Math.abs(tileWidth[index] - row / 4) > TILE_TOLERANCE)
                {
                    violations.add("@" + width + ": tile " + index + " is not one of three quarter-width tiles on one line: " + items);
                }
            }
        }
        return violations;
    }

    // ---- support

    @SuppressWarnings("unchecked")
    private Map<String, Object> lists()
    {
        return (Map<String, Object>) this.page.evaluate(LISTS_JS);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> tiles()
    {
        return (Map<String, Object>) this.page.evaluate(TILES_JS);
    }

    private List<String> sidewaysScroll()
    {
        @SuppressWarnings("unchecked")
        Map<String, Object> measured = (Map<String, Object>) this.page.evaluate("() => ({ scroll: document.documentElement.scrollWidth, client: document.documentElement.clientWidth })");
        return ((Number) measured.get("scroll")).intValue() > ((Number) measured.get("client")).intValue() ? List.of("page scrolls sideways: " + measured) : List.of();
    }

    void openAt(int width)
    {
        this.page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        this.page.setViewportSize(width, VIEWPORT_HEIGHT);
        this.page.navigate(this.baseUrl() + "/");
        this.page.locator("h1.react4j-page-title")
                 .waitFor(new Locator.WaitForOptions().setTimeout(15000));
        this.page.waitForFunction(SETTLED_JS);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(NO_MOTION_STYLE));
        this.page.evaluate("document.fonts.ready.then(() => true)");
    }
}
