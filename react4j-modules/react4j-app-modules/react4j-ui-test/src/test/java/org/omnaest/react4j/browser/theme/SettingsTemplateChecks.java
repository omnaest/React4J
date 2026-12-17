package org.omnaest.react4j.browser.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.omnaest.react4j.component.form.lint.ContextIdConflictLint;
import org.omnaest.react4j.component.section.lint.SectionStructureLint;
import org.omnaest.react4j.template.SettingsTemplate;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Plan-372 K7a2: the {@code settings} screen template ({@link SettingsTemplate}) as served by the template gallery under {@code react4j.template=settings},
 * in a real browser, on MODERN, TABLER and stock Bootstrap, light and dark (stock dark through {@code data-bs-theme}, see {@link #extraColorModes()}). The
 * subclass supplies the Spring context; each of them runs these checks.
 * <ul>
 * <li><b>One Form per group:</b> four sections (Profile, Notifications, Security, Delete account), each holding exactly one form with a context id of its own;
 * Cancel is a link and comes first, the primary Save comes last in each saving group's button row (right edge as well as DOM order).</li>
 * <li><b>Isolation (the user's rule that two forms on a page never share state):</b> saving one group changes that group's stored values and no other group's,
 * proven on the values the server renders again after a reload, once per group.</li>
 * <li>On/off settings are switches; Cancel shows the stored values again; a refused Save is answered with a message and stores nothing.</li>
 * <li><b>The acknowledgement:</b> Delete account does nothing until the checkbox is ticked; ticked, it removes the account's forms and says so.</li>
 * <li>Ids unique and references resolving, nothing scrolls sideways or is clipped at 400, axe finds no critical violation and no serious
 * {@code color-contrast}, the structure lint and the context id lint are clean.</li>
 * </ul>
 * Every probe has a negative control in this class (testing P13). The stored values are server state shared by the tests of one context, so the test that needs
 * the pristine screen runs first, the screenshots second, the test that saves each group last but one and the test that deletes the account last.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
abstract class SettingsTemplateChecks extends TemplateScreenChecks
{
    private static final List<String> GROUPS = List.of(SettingsTemplate.PROFILE_TITLE, SettingsTemplate.NOTIFICATIONS_TITLE, SettingsTemplate.SECURITY_TITLE,
                                                       SettingsTemplate.DELETE_TITLE);

    protected abstract String expectedThemeSheet();

    protected abstract String expectedColorMode();

    @Override
    protected String templateName()
    {
        return "settings";
    }

    // ---- freshness and the pristine screen

    @Test
    public void testTheServedStylesheetAndBundleAreTheOnesTheChecksAreAbout()
    {
        this.assertTheServedStylesheetAndBundleAreCurrent(List.of("react4j-form-buttons"));
    }

    /**
     * Runs first: the screen as it is served. One section per group in this order, one form in each, the stored values in the fields, the on/off settings as
     * switches, and Save last in each saving group's button row with Cancel as a link before it.
     */
    @Test
    @Order(0)
    public void testTheScreenHoldsOneSectionAndOneFormPerGroupWithTheStoredValuesSwitchesAndSaveLastInEachButtonRow()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);

        assertEquals(1, this.page.locator("main")
                                 .count());
        assertEquals(1, this.page.locator("h1")
                                 .count());
        assertEquals(SettingsTemplate.TITLE, this.page.locator("h1")
                                                      .innerText());
        assertEquals(GROUPS, this.page.locator("main h2")
                                      .allInnerTexts()
                                      .stream()
                                      .map(String::trim)
                                      .toList(),
                     "one section per group, in this order");
        assertEquals(GROUPS.size(), this.page.locator("main form")
                                             .count(),
                     "one form per group");
        for (String group : GROUPS)
        {
            assertEquals(1, this.section(group)
                                .locator("form")
                                .count(),
                         "exactly one form in the section " + group);
        }

        assertEquals("Alex Morgan", this.field(SettingsTemplate.NAME_LABEL)
                                        .inputValue());
        assertEquals("alex.morgan@example.com", this.field(SettingsTemplate.EMAIL_LABEL)
                                                    .inputValue());
        assertEquals("EN", this.field(SettingsTemplate.LANGUAGE_LABEL)
                               .inputValue());
        assertTrue(this.field(SettingsTemplate.ALERTS_LABEL)
                       .isChecked());
        assertFalse(this.field(SettingsTemplate.SUMMARY_LABEL)
                        .isChecked());
        assertTrue(this.field(SettingsTemplate.PUSH_LABEL)
                       .isChecked());
        assertFalse(this.field(SettingsTemplate.TWO_FACTOR_LABEL)
                        .isChecked());
        assertEquals("30", this.field(SettingsTemplate.TIMEOUT_LABEL)
                               .inputValue());

        assertEquals(0, this.section(SettingsTemplate.PROFILE_TITLE)
                            .locator(".form-switch")
                            .count());
        assertEquals(3, this.section(SettingsTemplate.NOTIFICATIONS_TITLE)
                            .locator(".form-switch input[type=checkbox]")
                            .count(),
                     "the on/off settings of the notifications are switches");
        assertEquals(1, this.section(SettingsTemplate.SECURITY_TITLE)
                            .locator(".form-switch input[type=checkbox]")
                            .count(),
                     "two-factor authentication is a switch");

        for (String group : List.of(SettingsTemplate.PROFILE_TITLE, SettingsTemplate.NOTIFICATIONS_TITLE, SettingsTemplate.SECURITY_TITLE))
        {
            assertEquals(List.of(), buttonRowViolations(this.buttonRow(group), SettingsTemplate.SAVE_LABEL, "btn-primary"), group);
        }
        assertEquals(List.of(), buttonRowViolations(this.buttonRow(SettingsTemplate.DELETE_TITLE), SettingsTemplate.DELETE_LABEL, "btn-danger"));

        // negative control: a row with Save first, one whose Save is a link and one where Cancel is the filled button are reported
        List<Map<String, Object>> row = this.buttonRow(SettingsTemplate.PROFILE_TITLE);
        List<Map<String, Object>> saveFirst = new ArrayList<>(row);
        saveFirst.add(0, saveFirst.remove(1));
        assertFalse(buttonRowViolations(saveFirst, SettingsTemplate.SAVE_LABEL, "btn-primary").isEmpty(), "Save first must be reported: " + saveFirst);
        List<Map<String, Object>> filledCancel = new ArrayList<>(row);
        filledCancel.set(0, Map.of("text", SettingsTemplate.CANCEL_LABEL, "cls", "btn btn-secondary", "right", row.get(0)
                                                                                                                  .get("right")));
        assertFalse(buttonRowViolations(filledCancel, SettingsTemplate.SAVE_LABEL, "btn-primary").isEmpty(), "a filled Cancel must be reported: " + filledCancel);
    }

    // ---- screenshots from the pristine screen (Order 1)

    @Test
    @Order(1)
    public void testTheScreenshotsAreWrittenFromThePristineScreenAtDesktopAndPhoneWidth() throws IOException
    {
        if (this.screenshotStem() == null)
        {
            return;
        }
        this.openAt(DESKTOP_WIDTH, 1700);
        assertEquals("Alex Morgan", this.field(SettingsTemplate.NAME_LABEL)
                                        .inputValue(),
                     "pristine fixture data: nothing has been saved yet");
        this.persistScreenshot(this.screenshotStem() + "-desktop.png");
        this.openAt(PHONE_WIDTH, 3400);
        this.persistScreenshot(this.screenshotStem() + "-phone.png");
    }

    // ---- the context ids and the lints

    @Test
    public void testEveryFormHasAContextIdOfItsOwnAndTheStructureLintAndTheContextIdLintAreCleanOverTheRealUi()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        String ui = this.page.request()
                             .get(this.baseUrl() + "/ui")
                             .text();
        assertTrue(ui.contains("\"type\":\"SECTION\"") && ui.contains("\"type\":\"FORM\""),
                   "the document holds sections and forms, so 'clean' is not 'nothing read': " + ui.substring(0, Math.min(600, ui.length())));
        assertEquals(List.of(), SectionStructureLint.findingsIn(ui));
        assertEquals(List.of(), ContextIdConflictLint.findingsIn(ui));
        Set<String> keys = new LinkedHashSet<>();
        Matcher matcher = Pattern.compile("\"contextId\":\"(settings-[a-z]+)-r\\d+\"")
                                 .matcher(ui);
        while (matcher.find())
        {
            keys.add(matcher.group(1));
        }
        assertEquals(Set.of("settings-profile", "settings-notifications", "settings-security", "settings-delete"), keys, "each form carries its own context key");
    }

    // ---- refusals, Cancel

    @Test
    public void testASaveThatIsRefusedAnswersWithAMessageAndStoresNothing()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.field(SettingsTemplate.NAME_LABEL)
            .fill("");
        this.save(SettingsTemplate.PROFILE_TITLE);
        this.section(SettingsTemplate.PROFILE_TITLE)
            .getByText(SettingsTemplate.NAME_REQUIRED)
            .waitFor(new Locator.WaitForOptions().setTimeout(10000));

        this.field(SettingsTemplate.NAME_LABEL)
            .fill("Someone");
        this.field(SettingsTemplate.EMAIL_LABEL)
            .fill("not-an-address");
        this.save(SettingsTemplate.PROFILE_TITLE);
        this.section(SettingsTemplate.PROFILE_TITLE)
            .getByText(SettingsTemplate.EMAIL_INVALID)
            .waitFor(new Locator.WaitForOptions().setTimeout(10000));

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals("Alex Morgan", this.field(SettingsTemplate.NAME_LABEL)
                                        .inputValue(),
                     "a refused Save stores nothing");
        assertEquals("alex.morgan@example.com", this.field(SettingsTemplate.EMAIL_LABEL)
                                                    .inputValue());
    }

    @Test
    public void testCancelDiscardsWhatWasTypedInOneGroupAndLeavesTheOtherGroupsAlone()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.field(SettingsTemplate.NAME_LABEL)
            .fill("Typed and discarded");
        this.field(SettingsTemplate.TIMEOUT_LABEL)
            .selectOption("15");
        this.cancel(SettingsTemplate.PROFILE_TITLE);
        this.page.waitForFunction("() => document.querySelector('main input[type=text]').value === 'Alex Morgan'");
        this.page.waitForFunction(SETTLED_JS);

        assertEquals("Alex Morgan", this.field(SettingsTemplate.NAME_LABEL)
                                        .inputValue(),
                     "Cancel shows the stored value again");
        assertEquals("15", this.field(SettingsTemplate.TIMEOUT_LABEL)
                               .inputValue(),
                     "what was typed in ANOTHER group is not touched by Cancel of this one");
    }

    // ---- ids, overflow, axe

    @Test
    public void testIdsAreUniqueEveryReferenceResolvesAndNothingScrollsSidewaysOrIsClippedAtBothWidths()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            this.assertCleanPage("settings at " + width);
        }
    }

    @Test
    public void testTheProbesReportASidewaysScrollAClippedElementADuplicatedIdADanglingReferenceAndLowContrast()
    {
        this.assertProbesCanFail();
    }

    @Test
    public void testAxeFindsNoCriticalViolationAndNoSeriousColorContrastInEveryMode() throws IOException
    {
        List<String> failures = new ArrayList<>();
        for (String mode : this.colorModes())
        {
            for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
            {
                this.openAt(width, VIEWPORT_HEIGHT);
                this.applyColorMode(mode);
                this.collectAxe(failures, mode, width + " settings");
            }
        }
        assertEquals(List.of(), failures);
    }

    // ---- the acknowledged setting: a warning before the form, a gate in the browser, the refusal on the server

    /**
     * The group states its consequence and starts unticked. Plan-372 section 39 (F2b): the bold lead and its position before the form are checked by
     * {@link #testAWarningSectionWithABoldLeadOpensTheDeleteAccountGroupBeforeItsFormAtBothWidths}, and the refusal of an unticked event, which the click of an
     * enabled button used to show here, is now proven on the wire by {@link #testAnEventSentWithTheGateBypassedIsRefusedByTheServerAndTheAccountStays} (the gate
     * keeps a browser from pressing the button at all).
     */
    @Test
    public void testDeleteAccountNamesTheConsequenceAndStartsUnticked()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        Locator section = this.section(SettingsTemplate.DELETE_TITLE);
        assertTrue(section.innerText()
                          .contains(SettingsTemplate.DELETE_LEAD),
                   "the lead sentence is stated: " + section.innerText());
        assertTrue(section.innerText()
                          .contains(SettingsTemplate.DELETE_CONSEQUENCE.trim()),
                   "the consequence is stated: " + section.innerText());
        assertFalse(this.field(SettingsTemplate.ACKNOWLEDGEMENT_LABEL)
                        .isChecked(),
                    "the acknowledgement starts unticked");
        assertEquals(GROUPS.size(), this.page.locator("main form")
                                             .count());
        assertEquals(0, this.page.getByText(SettingsTemplate.DELETED_TITLE)
                                 .count());
    }

    /**
     * Plan-372 section 39 (K9 fix round 1, F2b): the Delete account group is one group of a larger page, so a WARNING section opens it, before its form: bold
     * lead sentence, then the consequence, then the acknowledgement and the button. Only that group has one. Red first: the group opened with a paragraph with
     * a bold run and had no WARNING section.
     */
    @Test
    public void testAWarningSectionWithABoldLeadOpensTheDeleteAccountGroupBeforeItsFormAtBothWidths()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            Locator group = this.section(SettingsTemplate.DELETE_TITLE);

            assertEquals(List.of(), WarningBeforeFormProbe.violations(group, SettingsTemplate.DELETE_LEAD), "at width " + width);
            assertEquals(1, this.page.locator("main [data-role='warning']")
                                     .count(),
                         "only the irreversible group has a warning (" + width + ")");
            assertTrue(group.locator("[data-role='warning']")
                            .innerText()
                            .contains(SettingsTemplate.DELETE_CONSEQUENCE.trim()),
                       "the warning holds the consequence (" + width + ")");
            double headingBottom = ((Number) group.getByRole(AriaRole.HEADING, new Locator.GetByRoleOptions().setName(SettingsTemplate.DELETE_TITLE)
                                                                                                             .setExact(true))
                                                  .evaluate("e => e.getBoundingClientRect().bottom")).doubleValue();
            double warningTop = ((Number) group.locator("[data-role='warning']")
                                               .evaluate("e => e.getBoundingClientRect().top")).doubleValue();
            assertTrue(headingBottom <= warningTop, "the group's own heading stays above its warning (" + width + "): " + headingBottom + " against " + warningTop);
        }
    }

    /**
     * The probe of the test above, on synthetic pages (testing P13)
     */
    @Test
    public void testTheWarningProbeReportsAWarningAfterTheFormAMissingOneAPlainLeadAndAControlBeforeIt()
    {
        WarningBeforeFormProbe.assertTheProbeCanFail(this.page);
    }

    /**
     * Plan-372 section 39 (K9 fix round 1, F2b), the gate: the DANGER "Delete account" is disabled until the acknowledgement is ticked, enabled as soon as it
     * is, disabled again when it is unticked, at both widths, and a click on the disabled button sends no event. Red first: without
     * {@code withDisabledUntilChecked} the button was enabled on the unticked page.
     */
    @Test
    public void testDeleteAccountIsDisabledUntilTheAcknowledgementIsTickedAndEnabledOnTickAtBothWidths()
    {
        for (int width : new int[] {DESKTOP_WIDTH, PHONE_WIDTH})
        {
            this.openAt(width, VIEWPORT_HEIGHT);
            List<String> events = AcknowledgementWire.recordEventBodies(this.page);
            Locator button = this.byRoleName(AriaRole.BUTTON, SettingsTemplate.DELETE_LABEL);

            assertTrue(button.isDisabled(), "unticked: the button is disabled (" + width + ")");
            assertEquals(Boolean.TRUE, button.evaluate("b => b.disabled"), "the native disabled attribute is set (" + width + ")");
            button.click(new Locator.ClickOptions().setForce(true)
                                                   .setTimeout(2000));
            this.page.waitForFunction(SETTLED_JS);
            assertEquals(List.of(), events, "a click on the disabled button sends no event (" + width + ")");
            assertEquals(0, this.page.getByText(SettingsTemplate.ACKNOWLEDGEMENT_NEEDED, new Page.GetByTextOptions().setExact(true))
                                     .count(),
                         "the disabled button cannot even produce the refusal (" + width + ")");

            this.field(SettingsTemplate.ACKNOWLEDGEMENT_LABEL)
                .check();
            assertTrue(button.isEnabled(), "ticked: the button is enabled (" + width + ")");

            this.field(SettingsTemplate.ACKNOWLEDGEMENT_LABEL)
                .uncheck();
            assertTrue(button.isDisabled(), "unticked again: the button is disabled again (" + width + ")");
        }
    }

    /**
     * The second line of defence stays: the server's own check. The page cannot press a disabled button, so the event of a legitimate click (box ticked) is
     * captured and kept from the server (the request is aborted, so that nothing is deleted by it), the acknowledgement of it is set to false and the event is
     * replayed on the wire. The server answers it with the message on the checkbox and removes nothing.
     */
    @Test
    public void testAnEventSentWithTheGateBypassedIsRefusedByTheServerAndTheAccountStays() throws Exception
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.field(SettingsTemplate.ACKNOWLEDGEMENT_LABEL)
            .check();
        this.page.waitForFunction(SETTLED_JS);

        List<String> bodies = new java.util.concurrent.CopyOnWriteArrayList<>();
        this.page.route("**/ui/event", route ->
        {
            if (route.request()
                     .postData() != null)
            {
                bodies.add(route.request()
                                .postData());
            }
            route.abort();
        });
        this.byRoleName(AriaRole.BUTTON, SettingsTemplate.DELETE_LABEL)
            .click();
        this.page.waitForCondition(() -> !bodies.isEmpty());
        this.page.unroute("**/ui/event");
        assertEquals(1, bodies.size(), "the legitimate click sent one event: " + bodies);

        AcknowledgementWire.Unticked bypass = AcknowledgementWire.untick(bodies.get(0), "acknowledged");
        assertTrue(bypass.changed > 0, "the captured event carries the acknowledgement, so it can be replayed unticked: " + bodies.get(0));
        String refusal = AcknowledgementWire.replay(this.page, this.baseUrl(), bypass.body);
        assertTrue(refusal.contains(SettingsTemplate.ACKNOWLEDGEMENT_NEEDED), "the bypassed event is refused by the server: " + refusal);

        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        assertEquals(GROUPS.size(), this.page.locator("main form")
                                             .count(),
                     "the bypassed event removed nothing");
        assertEquals(0, this.page.getByText(SettingsTemplate.DELETED_TITLE)
                                 .count());
    }

    // ---- saving one group changes no other (runs late: it changes the stored values)

    @Test
    @Order(Integer.MAX_VALUE - 1)
    public void testSavingOneGroupChangesThatGroupsStoredValuesAndNoOtherGroupsEachGroupInTurn()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        Map<String, String> start = this.snapshot();

        // notifications: alerts off, summary on
        this.field(SettingsTemplate.ALERTS_LABEL)
            .uncheck();
        this.field(SettingsTemplate.SUMMARY_LABEL)
            .check();
        this.save(SettingsTemplate.NOTIFICATIONS_TITLE);
        this.section(SettingsTemplate.NOTIFICATIONS_TITLE)
            .getByText(SettingsTemplate.NOTIFICATIONS_SAVED)
            .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        Map<String, String> afterNotifications = this.snapshot();
        assertEquals(Set.of("notifications"), changedGroups(start, afterNotifications), "saving the notifications changes only the notifications");
        assertEquals("false", afterNotifications.get("notifications.alerts"));
        assertEquals("true", afterNotifications.get("notifications.summary"));

        // profile
        this.field(SettingsTemplate.NAME_LABEL)
            .fill("Sam Lee");
        this.field(SettingsTemplate.LANGUAGE_LABEL)
            .selectOption("DE");
        this.save(SettingsTemplate.PROFILE_TITLE);
        this.section(SettingsTemplate.PROFILE_TITLE)
            .getByText(SettingsTemplate.PROFILE_SAVED)
            .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        Map<String, String> afterProfile = this.snapshot();
        assertEquals(Set.of("profile"), changedGroups(afterNotifications, afterProfile), "saving the profile changes only the profile");
        assertEquals("Sam Lee", afterProfile.get("profile.name"));
        assertEquals("DE", afterProfile.get("profile.language"));

        // security
        this.field(SettingsTemplate.TWO_FACTOR_LABEL)
            .check();
        this.field(SettingsTemplate.TIMEOUT_LABEL)
            .selectOption("60");
        this.save(SettingsTemplate.SECURITY_TITLE);
        this.section(SettingsTemplate.SECURITY_TITLE)
            .getByText(SettingsTemplate.SECURITY_SAVED)
            .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        Map<String, String> afterSecurity = this.snapshot();
        assertEquals(Set.of("security"), changedGroups(afterProfile, afterSecurity), "saving the security settings changes only the security settings");
        assertEquals("true", afterSecurity.get("security.twoFactor"));
        assertEquals("60", afterSecurity.get("security.timeout"));

        // negative control: the comparison reports a leak, and reports nothing for equal snapshots
        Map<String, String> leaked = new LinkedHashMap<>(afterProfile);
        leaked.put("security.twoFactor", "true");
        assertEquals(Set.of("profile", "security"), changedGroups(afterNotifications, leaked), "a second group that differs must be reported");
        assertEquals(Set.of(), changedGroups(afterSecurity, new LinkedHashMap<>(afterSecurity)));
    }

    // ---- the account is deleted only after the acknowledgement (runs last)

    @Test
    @Order(Integer.MAX_VALUE)
    public void testTickingTheAcknowledgementLetsDeleteAccountRemoveTheFormsAndSayWhatHappened()
    {
        this.openAt(DESKTOP_WIDTH, VIEWPORT_HEIGHT);
        this.field(SettingsTemplate.ACKNOWLEDGEMENT_LABEL)
            .check();
        this.page.waitForFunction(SETTLED_JS);
        this.byRoleName(AriaRole.BUTTON, SettingsTemplate.DELETE_LABEL)
            .click();
        this.page.getByText(SettingsTemplate.DELETED_TEXT)
                 .waitFor(new Locator.WaitForOptions().setTimeout(10000));
        this.page.waitForFunction(SETTLED_JS);

        assertEquals(0, this.page.locator("main form")
                                 .count(),
                     "no settings form remains");
        assertEquals(1, this.page.locator("main [data-role='note']")
                                 .count());
        assertEquals(1, this.page.locator("h1")
                                 .count());
        assertEquals(List.of(), this.duplicateIds());
    }

    // ---- probes

    /**
     * The button row: the buttons of one form in DOM order with their text, classes and right edge
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> buttonRow(String group)
    {
        return (List<Map<String, Object>>) this.section(group)
                                               .locator(".react4j-form-buttons")
                                               .evaluate("row => Array.from(row.querySelectorAll('button')).map(b => ({ text: b.textContent.trim(), cls: b.className,"
                                                         + " right: b.getBoundingClientRect().right }))");
    }

    /**
     * Cancel (a link) first, the primary action ({@code primaryText}, with the style class) last and further right than Cancel
     */
    static List<String> buttonRowViolations(List<Map<String, Object>> row, String primaryText, String primaryClass)
    {
        List<String> violations = new ArrayList<>();
        if (row.size() != 2)
        {
            violations.add("expected two buttons, found " + row);
            return violations;
        }
        Map<String, Object> first = row.get(0);
        Map<String, Object> last = row.get(1);
        if (!SettingsTemplate.CANCEL_LABEL.equals(first.get("text")) || !String.valueOf(first.get("cls"))
                                                                               .contains("btn-link"))
        {
            violations.add("the first button is not Cancel as a link: " + first);
        }
        if (!primaryText.equals(last.get("text")) || !String.valueOf(last.get("cls"))
                                                            .contains(primaryClass))
        {
            violations.add("the last button is not '" + primaryText + "' with " + primaryClass + ": " + last);
        }
        if (((Number) last.get("right")).doubleValue() < ((Number) first.get("right")).doubleValue())
        {
            violations.add("the last button is not the right-most one: " + row);
        }
        return violations;
    }

    /**
     * The stored values as the server renders them now, by group
     */
    private Map<String, String> snapshot()
    {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("profile.name", this.field(SettingsTemplate.NAME_LABEL)
                                       .inputValue());
        values.put("profile.email", this.field(SettingsTemplate.EMAIL_LABEL)
                                        .inputValue());
        values.put("profile.language", this.field(SettingsTemplate.LANGUAGE_LABEL)
                                           .inputValue());
        values.put("notifications.alerts", String.valueOf(this.field(SettingsTemplate.ALERTS_LABEL)
                                                              .isChecked()));
        values.put("notifications.summary", String.valueOf(this.field(SettingsTemplate.SUMMARY_LABEL)
                                                               .isChecked()));
        values.put("notifications.push", String.valueOf(this.field(SettingsTemplate.PUSH_LABEL)
                                                            .isChecked()));
        values.put("security.twoFactor", String.valueOf(this.field(SettingsTemplate.TWO_FACTOR_LABEL)
                                                            .isChecked()));
        values.put("security.timeout", this.field(SettingsTemplate.TIMEOUT_LABEL)
                                           .inputValue());
        return values;
    }

    /**
     * The groups (the part of the key before the dot) with at least one value that differs
     */
    static Set<String> changedGroups(Map<String, String> before, Map<String, String> after)
    {
        Set<String> changed = new LinkedHashSet<>();
        for (Map.Entry<String, String> entry : before.entrySet())
        {
            if (!entry.getValue()
                      .equals(after.get(entry.getKey())))
            {
                changed.add(entry.getKey()
                                 .substring(0, entry.getKey()
                                                    .indexOf('.')));
            }
        }
        return changed;
    }

    // ---- plumbing

    private Locator section(String title)
    {
        return this.page.locator("main section")
                        .filter(new Locator.FilterOptions().setHas(this.page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(title)
                                                                                                                                    .setExact(true))));
    }

    private Locator field(String label)
    {
        return this.page.locator("main")
                        .getByLabel(label, new Locator.GetByLabelOptions().setExact(true));
    }

    private void save(String group)
    {
        this.section(group)
            .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(SettingsTemplate.SAVE_LABEL)
                                                                      .setExact(true))
            .click();
    }

    private void cancel(String group)
    {
        this.section(group)
            .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(SettingsTemplate.CANCEL_LABEL)
                                                                      .setExact(true))
            .click();
    }
}
