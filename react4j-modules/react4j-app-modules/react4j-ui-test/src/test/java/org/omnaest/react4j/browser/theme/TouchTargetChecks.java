package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 section 39 (K9 fix round 1, F1; the user approved the 44px floor on 2026-12-17): every touch target is at least 44 CSS px high, at 1280 and at 400, in a real
 * browser, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through the attribute {@code data-bs-theme}, see {@link #extraColorModes()}). The fixture is
 * {@value SectionWalkingSkeletonUI#CONTROLS_PROFILE}: one control of every kind. WCAG 2.5.5 target size.
 * <ul>
 * <li>Every kind of {@link #KINDS} is on the page (an absent kind is a violation, so the probe cannot pass by finding nothing) and every element of it measures at least
 * {@value #FLOOR}px: form buttons of every variant and size, a standalone button, dropdown toggles, text, password and select inputs, the password toggle (an input
 * group addon), the items of an open dropdown and of an open row menu, and the clickable target of a checkbox and a switch (the control plus its label).</li>
 * <li>A click {@value #CLICK_NEAR_EDGE}px inside the top and inside the bottom of the 44px target of a checkbox or switch toggles it, so the height is clickable and
 * not only painted.</li>
 * <li>At 400 the name link of a stacked record is at least {@value #FLOOR}px; at 1280 the link of a table cell is NOT padded out (it stays under the floor and the
 * cell keeps its compact padding).</li>
 * </ul>
 * Every limb has a negative control in this class (testing P13): the same probe, run on a page whose floor was removed, must name every kind, and a link padded at
 * desktop width must be reported.
 */
abstract class TouchTargetChecks extends ThemeBrowserSupport
{
    static final int                 DESKTOP_WIDTH   = 1280;
    static final int                 PHONE_WIDTH     = 400;
    static final int                 VIEWPORT_HEIGHT = 900;
    static final double              FLOOR           = 44.0;
    static final int                 CLICK_NEAR_EDGE = 2;

    private static final double      EPSILON         = 0.01;

    private static final String      NO_MOTION_STYLE = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                       + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String      SETTLED_JS      = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    /** The kinds of control the floor applies to, by a selector inside {@code main}; a {@code union:} selector measures each match's box together with its label's. */
    static final Map<String, String> KINDS           = new LinkedHashMap<>();
    static
    {
        KINDS.put("form button, link variant", "main .react4j-form-buttons button.btn-link");
        KINDS.put("form button, small outline", "main .react4j-form-buttons button.btn-sm");
        KINDS.put("form button, regular danger", "main .react4j-form-buttons button.btn-danger");
        KINDS.put("standalone button", "main button.btn-secondary");
        KINDS.put("standalone dropdown toggle", "main button.dropdown-toggle:not(td *):not(.react4j-table-record *)");
        KINDS.put("text input", "main input[type=text]");
        KINDS.put("password input", "main input[type=password]");
        KINDS.put("select", "main select");
        KINDS.put("input group addon (password toggle)", "main .input-group-text");
        KINDS.put("checkbox target (control plus label)", "union:main .form-check:not(.form-switch)");
        KINDS.put("switch target (control plus label)", "union:main .form-switch");
        KINDS.put("checkbox label", "main .form-check:not(.form-switch) .form-check-label");
        KINDS.put("row menu toggle", "main td button.dropdown-toggle, main .react4j-table-record button.dropdown-toggle");
    }

    /** The kinds that exist only while a menu is open; each is measured by opening one. */
    static final String         STANDALONE_ITEMS = "dropdown item (standalone menu)";
    static final String         ROW_ITEMS        = "dropdown item (row menu)";
    static final String         RECORD_LINK      = "record name link (stacked)";

    private static final String MEASURE_JS       = """
            (spec) => {
              const shown = e => { const r = e.getBoundingClientRect(); const cs = getComputedStyle(e); return r.width > 0 && r.height > 0 && cs.visibility !== 'hidden'; };
              const round = v => Math.round(v * 100) / 100;
              const out = {};
              Object.keys(spec).forEach(kind => {
                const selector = spec[kind];
                if (selector.startsWith('union:')) {
                  out[kind] = Array.from(document.querySelectorAll(selector.substring(6))).filter(shown).map(e => {
                    const boxes = [e.querySelector('input'), e.querySelector('label')].filter(Boolean).map(b => b.getBoundingClientRect());
                    const top = Math.min(...boxes.map(b => b.top)); const bottom = Math.max(...boxes.map(b => b.bottom));
                    return round(bottom - top); });
                } else {
                  out[kind] = Array.from(document.querySelectorAll(selector)).filter(shown).map(e => round(e.getBoundingClientRect().height));
                }
              });
              return out; }
            """;

    protected abstract String expectedThemeSheet();

    /** Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element. */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness

    @Test
    public void testTheServedSheetsHoldTheFloor()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher custom = Pattern.compile("href=\"(/css/custom\\.css[^\"]*)\"")
                                .matcher(indexHtml);
        assertTrue(custom.find(), "the served page links no custom.css: " + indexHtml);
        String sheet = this.page.request()
                                .get(this.baseUrl() + custom.group(1))
                                .text();
        assertTrue(sheet.contains("min-height: 44px") && sheet.contains("min-width: 44px") && sheet.contains("WCAG 2.5.5"),
                   "freshness: the served custom.css lacks the 44px floor (height and width), a stale sheet was served");
    }

    // ---- the floor, every kind

    @Test
    public void testEveryKindOfControlIsAtLeast44PixelsHighAtDesktopWidth()
    {
        this.checkEverywhere(DESKTOP_WIDTH, this::floorViolations);
    }

    @Test
    public void testEveryKindOfControlIsAtLeast44PixelsHighAtPhoneWidth()
    {
        this.checkEverywhere(PHONE_WIDTH, this::floorViolations);
    }

    /**
     * Negative control: the very probe above, on a page whose floor rules are switched off, names every kind, so a kind that stops being measured (a selector
     * that matches nothing) or a floor that stops holding cannot stay green.
     */
    @Test
    public void testTheFloorProbeNamesEveryKindOnAPageWhoseFloorIsSwitchedOff()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            assertEquals(List.of(), this.floorViolations(), "the control starts from a page that is fine (" + width + ")");
            this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".btn, .form-control, .form-select, .input-group-text, .dropdown-item, .form-check, .form-check-label,"
                                                                           + " .react4j-inline-link { min-height: 0 !important; }"));
            String all = String.join("\n", this.floorViolations());
            List<String> expected = new ArrayList<>(KINDS.keySet());
            expected.add(STANDALONE_ITEMS);
            expected.add(ROW_ITEMS);
            if (width == PHONE_WIDTH)
            {
                expected.add(RECORD_LINK);
            }
            for (String kind : expected)
            {
                assertTrue(all.contains("'" + kind + "'"), "the probe does not name '" + kind + "' at " + width + " with the floor off:\n" + all);
            }
        }
    }

    @Test
    public void testAnElementOf43PixelsIsReportedBecauseTheProbeHasNoToleranceBeyondRounding()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main select { height: 43px !important; min-height: 43px !important; }"));
        assertTrue(this.floorViolations()
                       .stream()
                       .anyMatch(violation -> violation.contains("'select'") && violation.contains("43")),
                   "a 43px select must be reported");
    }

    // ---- icon-only controls: 44 wide as well as 44 high (plan-372 section 39, K9 fix round 2, R2-F)

    /**
     * Round 1 measured the row-action toggle of a stacked record 34.8px wide while the height guard above passed (it only reads heights). Every control with no text
     * of its own (a row menu toggle, the password visibility toggle, an icon button) is at least {@value #FLOOR}px wide and high, at 1280 and at 400, on every sheet.
     * Both a row menu toggle and a password toggle must be on the page, so the probe cannot pass by finding nothing.
     */
    @Test
    public void testEveryIconOnlyControlIsAtLeast44PixelsWideAndHighAtDesktopWidth()
    {
        this.checkEverywhere(DESKTOP_WIDTH, this::iconOnlyViolations);
    }

    @Test
    public void testEveryIconOnlyControlIsAtLeast44PixelsWideAndHighAtPhoneWidth()
    {
        this.checkEverywhere(PHONE_WIDTH, this::iconOnlyViolations);
    }

    /**
     * Negative control: the same probe on a page whose minimum widths are switched off names the row menu toggle and the password toggle with their narrow width
     * (round 1: 34.8px), and a toggle forced to 43px wide is reported.
     */
    @Test
    public void testTheIconOnlyProbeNamesTheRowToggleAndThePasswordToggleOnAPageWhoseMinimumWidthIsSwitchedOffAndReportsA43PixelToggle()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            assertEquals(List.of(), this.iconOnlyViolations(), "the control starts from a page that is fine (" + width + ")");
            this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".btn, .input-group-text { min-width: 0 !important; }"));
            String all = String.join("\n", this.iconOnlyViolations());
            System.out.println("K9R2 icon-only BEFORE (minimum width switched off) " + this.expectedThemeSheet() + " " + width + ": " + all.replace('\n', ';'));
            assertTrue(all.contains("'" + ROW_TOGGLE + "'") && all.contains("wide"), "the probe does not name the row menu toggle at " + width + " with the minimum width off:\n" + all);

            this.openAt(width);
            this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".btn.dropdown-toggle, button.input-group-text { width: 43px !important; min-width: 43px !important; padding-left: 0 !important;"
                                                                           + " padding-right: 0 !important; }"));
            List<String> narrow = this.iconOnlyViolations();
            for (String kind : new String[] {ROW_TOGGLE, PASSWORD_TOGGLE})
            {
                assertTrue(narrow.stream()
                                 .anyMatch(violation -> violation.contains("'" + kind + "'") && violation.contains("43")),
                           "a 43px wide '" + kind + "' must be reported at " + width + ": " + narrow);
            }
        }
    }

    // ---- the clickable target of a checkbox or switch

    @Test
    public void testAClickNearTheTopAndNearTheBottomOfThe44PixelTargetOfACheckboxOrSwitchTogglesIt()
    {
        this.checkEverywhere(DESKTOP_WIDTH, this::clickTargetViolations);
        this.checkEverywhere(PHONE_WIDTH, this::clickTargetViolations);
    }

    @Test
    public void testTheClickProbeReportsATargetThatIsShorterThanItsFloor()
    {
        this.openAt(DESKTOP_WIDTH);
        assertEquals(List.of(), this.clickTargetViolations(), "the control starts from a page that is fine");
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".form-check, .form-check-label { min-height: 0 !important; }"
                                                                       + " .form-check .form-check-input { margin-top: 0 !important; }"));
        assertFalse(this.clickTargetViolations()
                        .isEmpty(),
                    "a checkbox whose label is only as tall as its text does not toggle on a click 42px below its top");
    }

    // ---- a table cell is not padded out

    @Test
    public void testAtDesktopWidthTheNameLinkOfATableCellIsNotPaddedOutAndTheCellKeepsItsCompactPadding()
    {
        this.checkEverywhere(DESKTOP_WIDTH, this::desktopCellViolations);
    }

    @Test
    public void testTheCellProbeReportsALinkThatWasPaddedOutToTheFloor()
    {
        this.openAt(DESKTOP_WIDTH);
        assertEquals(List.of(), this.desktopCellViolations(), "the control starts from a page that is fine");
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent("main table .react4j-inline-link { min-height: 44px !important; display: inline-flex !important; }"));
        assertFalse(this.desktopCellViolations()
                        .isEmpty(),
                    "a link padded out to 44px inside a desktop table cell must be reported");
    }

    // ---- probes

    private List<String> floorViolations()
    {
        List<String> violations = new ArrayList<>();
        Map<String, List<Number>> measured = this.measure(KINDS);
        measured.forEach((kind, heights) -> this.report(violations, kind, heights));

        // the items of a menu exist only while it is open
        Locator standalone = this.page.locator("main button.dropdown-toggle:not(td *):not(.react4j-table-record *)");
        standalone.click();
        this.page.locator("main .dropdown-menu.show")
                 .waitFor();
        this.report(violations, STANDALONE_ITEMS, this.measure(Map.of(STANDALONE_ITEMS, "main .dropdown-menu.show .dropdown-item"))
                                                      .get(STANDALONE_ITEMS));
        this.page.keyboard()
                 .press("Escape");

        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SectionWalkingSkeletonUI.CONTROLS_ACTIONS_LABEL + "2")
                                                                        .setExact(true))
                 .click();
        this.page.locator("main .dropdown-menu.show")
                 .waitFor();
        this.report(violations, ROW_ITEMS, this.measure(Map.of(ROW_ITEMS, "main .dropdown-menu.show .dropdown-item"))
                                               .get(ROW_ITEMS));
        this.page.keyboard()
                 .press("Escape");

        if (this.page.viewportSize().width < 768)
        {
            this.report(violations, RECORD_LINK, this.measure(Map.of(RECORD_LINK, "main .react4j-table-record .react4j-inline-link"))
                                                     .get(RECORD_LINK));
        }
        return violations;
    }

    static final String         ROW_TOGGLE      = "row menu toggle (icon only)";
    static final String         PASSWORD_TOGGLE = "password toggle (icon only)";

    /** Every visible control with no text of its own, with its kind, width and height. */
    private static final String ICON_ONLY_JS    = """
            () => {
              const shown = e => { const r = e.getBoundingClientRect(); return r.width > 0 && r.height > 0 && getComputedStyle(e).visibility !== 'hidden'; };
              const round = v => Math.round(v * 100) / 100;
              return Array.from(document.querySelectorAll('main button, main a.btn, main [role=button], main .input-group-text')).filter(shown)
                .filter(e => { const copy = e.cloneNode(true); copy.querySelectorAll('.visually-hidden').forEach(hidden => hidden.remove());
                  return (copy.textContent || '').replace(/\\s+/g, '').length === 0; })
                .map(e => { const r = e.getBoundingClientRect();
                  const kind = e.classList.contains('dropdown-toggle') ? '%s' : e.classList.contains('input-group-text') ? '%s' : 'icon button';
                  return { kind: kind, width: round(r.width), height: round(r.height) }; });
            }
            """.formatted(ROW_TOGGLE, PASSWORD_TOGGLE);

    @SuppressWarnings("unchecked")
    private List<String> iconOnlyViolations()
    {
        List<String> violations = new ArrayList<>();
        List<Map<String, Object>> controls = (List<Map<String, Object>>) this.page.evaluate(ICON_ONLY_JS);
        for (String required : new String[] {ROW_TOGGLE, PASSWORD_TOGGLE})
        {
            if (controls.stream()
                        .noneMatch(control -> required.equals(control.get("kind"))))
            {
                violations.add("'" + required + "': no element of this kind is on the page");
            }
        }
        for (Map<String, Object> control : controls)
        {
            double width = ((Number) control.get("width")).doubleValue();
            double height = ((Number) control.get("height")).doubleValue();
            System.out.println("K9R2 icon-only " + this.expectedThemeSheet() + " " + this.page.viewportSize().width + " " + this.mode + ": '" + control.get("kind") + "' " + width + " x " + height);
            if (width < FLOOR - EPSILON)
            {
                violations.add("'" + control.get("kind") + "': " + width + "px wide is under " + FLOOR + "px");
            }
            if (height < FLOOR - EPSILON)
            {
                violations.add("'" + control.get("kind") + "': " + height + "px high is under " + FLOOR + "px");
            }
        }
        return violations;
    }

    private void report(List<String> violations, String kind, List<Number> heights)
    {
        if (heights == null || heights.isEmpty())
        {
            violations.add("'" + kind + "': no element of this kind is on the page");
            return;
        }
        double smallest = heights.stream()
                                 .mapToDouble(Number::doubleValue)
                                 .min()
                                 .orElse(0);
        System.out.println("K9R1 floor " + this.expectedThemeSheet() + " " + this.page.viewportSize().width + " " + this.mode + ": '" + kind + "' " + heights.size() + " x, smallest "
                           + smallest + "px");
        if (smallest < FLOOR - EPSILON)
        {
            violations.add("'" + kind + "': smallest height " + smallest + "px is under " + FLOOR + "px (heights " + heights + ")");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, List<Number>> measure(Map<String, String> spec)
    {
        return (Map<String, List<Number>>) this.page.evaluate(MEASURE_JS, spec);
    }

    private List<String> clickTargetViolations()
    {
        List<String> violations = new ArrayList<>();
        Locator targets = this.page.locator("main .form-check");
        int count = targets.count();
        if (count < 3)
        {
            violations.add("expected a checkbox, a switch and the acknowledgement box, found " + count);
        }
        for (int index = 0; index < count; index++)
        {
            Locator target = targets.nth(index);
            Locator label = target.locator("label.form-check-label");
            Locator input = target.locator("input");
            label.scrollIntoViewIfNeeded();
            double top = label.boundingBox().y;
            double left = label.boundingBox().x;
            for (double offset : new double[] {CLICK_NEAR_EDGE, FLOOR - CLICK_NEAR_EDGE})
            {
                boolean before = input.isChecked();
                this.page.mouse()
                         .click(left + 4, top + offset);
                boolean after = input.isChecked();
                if (before == after)
                {
                    violations.add("target " + (index + 1) + ": a click " + offset + "px below the top of the label does not toggle the control");
                }
                else
                {
                    this.page.mouse()
                             .click(left + 4, top + offset);
                }
            }
        }
        return violations;
    }

    private List<String> desktopCellViolations()
    {
        List<String> violations = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Map<String, Number>> cells = (List<Map<String, Number>>) this.page.evaluate("""
                () => Array.from(document.querySelectorAll('main table td')).filter(td => td.querySelector('.react4j-inline-link')).map(td => {
                  const link = td.querySelector('.react4j-inline-link'); const cs = getComputedStyle(td);
                  return { link: link.getBoundingClientRect().height, paddingTop: parseFloat(cs.paddingTop), paddingBottom: parseFloat(cs.paddingBottom) }; })
                """);
        if (cells.isEmpty())
        {
            violations.add("no table cell with a name link is on the page");
        }
        for (Map<String, Number> cell : cells)
        {
            if (cell.get("link")
                    .doubleValue() >= FLOOR - EPSILON)
            {
                violations.add("the link of a desktop table cell was padded out to " + cell.get("link") + "px");
            }
            if (cell.get("paddingTop")
                    .doubleValue() > 8
                || cell.get("paddingBottom")
                       .doubleValue() > 8)
            {
                violations.add("the cell padding is " + cell.get("paddingTop") + "/" + cell.get("paddingBottom") + "px, more than the compact table's");
            }
        }
        return violations;
    }

    // ---- plumbing

    private String mode;

    private interface Probe
    {
        List<String> violations();
    }

    private void checkEverywhere(int width, Probe probe)
    {
        List<String> violations = new ArrayList<>();
        List<String> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(this.extraColorModes());
        for (String colorMode : modes)
        {
            this.openAt(width);
            this.mode = colorMode == null ? "served" : colorMode;
            if (colorMode != null)
            {
                this.page.evaluate("mode => document.documentElement.setAttribute('data-bs-theme', mode)", colorMode);
            }
            violations.addAll(probe.violations()
                                   .stream()
                                   .map(violation -> "[" + this.expectedThemeSheet() + ", mode " + this.mode + ", width " + width + "] " + violation)
                                   .toList());
        }
        assertEquals(List.of(), violations);
    }

    private void openAt(int width)
    {
        this.mode = "served";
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
