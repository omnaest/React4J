package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.SectionWalkingSkeletonUI;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.ReducedMotion;

/**
 * Plan-372 K4 (card 52b31e80), the sheet and behaviour guard of {@code Form.withButtonRow()} and {@code InputFormElement.withVisibilityToggle()} in a real
 * browser, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through the attribute {@code data-bs-theme}, see {@link #extraColorModes()}). The
 * fixture is the sign-in page of {@link SectionWalkingSkeletonUI} under {@value SectionWalkingSkeletonUI#BUTTON_ROW_PROFILE}: two password inputs with a toggle
 * and a button row of "Cancel" then "Sign in".
 * <ul>
 * <li>At 1280 the two buttons are side by side, in declaration order, at their natural width, the last one flush with the right edge of the input above;
 * at 400 they are stacked, each as wide as that input.</li>
 * <li>The toggle switches the input type, flips {@code aria-pressed} and its accessible name, keeps the focus on itself, keeps the typed value and sends nothing
 * to the server; two toggles are distinct and each {@code aria-controls} resolves to its own input.</li>
 * <li>A validation message of the input is still shown, as the last child of the input group, and the toggle still works with it on screen.</li>
 * <li>The toggle's glyph contrasts at least {@value #MIN_NON_TEXT_CONTRAST}:1 with its surface (WCAG 1.4.11).</li>
 * </ul>
 * Every limb has a negative control in this class (testing P13): the geometry probe, run with the row forced to the other layout, must report the violation.
 */
abstract class FormButtonRowChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH         = 1280;
    static final int            PHONE_WIDTH           = 400;
    static final int            VIEWPORT_HEIGHT       = 900;
    static final double         MIN_NON_TEXT_CONTRAST = 3.0;

    private static final double TOLERANCE             = 1.0;
    private static final double MIN_BUTTON_GAP        = 4.0;

    private static final String NO_MOTION_STYLE       = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                        + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    private static final String SETTLED_JS            = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";

    /** Forces the button row to stack at every width (the layout of a phone), and to one line at every width, for the negative controls. */
    private static final String FORCE_STACKED_STYLE   = ".react4j-form-buttons { display: grid !important; }";
    private static final String FORCE_ONE_LINE_STYLE  = ".react4j-form-buttons { display: flex !important; justify-content: flex-end !important; }"
                                                        + " .react4j-form-buttons > * { width: auto !important; }";

    /**
     * The boxes the layout checks need: the two buttons of the row, and the input group of the LAST password input (the row above the buttons)
     */
    private static final String BOXES_JS              = """
            () => {
              const rect = e => { const r = e.getBoundingClientRect(); return { left: r.left, right: r.right, top: r.top, bottom: r.bottom, width: r.width, height: r.height }; };
              const buttons = Array.from(document.querySelectorAll('main .react4j-form-buttons button')).map(rect);
              const groups = document.querySelectorAll('main form .input-group');
              const input = groups.length > 0 ? rect(groups[groups.length - 1]) : null;
              const row = document.querySelector('main .react4j-form-buttons');
              return { buttons: buttons, input: input, rowCount: document.querySelectorAll('main .react4j-form-buttons').length,
                rowDisplay: row ? getComputedStyle(row).display : null, scrollWidth: document.documentElement.scrollWidth, clientWidth: document.documentElement.clientWidth }; }
            """;

    private static final String GLYPH_CONTRAST_JS     = """
            (toggle) => {
              const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
              const rgba = c => { ctx.clearRect(0, 0, 1, 1); ctx.fillStyle = '#000'; ctx.fillStyle = c; ctx.fillRect(0, 0, 1, 1);
                const d = ctx.getImageData(0, 0, 1, 1).data; return [d[0], d[1], d[2], d[3] / 255]; };
              const effective = el => { const layers = []; for (let e = el; e; e = e.parentElement) { const c = rgba(getComputedStyle(e).backgroundColor);
                if (c[3] > 0) { layers.push(c); if (c[3] >= 0.999) { break; } } }
                let base = [255, 255, 255]; layers.reverse().forEach(c => { base = base.map((v, i) => v * (1 - c[3]) + c[i] * c[3]); }); return base; };
              const lum = c => { const f = v => { v = v / 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };
                return 0.2126 * f(c[0]) + 0.7152 * f(c[1]) + 0.0722 * f(c[2]); };
              const over = (c, bg) => [0, 1, 2].map(i => bg[i] * (1 - c[3]) + c[i] * c[3]);
              const contrast = (a, b) => { const l1 = lum(a); const l2 = lum(b); return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05); };
              const surface = effective(toggle);
              const glyph = rgba(getComputedStyle(toggle).color);
              return { contrast: contrast(over(glyph, surface), surface), glyph: glyph.map(Math.round), surface: surface.map(Math.round) }; }
            """;

    /**
     * The top border of the toggle and of the control its {@code aria-controls} names, as RGBA through a 1px canvas (so that Tabler's {@code oklch()} and
     * {@code color-mix()} results compare as the sRGB the screen shows), and their widths
     */
    private static final String BORDER_JS             = """
            (toggle) => {
              const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
              const rgba = c => { ctx.clearRect(0, 0, 1, 1); ctx.fillStyle = '#000'; ctx.fillStyle = c; ctx.fillRect(0, 0, 1, 1);
                const d = ctx.getImageData(0, 0, 1, 1).data; return [d[0], d[1], d[2], d[3] / 255]; };
              const input = document.getElementById(toggle.getAttribute('aria-controls'));
              const t = getComputedStyle(toggle); const i = getComputedStyle(input);
              return { toggle: rgba(t.borderTopColor), input: rgba(i.borderTopColor), toggleWidth: parseFloat(t.borderTopWidth), inputWidth: parseFloat(i.borderTopWidth) }; }
            """;

    protected abstract String expectedThemeSheet();

    /**
     * Colour modes to check besides the one the page is served in, each applied as {@code data-bs-theme} on the root element (stock Bootstrap has no colour mode
     * of its own, but its 5.3 sheet has the dark variables).
     */
    protected List<String> extraColorModes()
    {
        return List.of();
    }

    // ---- freshness

    @Test
    public void testTheServedBundleHoldsTheButtonRowAndTheToggle()
    {
        String indexHtml = this.fetchServedIndexHtml();
        assertTrue(indexHtml.contains("/css/theme/" + this.expectedThemeSheet() + "?"), "freshness: the served page must link " + this.expectedThemeSheet());
        Matcher bundle = Pattern.compile("src=\"(/static/js/main\\.[0-9a-f]+\\.js)\"")
                                .matcher(indexHtml);
        assertTrue(bundle.find(), "the served page references no main bundle: " + indexHtml);
        String script = this.page.request()
                                 .get(this.baseUrl() + bundle.group(1))
                                 .text();
        for (String token : List.of("react4j-form-buttons d-grid gap-2 d-md-flex justify-content-md-end", "react4j-visibility-toggle", "input-group has-validation"))
        {
            assertTrue(script.contains(token), "freshness: the served bundle " + bundle.group(1) + " lacks '" + token + "', a stale bundle was served");
        }
    }

    // ---- the button row

    @Test
    public void testTheButtonsAreSideBySideRightAlignedAndNaturalAtDesktopWidth()
    {
        this.checkEverywhere(DESKTOP_WIDTH, boxes -> desktopViolations(boxes));
    }

    @Test
    public void testTheButtonsAreStackedAndFullWidthAtPhoneWidth()
    {
        this.checkEverywhere(PHONE_WIDTH, boxes -> phoneViolations(boxes));
    }

    @Test
    public void testTheButtonsKeepTheirDeclarationOrderAndTheRowIsOneBlockAfterTheInputs()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(List.of(SectionWalkingSkeletonUI.BUTTON_ROW_CANCEL, SectionWalkingSkeletonUI.BUTTON_ROW_SUBMIT), this.page.locator("main .react4j-form-buttons button")
                                                                                                                               .allInnerTexts());
        assertEquals(1, this.page.locator("main .react4j-form-buttons")
                                 .count());
        assertEquals(List.of(), this.page.locator("main .react4j-form-buttons label")
                                         .allInnerTexts(),
                     "the buttons of a row carry no label of their own");
        assertEquals(1, this.page.locator("main h1")
                                 .count());
    }

    /**
     * Negative controls: the same probe, with the row forced to the other layout, reports the violation it exists to catch.
     */
    @Test
    public void testTheLayoutProbeReportsAStackedRowAtDesktopWidthAndASideBySideRowAtPhoneWidth()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(FORCE_STACKED_STYLE));
        List<String> desktop = desktopViolations(this.boxes());
        assertTrue(desktop.stream()
                          .anyMatch(violation -> violation.startsWith("buttons are not side by side")),
                   "a stacked row at 1280 must be reported: " + desktop);

        this.openAt(PHONE_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(FORCE_ONE_LINE_STYLE));
        List<String> phone = phoneViolations(this.boxes());
        assertTrue(phone.stream()
                        .anyMatch(violation -> violation.startsWith("buttons are not stacked")),
                   "a one-line row at 400 must be reported: " + phone);
    }

    // ---- the visibility toggle

    @Test
    public void testTwoTogglesAreDistinctAndEachAriaControlsResolvesToItsOwnPasswordInput()
    {
        this.openAt(DESKTOP_WIDTH);

        Locator toggles = this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Show password")
                                                                                          .setExact(true));
        assertEquals(2, toggles.count(), "one toggle per password input");
        List<String> controls = new ArrayList<>();
        for (int index = 0; index < 2; index++)
        {
            String id = toggles.nth(index)
                               .getAttribute("aria-controls");
            assertNotNull(id);
            controls.add(id);
            Locator target = this.page.locator("[id='" + id + "']");
            assertEquals(1, target.count(), "aria-controls '" + id + "' must resolve to exactly one element");
            assertEquals("input", target.evaluate("e => e.tagName.toLowerCase()"));
            assertEquals("password", target.getAttribute("type"));
        }
        assertEquals(2, controls.stream()
                                .distinct()
                                .count(),
                     "the two toggles control two distinct inputs: " + controls);
        assertEquals(List.of(), DomIdProbe.duplicateIdsInMain(this.page));
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page));
    }

    @Test
    public void testTheToggleSwitchesTheTypeFlipsPressedAndNameKeepsFocusAndValueAndSendsNothing()
    {
        for (String mode : this.colorModes())
        {
            this.openAt(DESKTOP_WIDTH);
            this.applyColorMode(mode);
            AtomicInteger eventRequests = new AtomicInteger();
            this.page.onRequest(request ->
            {
                if (request.url()
                           .contains("/ui/event"))
                {
                    eventRequests.incrementAndGet();
                }
            });
            Locator first = this.page.getByLabel(SectionWalkingSkeletonUI.PASSWORD_LABEL, new Page.GetByLabelOptions().setExact(true));
            Locator second = this.page.getByLabel(SectionWalkingSkeletonUI.CONFIRMATION_LABEL, new Page.GetByLabelOptions().setExact(true));
            first.fill("correct horse");
            second.fill("battery staple");
            Locator toggle = this.page.locator("[aria-controls='" + first.getAttribute("id") + "']");
            assertEquals("false", toggle.getAttribute("aria-pressed"));

            toggle.click();

            assertEquals("text", first.getAttribute("type"), "mode " + mode);
            assertEquals("password", second.getAttribute("type"), "the other input is not affected");
            assertEquals("true", toggle.getAttribute("aria-pressed"));
            assertEquals("Hide password", toggle.getAttribute("aria-label"));
            assertEquals(Boolean.TRUE, toggle.evaluate("e => e === document.activeElement"), "the focus stays on the toggle");
            assertEquals("correct horse", first.inputValue(), "the typed value is untouched");
            assertEquals("battery staple", second.inputValue());

            toggle.click();

            assertEquals("password", first.getAttribute("type"));
            assertEquals("false", toggle.getAttribute("aria-pressed"));
            assertEquals("Show password", toggle.getAttribute("aria-label"));
            assertEquals(0, eventRequests.get(), "the toggle never reaches the server");
        }
    }

    @Test
    public void testAValidationMessageIsTheLastChildOfTheGroupAndTheToggleStillWorksWithItOnScreen()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SectionWalkingSkeletonUI.BUTTON_ROW_SUBMIT)
                                                                        .setExact(true))
                 .click();

        Locator feedback = this.page.locator("main .input-group.has-validation .invalid-feedback");
        feedback.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        assertTrue(feedback.isVisible(), "the validation message is visible");
        assertEquals(SectionWalkingSkeletonUI.BUTTON_ROW_INVALID_TEXT, feedback.innerText());
        assertEquals(Boolean.TRUE, feedback.evaluate("e => e === e.parentElement.lastElementChild"), "the feedback is the last child of its group");
        Locator toggle = this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Show password")
                                                                                         .setExact(true))
                                  .first();
        toggle.click();
        assertEquals("text", this.page.getByLabel(SectionWalkingSkeletonUI.PASSWORD_LABEL, new Page.GetByLabelOptions().setExact(true))
                                      .getAttribute("type"));
        assertTrue(feedback.isVisible(), "the message stays while the password is shown");
    }

    @Test
    public void testTheToggleGlyphContrastsWithItsSurfaceInEveryColourMode()
    {
        for (String mode : this.colorModes())
        {
            this.openAt(DESKTOP_WIDTH);
            this.applyColorMode(mode);

            @SuppressWarnings("unchecked")
            Map<String, Object> measured = (Map<String, Object>) this.page.locator("main button[aria-controls]")
                                                                          .first()
                                                                          .evaluate(GLYPH_CONTRAST_JS);

            assertTrue(((Number) measured.get("contrast")).doubleValue() >= MIN_NON_TEXT_CONTRAST,
                       "the toggle glyph needs " + MIN_NON_TEXT_CONTRAST + ":1 with its surface in mode " + mode + ", measured " + measured);
        }
    }

    /**
     * Plan-372 K4 review observation (carried by e71534a5): on MODERN the toggle's {@code btn-outline-secondary} border was clearly darker than the pale
     * {@code form-control} border beside it. The toggle now takes the input's border colour on every preset, light and dark.
     */
    @Test
    public void testTheToggleBorderIsTheSameColourAndWidthAsTheBorderOfTheInputBesideIt()
    {
        for (String mode : this.colorModes())
        {
            this.openAt(DESKTOP_WIDTH);
            this.applyColorMode(mode);

            List<String> violations = this.borderViolations();

            assertEquals(List.of(), violations, "mode " + mode);
        }
    }

    /**
     * Negative control (testing P13): the probe, with the toggle given a darker border, reports it
     */
    @Test
    public void testTheBorderProbeReportsAToggleWhoseBorderDiffersFromTheInput()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-visibility-toggle { border-color: rgb(10, 10, 10) !important; }"));

        List<String> violations = this.borderViolations();

        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.startsWith("the toggle border colour")),
                   "a darker toggle border must be reported: " + violations);
    }

    /**
     * The toggle keeps a visible focus indicator when it is reached by the keyboard (WCAG 2.4.7), in every colour mode
     */
    @Test
    public void testTheToggleShowsAFocusRingWhenReachedByTheKeyboard()
    {
        for (String mode : this.colorModes())
        {
            this.openAt(DESKTOP_WIDTH);
            this.applyColorMode(mode);

            assertEquals(Boolean.TRUE, this.focusRingOfTheKeyboardFocusedToggle(), "mode " + mode + ": the toggle needs a focus ring when focused by the keyboard");
        }
    }

    @Test
    public void testTheFocusRingProbeReportsAToggleWithoutOne()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(".react4j-visibility-toggle:focus-visible { box-shadow: none !important; outline: none !important; }"));

        assertEquals(Boolean.FALSE, this.focusRingOfTheKeyboardFocusedToggle(), "a toggle without a ring must be reported");
    }

    private Boolean focusRingOfTheKeyboardFocusedToggle()
    {
        Locator first = this.page.getByLabel(SectionWalkingSkeletonUI.PASSWORD_LABEL, new Page.GetByLabelOptions().setExact(true));
        first.focus();
        this.page.keyboard()
                 .press("Tab");
        Locator toggle = this.page.locator("[aria-controls='" + first.getAttribute("id") + "']");
        assertEquals(Boolean.TRUE, toggle.evaluate("e => e === document.activeElement"), "Tab from the input reaches its toggle");
        return (Boolean) toggle.evaluate("e => { const s = getComputedStyle(e); return (s.boxShadow !== 'none' && s.boxShadow !== '') || (s.outlineStyle !== 'none' && parseFloat(s.outlineWidth) > 0); }");
    }

    @SuppressWarnings("unchecked")
    private List<String> borderViolations()
    {
        Map<String, Object> measured = (Map<String, Object>) this.page.locator("main button[aria-controls]")
                                                                      .first()
                                                                      .evaluate(BORDER_JS);
        List<String> violations = new ArrayList<>();
        List<Number> toggleColour = (List<Number>) measured.get("toggle");
        List<Number> inputColour = (List<Number>) measured.get("input");
        for (int channel = 0; channel < 4; channel++)
        {
            if (Math.abs(toggleColour.get(channel)
                                     .doubleValue()
                         - inputColour.get(channel)
                                      .doubleValue()) > (channel == 3 ? 0.01 : 1.0))
            {
                violations.add("the toggle border colour " + toggleColour + " differs from the input border colour " + inputColour);
                break;
            }
        }
        if (Math.abs(((Number) measured.get("toggleWidth")).doubleValue() - ((Number) measured.get("inputWidth")).doubleValue()) > 0.01)
        {
            violations.add("the toggle border width " + measured.get("toggleWidth") + " differs from the input border width " + measured.get("inputWidth"));
        }
        if (((Number) inputColour.get(3)).doubleValue() < 0.05)
        {
            violations.add("the input border is invisible, so the comparison would prove nothing: " + inputColour);
        }
        return violations;
    }

    // ---- the probes

    static List<String> desktopViolations(Map<String, Object> boxes)
    {
        List<String> violations = new ArrayList<>();
        List<Map<String, Object>> buttons = buttonsOf(boxes);
        if (buttons.size() != 2)
        {
            return List.of("expected two buttons in the row, found " + buttons.size() + ": " + boxes);
        }
        Map<String, Object> first = buttons.get(0);
        Map<String, Object> second = buttons.get(1);
        Map<String, Object> input = inputOf(boxes);
        if (Math.abs(number(first, "top") - number(second, "top")) > TOLERANCE)
        {
            violations.add("buttons are not side by side: tops " + number(first, "top") + " and " + number(second, "top"));
        }
        if (number(second, "left") - number(first, "right") < MIN_BUTTON_GAP)
        {
            violations.add("the buttons are closer than " + MIN_BUTTON_GAP + "px or in the wrong order: first right " + number(first, "right") + ", second left " + number(second, "left"));
        }
        if (Math.abs(number(second, "right") - number(input, "right")) > TOLERANCE)
        {
            violations.add("the last button is not right-aligned with the input above: button right " + number(second, "right") + ", input right " + number(input, "right"));
        }
        if (number(first, "width") > 0.6 * number(input, "width") || number(second, "width") > 0.6 * number(input, "width"))
        {
            violations.add("a button is not at its natural width: widths " + number(first, "width") + " and " + number(second, "width") + " against an input of "
                           + number(input, "width"));
        }
        return violations;
    }

    static List<String> phoneViolations(Map<String, Object> boxes)
    {
        List<String> violations = new ArrayList<>();
        List<Map<String, Object>> buttons = buttonsOf(boxes);
        if (buttons.size() != 2)
        {
            return List.of("expected two buttons in the row, found " + buttons.size() + ": " + boxes);
        }
        Map<String, Object> first = buttons.get(0);
        Map<String, Object> second = buttons.get(1);
        Map<String, Object> input = inputOf(boxes);
        if (number(second, "top") - number(first, "bottom") < MIN_BUTTON_GAP)
        {
            violations.add("buttons are not stacked with a gap: first bottom " + number(first, "bottom") + ", second top " + number(second, "top"));
        }
        for (Map<String, Object> button : buttons)
        {
            if (Math.abs(number(button, "width") - number(input, "width")) > TOLERANCE || Math.abs(number(button, "left") - number(input, "left")) > TOLERANCE)
            {
                violations.add("a button is not the full width of the input above: button " + button + ", input " + input);
            }
        }
        if (number(boxes, "scrollWidth") > number(boxes, "clientWidth") + TOLERANCE)
        {
            violations.add("the page scrolls sideways: " + boxes);
        }
        return violations;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> buttonsOf(Map<String, Object> boxes)
    {
        return (List<Map<String, Object>>) boxes.get("buttons");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> inputOf(Map<String, Object> boxes)
    {
        return (Map<String, Object>) boxes.get("input");
    }

    private static double number(Map<String, Object> map, String key)
    {
        return ((Number) map.get(key)).doubleValue();
    }

    // ---- plumbing

    private interface Probe
    {
        List<String> violations(Map<String, Object> boxes);
    }

    private void checkEverywhere(int width, Probe probe)
    {
        List<String> violations = new ArrayList<>();
        for (String mode : this.colorModes())
        {
            this.openAt(width);
            this.applyColorMode(mode);
            violations.addAll(probe.violations(this.boxes())
                                   .stream()
                                   .map(violation -> "[mode " + mode + ", width " + width + "] " + violation)
                                   .toList());
        }
        assertEquals(List.of(), violations);
    }

    /** The served colour mode (null) and each extra one. */
    private List<String> colorModes()
    {
        List<String> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(this.extraColorModes());
        return modes;
    }

    private void applyColorMode(String mode)
    {
        if (mode != null)
        {
            this.page.evaluate("mode => document.documentElement.setAttribute('data-bs-theme', mode)", mode);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> boxes()
    {
        return (Map<String, Object>) this.page.evaluate(BOXES_JS);
    }

    private void openAt(int width)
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
