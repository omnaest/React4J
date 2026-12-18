package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.omnaest.react4j.component.section.lint.SectionStructureLint;
import org.omnaest.react4j.template.LoginSetupTemplate;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ScreenshotAnimations;
import com.microsoft.playwright.options.ScreenshotCaret;

/**
 * Plan-372 D1, acceptance criteria 2, 4 and 5: the {@code login-setup} screen template ({@link LoginSetupTemplate}) as served by the template gallery
 * under {@code react4j.template=login-setup}, in a real browser, as the user sees it. The subclass supplies the Spring context (profile
 * {@code templates}, the property, a colour mode and a preset); each of them runs these checks.
 * <ul>
 * <li>Freshness first (testing P12): the served stylesheet and the served script bundle must hold the page contract ({@link PageLayoutProbe}).</li>
 * <li>The landmarks: exactly one {@code main}, holding the page, and exactly one {@code h1}, the title.</li>
 * <li>Accessible names: each declared label resolves to exactly one visible input through {@code getByLabel}, and no visible input is left without a
 * label.</li>
 * <li>Box arithmetic on {@code getBoundingClientRect}, never a screenshot comparison: the same page-layout probes as the walking skeleton
 * ({@link PageLayoutProbe}) and the same form probe ({@link FormGeometryProbe}).</li>
 * <li>Permanent negative controls (testing P13): the probes, run with the page rules or the spacing rules switched off, must report the violations.</li>
 * </ul>
 * The screenshots are written to {@code docs/templates/login-setup} of the React4J repository (outside {@code target}), after the checks passed.
 */
abstract class LoginSetupTemplateChecks extends ThemeBrowserSupport
{
    static final int            DESKTOP_WIDTH              = 1280;
    static final int            PHONE_WIDTH                = 400;
    static final int            VIEWPORT_HEIGHT            = 900;

    private static final double MIN_ROW_GAP                = 12.0;
    private static final double BUTTON_ALIGNMENT_TOLERANCE = 1.0;
    private static final double EPSILON                    = 0.01;

    private static final String NO_MOTION_STYLE            = "*, *::before, *::after { animation: none !important; transition: none !important;"
                                                             + " caret-color: transparent !important; scroll-behavior: auto !important; }";
    /**
     * Since plan-372 K4 the form sits in a Section card, whose own padding keeps the form off the window edge; the negative control for the page rules switches
     * it off too, so that the probe is shown able to report the edge.
     */
    private static final String SECTION_PADDING_OFF        = " .react4j-section-body { padding: 0 !important; }";
    private static final String SETTLED_JS                 = "document.querySelector('.App')?.getAttribute('data-inflight-count') === '0'";
    private static final Path   SCREENSHOT_DIRECTORY       = Paths.get("..", "..", "..", "docs", "templates", "login-setup");
    private static final Path   AXE_SCRIPT                 = Paths.get("..", "..", "react4j-core-ui", "src", "main", "react", "node_modules", "axe-core", "axe.min.js");

    /**
     * Evaluated on a visible input: how the browser itself names it, through its label elements or its aria-label
     */
    private static final String ACCESSIBLE_NAME_JS         = "input => ({ labels: Array.from(input.labels || []).map(l => l.textContent.trim()),"
                                                             + " ariaLabel: input.getAttribute('aria-label') })";

    /**
     * Evaluated on an input: every id token of its aria-describedby with the tag and the trimmed text of the element getElementById resolves it to
     * (null where it resolves to nothing)
     */
    private static final String DESCRIBED_BY_JS            = "input => (input.getAttribute('aria-describedby') || '').split(/\\s+/).filter(id => id.length > 0)"
                                                             + ".map(id => { const e = document.getElementById(id);"
                                                             + " return { id: id, tag: e ? e.tagName.toLowerCase() : null, text: e ? e.textContent.trim() : null }; })";

    /**
     * The name of the stylesheet link the served head must carry for this preset
     */
    protected abstract String expectedThemeSheet();

    /**
     * The expected {@code data-bs-theme} of the page
     */
    protected abstract String expectedColorMode();

    /**
     * The file name of the desktop screenshot below {@code docs/templates/login-setup}
     */
    protected abstract String desktopScreenshotName();

    /**
     * The file name of the phone screenshot, or {@code null} when this class writes none
     */
    protected String phoneScreenshotName()
    {
        return null;
    }

    @Test
    public void testTheServedStylesheetAndScriptBundleHoldThePageContract()
    {
        PageLayoutProbe.assertServedAssetsHoldThePageContract(this.page, this.baseUrl(), this.fetchServedIndexHtml(), this.expectedThemeSheet());
    }

    @Test
    public void testExactlyOneMainHoldsTheTemplatePageAndExactlyOneH1IsItsTitle()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(1, this.page.locator("main")
                                 .count(),
                     "exactly one main landmark");
        assertEquals(1, this.page.locator("main .react4j-page")
                                 .count(),
                     "the template's page is inside the main landmark");
        assertEquals(1, this.page.locator("h1")
                                 .count(),
                     "exactly one h1");
        assertEquals(LoginSetupTemplate.TITLE, this.page.locator("h1")
                                                        .innerText());
        assertEquals(1, this.page.locator("main .react4j-page h1.react4j-page-title")
                                 .count(),
                     "the h1 is the page title inside the page");
        assertEquals(LoginSetupTemplate.SUBTITLE, this.page.locator("main .react4j-page .react4j-page-subtitle")
                                                           .innerText());
    }

    @Test
    public void testEveryVisibleInputHasAnAccessibleNameAndEachLabelResolvesToExactlyOneInput()
    {
        this.openAt(DESKTOP_WIDTH);

        for (String label : List.of(LoginSetupTemplate.PASSWORD_LABEL, LoginSetupTemplate.CONFIRMATION_LABEL))
        {
            Locator byLabel = this.page.getByLabel(label, new Page.GetByLabelOptions().setExact(true));
            assertEquals(1, byLabel.count(), "getByLabel('" + label + "') must resolve exactly one element");
            assertTrue(byLabel.isVisible(), "the input labelled '" + label + "' is visible");
            assertEquals("password", byLabel.getAttribute("type"), "the input labelled '" + label + "' is a password input");
        }

        Locator visibleInputs = this.page.locator("main input:visible");
        assertEquals(3, visibleInputs.count(), "the template shows exactly its two inputs and the acknowledgement checkbox");
        for (int index = 0; index < visibleInputs.count(); index++)
        {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> name = (java.util.Map<String, Object>) visibleInputs.nth(index)
                                                                                              .evaluate(ACCESSIBLE_NAME_JS);
            boolean named = !((List<?>) name.get("labels")).isEmpty() || name.get("ariaLabel") != null;
            assertTrue(named, "visible input " + index + " has no label element and no aria-label: " + name);
        }
    }

    /**
     * The help text is visible and sits in the row of the first input, not of the confirmation. That it is also the input's accessible description is
     * asserted by {@link #testTheHelpTextIsTheAccessibleDescriptionOfTheFirstInputAndNotItsLabel()}.
     */
    @Test
    public void testTheHelpTextIsShownInTheRowOfTheFirstInputOnly()
    {
        this.openAt(DESKTOP_WIDTH);

        Locator row = this.page.locator(".react4j-page-content fieldset > div", new Page.LocatorOptions().setHasText(LoginSetupTemplate.HELP_TEXT));
        assertEquals(1, row.count(), "exactly one form row carries the help text");
        assertTrue(row.getByText(LoginSetupTemplate.HELP_TEXT, new Locator.GetByTextOptions().setExact(true))
                      .isVisible(),
                   "the help text is visible");
        assertEquals(1, row.getByLabel(LoginSetupTemplate.PASSWORD_LABEL, new Locator.GetByLabelOptions().setExact(true))
                           .count(),
                     "the row of the help text holds the master password input");
        assertEquals(0, row.getByLabel(LoginSetupTemplate.CONFIRMATION_LABEL, new Locator.GetByLabelOptions().setExact(true))
                           .count(),
                     "the row of the help text does not hold the confirmation");
    }

    /**
     * Plan-372 R2-X/R2-Y, defect 9d67d0df, the browser seam: the first input's aria-describedby must resolve to the element that holds the help text, and
     * to no label. Until R2-X the client gave a form row's label element and its description element the same id ({@code <id>_description}), so the
     * reference resolved to the label and the help text set with {@code withDescription} was never an accessible description. The red-first proof of the
     * fix is the jest test {@code FormRowIds.test.tsx}; the negative control below shows that this browser check can fail.
     */
    @Test
    public void testTheHelpTextIsTheAccessibleDescriptionOfTheFirstInputAndNotItsLabel()
    {
        this.openAt(DESKTOP_WIDTH);

        Locator input = this.page.getByLabel(LoginSetupTemplate.PASSWORD_LABEL, new Page.GetByLabelOptions().setExact(true));
        assertEquals(List.of(), this.describedByViolations(input, LoginSetupTemplate.HELP_TEXT));
        assertEquals(List.of(), this.duplicateIdsInMain(), "no id may occur twice in the template's page");
    }

    /**
     * Plan-372 K9 fix round 3: the confirmation field carries a hint too ({@link LoginSetupTemplate#CONFIRMATION_HELP_TEXT}): visible, in the row of the
     * confirmation and not of the first input, its accessible description, and on one line at 1280px.
     */
    @Test
    public void testTheConfirmationFieldHasAVisibleOneLineHintThatIsItsAccessibleDescription()
    {
        this.openAt(DESKTOP_WIDTH);

        Locator input = this.page.getByLabel(LoginSetupTemplate.CONFIRMATION_LABEL, new Page.GetByLabelOptions().setExact(true));
        assertEquals(List.of(), this.describedByViolations(input, LoginSetupTemplate.CONFIRMATION_HELP_TEXT));
        Locator row = this.page.locator(".react4j-page-content fieldset > div", new Page.LocatorOptions().setHasText(LoginSetupTemplate.CONFIRMATION_HELP_TEXT));
        assertEquals(1, row.count(), "exactly one form row carries the confirmation hint");
        Locator hint = row.getByText(LoginSetupTemplate.CONFIRMATION_HELP_TEXT, new Locator.GetByTextOptions().setExact(true));
        assertTrue(hint.isVisible(), "the confirmation hint is visible");
        assertEquals(1, row.getByLabel(LoginSetupTemplate.CONFIRMATION_LABEL, new Locator.GetByLabelOptions().setExact(true))
                           .count(),
                     "the row of the confirmation hint holds the confirmation input");
        assertEquals(0, row.getByLabel(LoginSetupTemplate.PASSWORD_LABEL, new Locator.GetByLabelOptions().setExact(true))
                           .count(),
                     "the row of the confirmation hint does not hold the first input");
        double lines = ((Number) hint.evaluate("el => el.getBoundingClientRect().height / parseFloat(getComputedStyle(el).lineHeight)")).doubleValue();
        assertTrue(lines < 1.5, "the hint fits on one line at 1280px, it is " + lines + " lines high");
    }

    /**
     * Plan-372 K9 fix round 3: the warning gives the reason the password cannot be recovered (the vault is encrypted with it alone, no reset, no recovery key)
     * and then what to do, after its bold lead sentence. All nine judge votes of the round 2 trial went to the screen that gave the reason.
     */
    @Test
    public void testTheWarningGivesTheReasonAfterItsLeadAndThenWhatToDo()
    {
        this.openAt(DESKTOP_WIDTH);

        String warning = this.page.locator("main [data-role='warning']")
                                  .innerText();

        assertEquals(List.of(), warningCopyViolations(warning));
        assertTrue(warning.startsWith(LoginSetupTemplate.WARNING_LEAD), "the lead sentence opens the warning: " + warning);
    }

    /**
     * Negative control for {@link #testTheWarningGivesTheReasonAfterItsLeadAndThenWhatToDo()} and the pure function it uses: the copy the template had before
     * (a consequence, no reason) and a copy that gives the action before the reason are reported, a copy in the right order is not.
     */
    @Test
    public void testTheWarningCopyCheckReportsACopyWithoutAReasonAndACopyInTheWrongOrder()
    {
        String old = LoginSetupTemplate.WARNING_LEAD + " Without it nobody, including you, can open your vault. Store it somewhere safe before you continue.";
        String wrongOrder = LoginSetupTemplate.WARNING_LEAD + " Write it down and keep it somewhere safe. Your vault is encrypted with this password alone: there is no reset and no recovery key.";
        String right = LoginSetupTemplate.WARNING_LEAD
                       + " Your vault is encrypted with this password alone: there is no reset and no recovery key. Write it down and keep it somewhere safe before you continue.";

        assertFalse(warningCopyViolations(old)
                                              .isEmpty(),
                    "a consequence without its reason is reported");
        assertFalse(warningCopyViolations(wrongOrder)
                                                     .isEmpty(),
                    "an action before the reason is reported");
        assertEquals(List.of(), warningCopyViolations(right));
    }

    /**
     * The reason ("encrypted with this password alone", "no reset", "no recovery key") must be there and come before what to do ("Write it down").
     */
    static List<String> warningCopyViolations(String warning)
    {
        List<String> violations = new java.util.ArrayList<>();
        int reason = warning.indexOf("encrypted with this password alone");
        int noReset = warning.indexOf("no reset");
        int noKey = warning.indexOf("no recovery key");
        int action = warning.indexOf("Write it down");
        if (reason < 0 || noReset < 0 || noKey < 0)
        {
            violations.add("the warning does not say why the password cannot be recovered (encrypted with it alone, no reset, no recovery key): " + warning);
        }
        if (action < 0)
        {
            violations.add("the warning does not say what to do (write it down): " + warning);
        }
        if (reason >= 0 && action >= 0 && action < reason)
        {
            violations.add("the warning gives what to do before the reason: " + warning);
        }
        return violations;
    }

    /**
     * Plan-372 R3-Y, defect f2886dcc: every aria-describedby token inside the page's main landmark resolves to an element that has text, so the submit
     * button does not promise a description that is never made. The client used to write {@code null_description} into the button's aria-describedby and
     * emit an empty element for it. Written against the jar that still has the defect, so it is red until R3-X; {@code ShowcaseAccessibilityIT} holds the
     * synthetic documents that show the probe reports both kinds of violation.
     */
    @Test
    public void testEveryAriaDescribedByTokenOfTheTemplateResolvesToAnElementWithText()
    {
        this.openAt(DESKTOP_WIDTH);

        assertTrue(this.page.locator("main [aria-describedby]")
                            .count() > 0,
                   "the template holds elements that reference a description, so the check has a subject");
        assertEquals(List.of(), DomIdProbe.describedByViolationsInMain(this.page), "every description the template promises must exist and say something");
        assertEquals(List.of(), DomIdProbe.idReferenceViolationsInMain(this.page), "every id reference of the template must name exactly one element");
    }

    /**
     * Negative control (testing P13) for the check above: with the label given the id of the description, which is exactly what the client did before
     * R2-X, the same check must report that aria-describedby resolves to a label and that the id is duplicated.
     */
    @Test
    public void testTheDescriptionCheckReportsAnInputWhoseDescribedByResolvesToItsLabel()
    {
        this.openAt(DESKTOP_WIDTH);
        Locator input = this.page.getByLabel(LoginSetupTemplate.PASSWORD_LABEL, new Page.GetByLabelOptions().setExact(true));
        String inputId = input.getAttribute("id");
        this.page.evaluate("id => { document.querySelector(\"label[for='\" + id + \"']\").id = id + '_description'; }", inputId);

        List<String> violations = this.describedByViolations(input, LoginSetupTemplate.HELP_TEXT);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.startsWith("aria-describedby resolves to a label")),
                   "a describedby that resolves to the label must be reported: " + violations);
        assertTrue(violations.stream()
                             .anyMatch(violation -> violation.startsWith("no id of aria-describedby resolves to the help text")),
                   "the missing help text must be reported: " + violations);
        assertEquals(List.of(inputId + "_description"), this.duplicateIdsInMain(), "the duplicated id must be reported");
    }

    /**
     * Plan-372 K4: the form sits in one level-1 Section (the card of an auth screen), its two password inputs each have a visibility toggle and its button
     * is in a button row.
     */
    @Test
    public void testTheFormIsInOneSectionHasTwoVisibilityTogglesAndItsButtonIsInAButtonRow()
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(1, this.page.locator("main .react4j-page-content section.card[data-level='1'] form")
                                 .count(),
                     "the form is inside one level-1 section");
        assertEquals(2, this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Show password")
                                                                                        .setExact(true))
                                 .count(),
                     "one show/hide toggle per password input");
        assertEquals(List.of(LoginSetupTemplate.SUBMIT_LABEL), this.page.locator("main .react4j-form-buttons button")
                                                                        .allInnerTexts());
    }

    /**
     * Plan-372 K7a1, the user's firm rule "irreversible actions get an acknowledgement": the form holds one checkbox with the visible label
     * {@link LoginSetupTemplate#ACKNOWLEDGEMENT_LABEL}, unticked at the start, between the confirmation and the button.
     */
    @Test
    public void testTheFormHoldsTheUntickedAcknowledgementCheckboxBetweenTheConfirmationAndTheButton()
    {
        this.openAt(DESKTOP_WIDTH);

        Locator checkbox = this.acknowledgement();
        assertEquals(1, checkbox.count(), "getByLabel('" + LoginSetupTemplate.ACKNOWLEDGEMENT_LABEL + "') must resolve exactly one element");
        assertTrue(checkbox.isVisible());
        assertEquals("checkbox", checkbox.getAttribute("type"));
        assertFalse(checkbox.isChecked(), "the acknowledgement starts unticked");
        double confirmationBottom = this.bottomOf(this.page.getByLabel(LoginSetupTemplate.CONFIRMATION_LABEL, new Page.GetByLabelOptions().setExact(true)));
        double checkboxTop = this.topOf(checkbox);
        double buttonTop = this.topOf(this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(LoginSetupTemplate.SUBMIT_LABEL)
                                                                                                      .setExact(true)));
        assertTrue(confirmationBottom <= checkboxTop && checkboxTop < buttonTop,
                   "order: confirmation (" + confirmationBottom + ") above the checkbox (" + checkboxTop + ") above the button (" + buttonTop + ")");
    }

    /**
     * Plan-372 section 39 (K9 fix round 1, F2), the gate: "Create vault" is disabled until the acknowledgement is ticked, enabled as soon as it is, and
     * disabled again when it is unticked, at both widths, and a click on the disabled button sends no event. Red first: without
     * {@code withDisabledUntilChecked} the button is enabled on the unticked page and the first assertion fails.
     */
    @Test
    public void testCreateVaultIsDisabledUntilTheAcknowledgementIsTickedAndEnabledOnTickAtBothWidths()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            List<String> events = AcknowledgementWire.recordEventBodies(this.page);
            Locator button = this.createVaultButton();

            assertTrue(button.isDisabled(), "unticked: the button is disabled (" + width + ")");
            assertTrue(button.evaluate("b => b.disabled")
                             .equals(Boolean.TRUE),
                       "the native disabled attribute is set (" + width + ")");
            button.click(new Locator.ClickOptions().setForce(true)
                                                   .setTimeout(2000));
            this.page.waitForFunction(SETTLED_JS);
            assertEquals(List.of(), events, "a click on the disabled button sends no event (" + width + ")");
            assertEquals(0, this.page.getByText(LoginSetupTemplate.ACKNOWLEDGEMENT_NEEDED, new Page.GetByTextOptions().setExact(true))
                                     .count(),
                         "the disabled button cannot even produce the refusal (" + width + ")");

            this.acknowledgement()
                .check();
            assertTrue(button.isEnabled(), "ticked: the button is enabled (" + width + ")");

            this.acknowledgement()
                .uncheck();
            assertTrue(button.isDisabled(), "unticked again: the button is disabled again (" + width + ")");
        }
    }

    /**
     * The second line of defence stays: the server's own check. A bypass cannot be made in the page (the client ignores a click on a disabled button), so the
     * event of a legitimate click is captured and replayed on the wire with the acknowledgement unticked. The server answers it with the message on the
     * checkbox and answers the legitimate one without it.
     */
    @Test
    public void testAnEventSentWithTheGateBypassedIsStillRefusedByTheServerWithAMessageOnTheCheckbox() throws Exception
    {
        this.openAt(DESKTOP_WIDTH);
        List<String> events = AcknowledgementWire.recordEventBodies(this.page);
        this.acknowledgement()
            .check();
        this.page.waitForFunction(SETTLED_JS);
        events.clear();
        this.clickCreateVault();
        this.page.waitForFunction(SETTLED_JS);
        assertEquals(1, events.size(), "the legitimate click sent one event: " + events);

        AcknowledgementWire.Unticked bypass = AcknowledgementWire.untick(events.get(0), LoginSetupTemplate.ACKNOWLEDGED_FIELD);
        assertTrue(bypass.changed > 0, "the captured event carries the acknowledgement, so it can be replayed unticked: " + events.get(0));

        String confirmation = AcknowledgementWire.replay(this.page, this.baseUrl(), events.get(0));
        assertFalse(confirmation.contains(LoginSetupTemplate.ACKNOWLEDGEMENT_NEEDED), "the legitimate event is not refused: " + confirmation);
        String refusal = AcknowledgementWire.replay(this.page, this.baseUrl(), bypass.body);
        assertTrue(refusal.contains(LoginSetupTemplate.ACKNOWLEDGEMENT_NEEDED), "the bypassed event is refused by the server: " + refusal);
    }

    /**
     * Plan-372 section 39 (K9 fix round 1, F2b), the skill's rule "an irreversible consequence is stated in a bold sentence before the control that commits
     * it, never only in a page subtitle": the screen's task is the irreversible action, so the consequence is a WARNING section with a bold lead sentence
     * before the form (and so before the checkbox and the button), at both widths, and the page subtitle no longer carries it. Red first: the template had
     * no WARNING section and its subtitle said "It cannot be recovered".
     */
    @Test
    public void testAWarningSectionWithABoldLeadStatesTheConsequenceBeforeTheFormAtBothWidthsAndTheSubtitleDoesNotCarryIt()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(List.of(), WarningBeforeFormProbe.violations(this.page.locator("main"), LoginSetupTemplate.WARNING_LEAD), "at width " + width);
            assertTrue(this.page.locator("main [data-role='warning']")
                                .innerText()
                                .contains(LoginSetupTemplate.WARNING_TEXT),
                       "the warning explains the consequence after its lead (" + width + ")");
            assertFalse(this.page.locator("main .react4j-page .react4j-page-subtitle")
                                 .innerText()
                                 .toLowerCase()
                                 .contains("recover"),
                        "the consequence is not carried by the page subtitle (" + width + ")");
        }
    }

    /**
     * The probe of the test above, on synthetic pages: a clean page is clean, and a warning after the form, none, a plain lead, a control before it and another
     * lead are each reported (testing P13).
     */
    @Test
    public void testTheWarningProbeReportsAWarningAfterTheFormAMissingOneAPlainLeadAndAControlBeforeIt()
    {
        WarningBeforeFormProbe.assertTheProbeCanFail(this.page);
    }

    @Test
    public void testTheDesktopPageIsCentredNarrowAndTheFormKeepsItsDistanceFromTheWindowEdge() throws IOException
    {
        this.openAt(DESKTOP_WIDTH);

        assertEquals(List.of(), PageLayoutProbe.desktopViolations(PageLayoutProbe.measure(this.page)));
        assertEquals(this.expectedColorMode(), this.htmlColorMode());
        if (this.desktopScreenshotName() != null)
        {
            this.persistScreenshot(this.desktopScreenshotName());
        }
    }

    /**
     * Plan-372 K7a1 (AC4): axe-core finds no critical violation and no serious {@code color-contrast} at 1280 and 400, with the button disabled (fresh) and with
     * the acknowledgement ticked (button enabled); every other finding is printed with its source. Its negative control is the light grey on white text of the
     * lint test below.
     */
    @Test
    public void testAxeFindsNoCriticalViolationAndNoSeriousColorContrastAtBothWidthsWithTheButtonDisabledAndEnabled() throws IOException
    {
        List<String> failures = new ArrayList<>();
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);
            this.collectAxe(failures, "K7a1 login-setup axe " + width + " fresh");
            // since the gate (plan-372 section 39) the refusal state cannot be reached by a click; the other state of the form is the ticked one, with the button enabled
            this.acknowledgement()
                .check();
            this.page.waitForFunction(SETTLED_JS);
            this.collectAxe(failures, "section 39 login-setup axe " + width + " ticked");
        }
        assertEquals(List.of(), failures);
    }

    @Test
    public void testTheStructureLintAndTheContextIdLintAreCleanOverTheRealUiAndTheAxeGateCanFail() throws IOException
    {
        this.openAt(DESKTOP_WIDTH);
        String ui = this.page.request()
                             .get(this.baseUrl() + "/ui")
                             .text();

        assertTrue(ui.contains("\"type\":\"SECTION\"") && ui.contains("\"type\":\"FORM\""), "the document holds a section and a form, so 'clean' is not 'nothing read'");
        assertEquals(List.of(), SectionStructureLint.findingsIn(ui));
        assertEquals(List.of(), ContextIdConflictLint.findingsIn(ui));

        // negative control of the axe gate: a low-contrast text is reported as a serious color-contrast violation
        this.page.setContent("<main><h1>x</h1><p style='color:#ccc;background:#fff'>low contrast text here</p></main>");
        assertTrue(this.runAxe()
                       .stream()
                       .anyMatch(violation -> "color-contrast".equals(violation.get("id")) && "serious".equals(violation.get("impact"))),
                   "axe must report light grey on white");
    }

    @Test
    public void testThePhoneFormKeepsItsDistanceFromBothEdgesAndNothingScrollsSideways() throws IOException
    {
        this.openAt(PHONE_WIDTH);

        assertEquals(List.of(), PageLayoutProbe.phoneViolations(PageLayoutProbe.measure(this.page)));
        if (this.phoneScreenshotName() != null)
        {
            this.persistScreenshot(this.phoneScreenshotName());
        }
    }

    @Test
    public void testTheFormRowsHaveTwelvePixelsBetweenThemAndTheButtonAlignsWithTheInputsAtDesktopAndPhoneWidth()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width);

            assertEquals(List.of(), this.formViolations(width == PHONE_WIDTH), "at width " + width);
        }
    }

    /**
     * Negative control (testing P13): the page probes, with the page rules switched off by an injected style, must report each violation they exist to
     * catch; if this test is green while the checks above are green, the probes can tell.
     */
    @Test
    public void testTheProbesReportTheViolationsWhenThePageRulesAreNeutralised()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(PageLayoutProbe.NEUTRALISE_PAGE_RULES + SECTION_PADDING_OFF));
        List<String> desktop = PageLayoutProbe.desktopViolations(PageLayoutProbe.measure(this.page));
        assertTrue(desktop.stream()
                          .anyMatch(violation -> violation.startsWith("page width")),
                   "a page without its max width must be reported wider than 640px: " + desktop);
        assertTrue(desktop.stream()
                          .anyMatch(violation -> violation.startsWith("form left")),
                   "a page without its padding must be reported touching the window edge: " + desktop);

        this.openAt(PHONE_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(PageLayoutProbe.NEUTRALISE_PAGE_RULES + SECTION_PADDING_OFF));
        List<String> phone = PageLayoutProbe.phoneViolations(PageLayoutProbe.measure(this.page));
        assertTrue(phone.stream()
                        .anyMatch(violation -> violation.startsWith("form left")),
                   "a phone page without padding must be reported at the left edge: " + phone);
        assertTrue(phone.stream()
                        .anyMatch(violation -> violation.startsWith("form right")),
                   "a phone page without padding must be reported at the right edge: " + phone);
    }

    /**
     * Negative control (testing P13) for the form geometry check: with the spacing rules reverted by an injected style, the same probe must report the
     * violations it exists to catch.
     */
    @Test
    public void testTheFormProbeReportsTheViolationsWhenTheSpacingRulesAreReverted()
    {
        this.openAt(DESKTOP_WIDTH);
        this.page.addStyleTag(new Page.AddStyleTagOptions().setContent(PageLayoutProbe.REVERT_SPACING_RULES));

        List<String> form = this.formViolations(false);
        assertTrue(form.stream()
                       .anyMatch(violation -> violation.startsWith("row gap")),
                   "rows without a gap must be reported: " + form);
    }

    /**
     * What the browser itself resolves the input's aria-describedby to: each id token with the tag and the text of the element getElementById finds
     */
    private List<String> describedByViolations(Locator input, String expectedText)
    {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> resolved = (List<Map<String, Object>>) input.evaluate(DESCRIBED_BY_JS);
        List<String> violations = new ArrayList<>();
        if (resolved.stream()
                    .noneMatch(target -> expectedText.equals(target.get("text"))))
        {
            violations.add("no id of aria-describedby resolves to the help text '" + expectedText + "': " + resolved);
        }
        if (resolved.stream()
                    .anyMatch(target -> "label".equals(target.get("tag"))))
        {
            violations.add("aria-describedby resolves to a label: " + resolved);
        }
        return violations;
    }

    private void collectAxe(List<String> failures, String label) throws IOException
    {
        for (Map<String, Object> violation : this.runAxe())
        {
            String impact = String.valueOf(violation.get("impact"));
            String id = String.valueOf(violation.get("id"));
            String line = "[" + this.expectedThemeSheet() + ", " + this.expectedColorMode() + ", " + label + "] " + impact + " " + id + " " + violation.get("nodes");
            if ("critical".equals(impact) || ("serious".equals(impact) && "color-contrast".equals(id)))
            {
                failures.add(line);
            }
            else
            {
                System.out.println(line);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> runAxe() throws IOException
    {
        assertTrue(Files.exists(AXE_SCRIPT), "axe-core is read from the core-ui node_modules (built before this module): " + AXE_SCRIPT.toAbsolutePath()
                                                                                                                                       .normalize());
        this.page.evaluate(Files.readString(AXE_SCRIPT));
        Object result = this.page.evaluate("async () => { const r = await window.axe.run(document); return r.violations.map(v => ({ id: v.id, impact: v.impact,"
                                           + " nodes: v.nodes.map(n => n.target.join(' ') + ' :: ' + n.html.substring(0, 160)) })); }");
        return (List<Map<String, Object>>) result;
    }

    private Locator acknowledgement()
    {
        return this.page.getByLabel(LoginSetupTemplate.ACKNOWLEDGEMENT_LABEL, new Page.GetByLabelOptions().setExact(true));
    }

    private Locator createVaultButton()
    {
        return this.page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(LoginSetupTemplate.SUBMIT_LABEL)
                                                                               .setExact(true));
    }

    private void clickCreateVault()
    {
        this.createVaultButton()
            .click();
    }

    private double topOf(Locator element)
    {
        return ((Number) element.evaluate("e => e.getBoundingClientRect().top")).doubleValue();
    }

    private double bottomOf(Locator element)
    {
        return ((Number) element.evaluate("e => e.getBoundingClientRect().bottom")).doubleValue();
    }

    private List<String> duplicateIdsInMain()
    {
        return DomIdProbe.duplicateIdsInMain(this.page);
    }

    private List<String> formViolations(boolean phone)
    {
        Locator forms = this.page.locator(".react4j-page-content form");
        assertEquals(1, forms.count(), "the template's page content holds its one form");
        FormGeometryProbe probe = FormGeometryProbe.measure(forms.first());
        List<String> violations = new ArrayList<>();
        // Since plan-372 K7a1 the acknowledgement checkbox stands between the confirmation and the button, so the gap from the last INPUT to the button is the
        // checkbox row and its two gaps; the spacing property is the gap between every pair of consecutive rows.
        assertEquals(3, probe.rowGaps()
                             .size(),
                     "four rows (two inputs, the acknowledgement and the button) have three gaps between them: " + probe);
        if (phone)
        {
            // The button row (plan-372 K4): a phone stacks the buttons at the full width of the input above.
            if (Math.abs(probe.buttonLeftOffset()) > BUTTON_ALIGNMENT_TOLERANCE || Math.abs(probe.buttonWidth() - probe.inputWidth()) > BUTTON_ALIGNMENT_TOLERANCE)
            {
                violations.add("phone button is not as wide as the input: left offset " + probe.buttonLeftOffset() + "px, widths " + probe.buttonWidth() + " and " + probe.inputWidth()
                               + " in " + probe);
            }
        }
        else if (Math.abs(probe.buttonRightOffset()) > BUTTON_ALIGNMENT_TOLERANCE || probe.buttonWidth() >= probe.inputWidth())
        {
            // From md the row right-aligns the button at its natural width.
            violations.add("desktop button is not right-aligned at its natural width: right offset " + probe.buttonRightOffset() + "px, widths " + probe.buttonWidth() + " and "
                           + probe.inputWidth() + " in " + probe);
        }
        for (Number rowGap : probe.rowGaps())
        {
            if (rowGap.doubleValue() < MIN_ROW_GAP - EPSILON)
            {
                violations.add("row gap " + rowGap + "px is below " + MIN_ROW_GAP + "px in " + probe);
            }
        }
        return violations;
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

    private void persistScreenshot(String fileName) throws IOException
    {
        Path target = SCREENSHOT_DIRECTORY.resolve(fileName)
                                          .normalize();
        Files.createDirectories(target.getParent());
        byte[] png = this.page.screenshot(new Page.ScreenshotOptions().setAnimations(ScreenshotAnimations.DISABLED)
                                                                      .setCaret(ScreenshotCaret.HIDE));
        Files.write(target, png);
        assertTrue(Files.size(target) > 3_000, "screenshot is suspiciously small: " + target);
    }

    private String htmlColorMode()
    {
        return (String) this.page.evaluate("document.documentElement.getAttribute('data-bs-theme')");
    }
}
